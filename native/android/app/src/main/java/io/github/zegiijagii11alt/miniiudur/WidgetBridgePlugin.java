package io.github.zegiijagii11alt.miniiudur;

import android.content.Context;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

/** Апп (JS) өдрийн жагсаалтыг энд өгнө → SharedPreferences-д хадгалаад виджетийг шинэчилнэ. */
@CapacitorPlugin(name = "WidgetBridge")
public class WidgetBridgePlugin extends Plugin {
    @PluginMethod
    public void update(PluginCall call) {
        String json = call.getString("json", "{}");
        Context c = getContext();
        c.getSharedPreferences(TodayWidget.PREFS, Context.MODE_PRIVATE).edit().putString("data", json).apply();
        TodayWidget.refreshAll(c);
        call.resolve();
    }
}
