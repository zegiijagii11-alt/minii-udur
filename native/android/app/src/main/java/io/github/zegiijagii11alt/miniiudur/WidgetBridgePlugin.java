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
import com.getcapacitor.annotation.CapacitorPlugin;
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

    /** Алхам: одоогийн утгыг уншаад өдөр бүрийн түүхийг буцаана {available, permitted, hist:"{date:n}"}. */
    @PluginMethod
    public void steps(PluginCall call) {
        final Context c = getContext();
        final JSObject r = new JSObject();
        r.put("available", StepCounter.available(c));
        r.put("permitted", StepCounter.permitted(c));
        if (StepCounter.permitted(c) && StepCounter.available(c)) {
            c.getSharedPreferences(StepCounter.P, Context.MODE_PRIVATE).edit().putBoolean("on", true).apply();
            TodayNote.alarm(c, true); // 30 мин тутам тоолно
        }
        StepCounter.sample(c, () -> { r.put("hist", StepCounter.history(c)); call.resolve(r); });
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
