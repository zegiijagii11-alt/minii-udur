package io.github.zegiijagii11alt.miniiudur;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import com.getcapacitor.JSObject;
import com.getcapacitor.PermissionState;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.ActivityCallback;
import com.getcapacitor.annotation.CapacitorPlugin;
import androidx.activity.result.ActivityResult;
import com.getcapacitor.annotation.Permission;
import com.getcapacitor.annotation.PermissionCallback;

/** Апп (JS) ↔ Android: виджет, түгжээтэй дэлгэцийн хураангуй, гадны холбоос, алхам тоологч. */
@CapacitorPlugin(name = "WidgetBridge",
    permissions = { @Permission(strings = { Manifest.permission.ACTIVITY_RECOGNITION }, alias = "activity") })
public class WidgetBridgePlugin extends Plugin {
    @PluginMethod
    public void update(PluginCall call) {
        String json = call.getString("json", "{}");
        Context c = getContext();
        boolean lock = false;
        try { lock = new org.json.JSONObject(json).optBoolean("lock", false); } catch (Exception e) { }
        c.getSharedPreferences(TodayWidget.PREFS, Context.MODE_PRIVATE).edit().putString("data", json).putBoolean("lock", lock).apply();
        TodayWidget.refreshAll(c);
        TodayNote.refresh(c); // түгжээтэй дэлгэцийн хураангуй
        Weather.fetchAsync(c); // цаг агаар хуучирсан бол татаад дахин шинэчилнэ
        call.resolve();
    }

    /** APK татах г.м. холбоосыг Chrome-оор нээнэ (WebView дотор татахад файл дутуу татагдаж байсан). */
    @PluginMethod
    public void openUrl(PluginCall call) {
        String url = call.getString("url");
        if (url == null) { call.reject("url"); return; }
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(i);
            call.resolve();
        } catch (Exception e) { call.reject(e.getMessage()); }
    }

    /** Алхам: одоогийн утгыг уншаад өдөр бүрийн түүхийг буцаана {available, permitted, hist:"{date:n}", src:"hc"|"sensor", hc:status}.
     *  Health Connect холбогдсон бол түүнээс 31 өдрийг уншиж түүхийг засна (Samsung Health-тэй адил тоо). */
    @PluginMethod
    public void steps(PluginCall call) {
        final Context c = getContext();
        final JSObject r = new JSObject();
        final int hs = HealthSteps.status(c);
        final boolean hc = HealthSteps.on(c) && hs == 3;
        r.put("hc", hs);
        r.put("available", hc || StepCounter.available(c));
        r.put("permitted", hc || StepCounter.permitted(c));
        if (hc || (StepCounter.permitted(c) && StepCounter.available(c))) {
            c.getSharedPreferences(StepCounter.P, Context.MODE_PRIVATE).edit().putBoolean("on", true).apply();
            TodayNote.alarm(c, true); // 30 мин тутам шинэчилнэ
        }
        StepCounter.sample(c, () -> {
            if (!hc) { r.put("src", "sensor"); r.put("hist", StepCounter.history(c)); call.resolve(r); return; }
            HealthSteps.read(c, 31, res -> {
                r.put("src", res != null ? "hc" : "sensor");
                if (res == null) r.put("hcErr", true);
                r.put("hist", StepCounter.history(c));
                TodayWidget.refreshAll(c);
                TodayNote.refresh(c);
                call.resolve(r);
            });
        });
    }

    /** Health Connect холбох: суулгаагүй/хуучин бол Play Store нээнэ, бэлэн бол зөвшөөрөл асууна, дараа нь steps() буцаана. */
    @PluginMethod
    public void hcConnect(PluginCall call) {
        final Context c = getContext();
        int hs = HealthSteps.status(c);
        if (hs == 2) {
            try {
                Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + HealthSteps.PKG + "&url=healthconnect%3A%2F%2Fonboarding"));
                i.setPackage("com.android.vending");
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                c.startActivity(i);
            } catch (Exception e) { }
            JSObject r = new JSObject(); r.put("hc", 2); call.resolve(r); return;
        }
        if (hs != 3) { JSObject r = new JSObject(); r.put("hc", hs); call.resolve(r); return; }
        HealthSteps.check(c, st -> {
            if (st != null && st.optBoolean("granted") && (st.optBoolean("bg") || !st.optBoolean("bgAvail"))) { hcOk(call); return; }
            boolean bg = st != null && st.optBoolean("bgAvail");
            getActivity().runOnUiThread(() -> {
                try { startActivityForResult(call, HealthSteps.permIntent(c, bg), "hcPermCb"); }
                catch (Exception e) { call.reject("hc: " + e.getMessage()); }
            });
        });
    }

    @ActivityCallback
    private void hcPermCb(PluginCall call, ActivityResult result) {
        if (call == null) return;
        HealthSteps.check(getContext(), st -> {
            if (st != null && st.optBoolean("granted")) hcOk(call);
            else { JSObject r = new JSObject(); r.put("hc", 3); r.put("denied", true); call.resolve(r); }
        });
    }

    private void hcOk(PluginCall call) {
        getContext().getSharedPreferences(StepCounter.P, Context.MODE_PRIVATE).edit().putBoolean("hc", true).putBoolean("on", true).apply();
        steps(call);
    }

    /** Health Connect-ийг салгах (утасны мэдрэгч рүү буцна). */
    @PluginMethod
    public void hcOff(PluginCall call) {
        getContext().getSharedPreferences(StepCounter.P, Context.MODE_PRIVATE).edit().putBoolean("hc", false).apply();
        call.resolve();
    }

    /** Нойр (дэлгэц унтарсан → асах, 22:00–09:30): {available, permitted, hist:"{огноо:{bed,wake,min,wk}}"} */
    @PluginMethod
    public void sleep(PluginCall call) {
        final Context c = getContext();
        new Thread(() -> {
            JSObject r = new JSObject();
            r.put("available", SleepTracker.available());
            r.put("permitted", SleepTracker.permitted(c));
            r.put("hist", SleepTracker.update(c));
            TodayWidget.refreshAll(c); // нойрын хайрцаг
            call.resolve(r);
        }).start();
    }

    /** Нойр хэмжих зөвшөөрөл: «Ашиглалтын мэдээлэлд хандах» тохиргоог нээнэ. Буцаж ирэхэд JS sleep() дахин дуудна. */
    @PluginMethod
    public void sleepPermission(PluginCall call) {
        SleepTracker.openSettings(getContext());
        call.resolve();
    }

    /** Алхам тоолох зөвшөөрөл (Android 10+ «Биеийн хөдөлгөөн»). Зөвшөөрсний дараа steps() буцаана. */
    @PluginMethod
    public void stepsPermission(PluginCall call) {
        if (Build.VERSION.SDK_INT < 29 || getPermissionState("activity") == PermissionState.GRANTED) { steps(call); return; }
        requestPermissionForAlias("activity", call, "stepsPermCb");
    }

    @PermissionCallback
    private void stepsPermCb(PluginCall call) { steps(call); }
}
