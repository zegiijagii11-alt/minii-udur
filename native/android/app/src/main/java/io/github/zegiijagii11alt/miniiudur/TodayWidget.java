package io.github.zegiijagii11alt.miniiudur;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.widget.RemoteViews;
import org.json.JSONObject;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Нүүр дэлгэцийн виджет: зөвхөн өнөөдрийн эм, ажил, тэмдэглэл ар араасаа (гүйлгэдэг жагсаалт). */
public class TodayWidget extends AppWidgetProvider {
    static final String PREFS = "miniiudur_widget";

    static String todayKey() { return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date()); }

    /** Өнөөдрийн өгөгдөл: {"days":{"2026-12-01":{"head":"...","items":[...]}}} */
    static JSONObject todayData(Context c) {
        try {
            JSONObject all = new JSONObject(c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("data", "{}"));
            JSONObject days = all.optJSONObject("days");
            return days == null ? null : days.optJSONObject(todayKey());
        } catch (Exception e) { return null; }
    }

    static void refreshAll(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[] ids = m.getAppWidgetIds(new ComponentName(c, TodayWidget.class));
        if (ids.length == 0) return;
        for (int id : ids) draw(c, m, id);
        m.notifyAppWidgetViewDataChanged(ids, R.id.wList);
    }

    static void draw(Context c, AppWidgetManager m, int id) {
        RemoteViews rv = new RemoteViews(c.getPackageName(), R.layout.widget_today);
        JSONObject d = todayData(c);
        rv.setTextViewText(R.id.wHead, d != null ? d.optString("head", "Өнөөдөр") : "Өнөөдөр · аппыг нээж шинэчилнэ үү");
        Intent svc = new Intent(c, TodayWidgetService.class);
        svc.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
        svc.setData(Uri.parse("miniiudur://widget/" + id));
        rv.setRemoteAdapter(R.id.wList, svc);
        rv.setEmptyView(R.id.wList, R.id.wEmpty);
        Intent open = c.getPackageManager().getLaunchIntentForPackage(c.getPackageName());
        if (open != null) {
            open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            int fl = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
            PendingIntent pi = PendingIntent.getActivity(c, 0, open, fl);
            rv.setOnClickPendingIntent(R.id.wHead, pi);
            rv.setOnClickPendingIntent(R.id.wEmpty, pi);
            rv.setPendingIntentTemplate(R.id.wList, pi);
        }
        m.updateAppWidget(id, rv);
    }

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        for (int id : ids) draw(c, m, id);
        m.notifyAppWidgetViewDataChanged(ids, R.id.wList); // шөнө дунд өнгөрвөл маргаашийн жагсаалт руу шилжинэ
    }
}
