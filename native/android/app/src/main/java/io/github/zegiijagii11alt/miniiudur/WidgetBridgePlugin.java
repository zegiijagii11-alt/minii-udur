package io.github.zegiijagii11alt.miniiudur;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

/** Апп (JS) ↔ Android: виджетийн өгөгдөл хадгалах, холбоосыг гадны хөтөч/апп-аар нээх. */
@CapacitorPlugin(name = "WidgetBridge")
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
}
