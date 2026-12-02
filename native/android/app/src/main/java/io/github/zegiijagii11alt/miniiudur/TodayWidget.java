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

/**
 * Нүүр дэлгэцийн виджет: өнөөдрийн хураангуй (эм, ажил, уулзалт, гүйцэтгэлийн шугам)
 * + үлдсэн зүйлсийн жагсаалт (хийсэн нь алга болно, цаг нь өнгөрсөн нь улаан).
 */
public class TodayWidget extends AppWidgetProvider {
    static final String PREFS = "miniiudur_widget";

    static String todayKey() { return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date()); }

    /** Өнөөдрийн өгөгдөл: {"days":{"2026-12-02":{"title","sum","pct","items":[{"tm","t","s"}]}}} */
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
        if (d != null) {
            int pct = d.optInt("pct", -1);
            rv.setTextViewText(R.id.wTitle, d.optString("title", "Өнөөдөр"));
            String sum = d.optString("sum", "");
            if (StepCounter.on(c)) sum += "    👣 " + StepCounter.fmt(StepCounter.today(c));
            rv.setTextViewText(R.id.wSum, sum);
            rv.setTextViewText(R.id.wPct, pct >= 0 ? pct + "%" : "");
            rv.setProgressBar(R.id.wProg, 100, Math.max(pct, 0), false);
        } else {
            rv.setTextViewText(R.id.wTitle, "Өнөөдөр");
            rv.setTextViewText(R.id.wSum, "Аппыг нээж шинэчилнэ үү");
            rv.setTextViewText(R.id.wPct, "");
            rv.setProgressBar(R.id.wProg, 100, 0, false);
        }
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
            rv.setOnClickPendingIntent(R.id.wHeadBox, pi);
            rv.setOnClickPendingIntent(R.id.wEmpty, pi);
            rv.setPendingIntentTemplate(R.id.wList, pi);
        }
        m.updateAppWidget(id, rv);
    }

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        // 30 мин тутам: шөнө дунд өнгөрвөл дараагийн өдөр рүү шилжиж, цаг нь өнгөрсөн зүйл улаан болно
        for (int id : ids) draw(c, m, id);
        m.notifyAppWidgetViewDataChanged(ids, R.id.wList);
    }
}
