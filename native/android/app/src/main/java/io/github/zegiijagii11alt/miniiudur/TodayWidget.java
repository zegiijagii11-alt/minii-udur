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
 * Нүүр дэлгэцийн виджет: толгойд өдөр/огноо/хувь, Эм · Ажил · Алхам хайрцаг, гүйцэтгэлийн шугам;
 * доор нь үлдсэн зүйлс хэсэг хэсгээр (Цагтай → Хийх ажил → Тэмдэглэл). Өдөр/харанхуй горимд өөрөө тохирно.
 */
public class TodayWidget extends AppWidgetProvider {
    static final String PREFS = "miniiudur_widget";

    static String todayKey() { return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date()); }

    /** Өнөөдрийн өгөгдөл: {"days":{"2026-12-02":{"day","date","med","task","pct","sum","items":[{"tm","t","s","k","star"}]}}} */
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
        String steps = StepCounter.on(c) ? StepCounter.fmt(StepCounter.today(c)) : "—";
        if (d != null) {
            int pct = d.optInt("pct", -1);
            rv.setTextViewText(R.id.wDay, d.optString("day", "Өнөөдөр"));
            rv.setTextViewText(R.id.wDate, d.optString("date", ""));
            rv.setTextViewText(R.id.wPct, pct >= 0 ? pct + "%" : "—"); // өнөөдрийн гүйцэтгэл (том)
            rv.setTextViewText(R.id.wMedV, nz(d.optString("med", "")));
            rv.setTextViewText(R.id.wTaskV, nz(d.optString("task", "")));
            rv.setProgressBar(R.id.wProg, 100, Math.max(pct, 0), false);
        } else {
            rv.setTextViewText(R.id.wDay, "Өнөөдөр");
            rv.setTextViewText(R.id.wDate, "аппыг нээнэ үү");
            rv.setTextViewText(R.id.wPct, "—");
            rv.setTextViewText(R.id.wMedV, "—");
            rv.setTextViewText(R.id.wTaskV, "—");
            rv.setProgressBar(R.id.wProg, 100, 0, false);
        }
        rv.setTextViewText(R.id.wStepV, steps);
        // Эм / ажил байхгүй бол хайрцаг нь нуугдана; өнгөрсөн шөнийн нойр алхмын өмнө
        rv.setViewVisibility(R.id.wMedBox, d != null && !d.optString("med", "").isEmpty() ? android.view.View.VISIBLE : android.view.View.GONE);
        rv.setViewVisibility(R.id.wTaskBox, d != null && !d.optString("task", "").isEmpty() ? android.view.View.VISIBLE : android.view.View.GONE);
        String sl = SleepTracker.lastNight(c);
        rv.setTextViewText(R.id.wSleepV, sl);
        rv.setViewVisibility(R.id.wSleepBox, sl.isEmpty() ? android.view.View.GONE : android.view.View.VISIBLE);
        // Хийх зүйл үлдээгүй үед: англи хэлний өдрийн үг
        JSONObject w = d == null ? null : d.optJSONObject("word");
        int G = android.view.View.GONE, V = android.view.View.VISIBLE;
        rv.setTextViewText(R.id.wEmptyMsg, d != null && d.optInt("pct", -1) >= 0 ? "🎉 Өнөөдрийн бүх зүйл хийгдсэн" : "Өнөөдөр хийх зүйл алга");
        if (w != null && !w.optString("w").isEmpty()) {
            rv.setTextViewText(R.id.wWord, "🇬🇧 " + w.optString("w") + "  [" + w.optString("p") + "]");
            rv.setTextViewText(R.id.wWordM, w.optString("m"));
            rv.setTextViewText(R.id.wWordEx, "“" + w.optString("ex") + "”\n" + w.optString("tr"));
            rv.setViewVisibility(R.id.wWord, V); rv.setViewVisibility(R.id.wWordM, V); rv.setViewVisibility(R.id.wWordEx, V);
        } else {
            rv.setViewVisibility(R.id.wWord, G); rv.setViewVisibility(R.id.wWordM, G); rv.setViewVisibility(R.id.wWordEx, G);
        }
        String wx = Weather.shortLine(c), tip = Weather.tip(c);   // Улаанбаатарын цаг агаар
        rv.setTextViewText(R.id.wWx, wx);
        rv.setTextViewText(R.id.wWxTip, tip);
        rv.setViewVisibility(R.id.wWxTip, tip.isEmpty() ? android.view.View.GONE : android.view.View.VISIBLE);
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

    static String nz(String s) { return s == null || s.isEmpty() ? "—" : s; }

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        // 30 мин тутам: шөнө дунд өнгөрвөл дараагийн өдөр рүү шилжиж, цаг нь өнгөрсөн зүйл улаан болно
        for (int id : ids) draw(c, m, id);
        m.notifyAppWidgetViewDataChanged(ids, R.id.wList);
    }
}
