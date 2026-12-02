package io.github.zegiijagii11alt.miniiudur;

import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;
import org.json.JSONArray;
import org.json.JSONObject;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Виджетийн жагсаалт хэсэг хэсгээр: «Цагтай» → «Хийх ажил» → «Тэмдэглэл».
 * Мөр бүр: {"tm":"08:00","t":"Амокс · 500мг","s":1|0|-1,"k":"m|t|e|n","star":1}
 * s: 1 = хийсэн (харуулахгүй), 0 = хийх, -1 = уулзалт/тэмдэглэл. Хоцорсон нь улаан, өнгөрсөн уулзалт бүдэг.
 */
public class TodayWidgetService extends RemoteViewsService {
    @Override
    public RemoteViewsFactory onGetViewFactory(Intent intent) { return new Factory(getApplicationContext()); }

    static class Row {
        final boolean sec; final String tm, t, k; final int s; final boolean star;
        Row(String secTitle) { sec = true; t = secTitle; tm = ""; k = ""; s = -1; star = false; }
        Row(JSONObject o) { sec = false; tm = o.optString("tm", ""); t = o.optString("t"); k = o.optString("k", "t"); s = o.optInt("s", -1); star = o.optInt("star", 0) == 1; }
    }

    static class Factory implements RemoteViewsFactory {
        final Context c;
        final List<Row> rows = new ArrayList<>();
        String now = "00:00";
        Factory(Context c) { this.c = c; }
        public void onCreate() {}
        public void onDestroy() {}

        public void onDataSetChanged() {
            rows.clear();
            now = new SimpleDateFormat("HH:mm", Locale.US).format(new Date());
            JSONObject d = TodayWidget.todayData(c);
            JSONArray a = d == null ? null : d.optJSONArray("items");
            if (a == null) return;
            List<Row> timed = new ArrayList<>(), tasks = new ArrayList<>(), notes = new ArrayList<>();
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.optJSONObject(i);
                if (o == null || o.optInt("s", -1) == 1) continue; // хийсэн нь алга
                Row r = new Row(o);
                if ("n".equals(r.k)) notes.add(r);
                else if (!r.tm.isEmpty()) timed.add(r);
                else tasks.add(r);
            }
            if (!timed.isEmpty()) { rows.add(new Row("Цагтай")); rows.addAll(timed); }
            if (!tasks.isEmpty()) { rows.add(new Row("Хийх ажил")); rows.addAll(tasks); }
            if (!notes.isEmpty()) { rows.add(new Row("Тэмдэглэл")); rows.addAll(notes); }
        }

        public int getCount() { return rows.size(); }

        int col(int id) { return c.getResources().getColor(id, null); }

        int dot(String k) {
            switch (k) {
                case "m": return 0xFFC96B6B; // эм
                case "e": return 0xFF6F9FD2; // уулзалт
                case "n": return 0xFFCF9A3A; // тэмдэглэл
                default: return 0xFF5B8C7B;  // ажил
            }
        }

        public RemoteViews getViewAt(int i) {
            if (i >= rows.size()) return new RemoteViews(c.getPackageName(), R.layout.widget_row);
            Row r = rows.get(i);
            if (r.sec) {
                RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_sec);
                v.setTextViewText(R.id.wSec, r.t);
                return v;
            }
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_row);
            boolean past = !r.tm.isEmpty() && r.tm.compareTo(now) < 0;
            boolean late = r.s == 0 && past, gone = r.s == -1 && past && !"n".equals(r.k);
            v.setTextColor(R.id.wDot, dot(r.k));
            if (r.tm.isEmpty()) v.setViewVisibility(R.id.wTime, android.view.View.GONE);
            else {
                v.setViewVisibility(R.id.wTime, android.view.View.VISIBLE);
                v.setTextViewText(R.id.wTime, r.tm);
                v.setInt(R.id.wTime, "setBackgroundResource", late ? R.drawable.w_chip_late : R.drawable.w_chip);
                v.setTextColor(R.id.wTime, late ? col(R.color.w_late) : gone ? col(R.color.w_past) : col(R.color.w_ink));
            }
            v.setTextViewText(R.id.wItem, (r.star ? "★ " : "") + r.t);
            v.setTextColor(R.id.wItem, late ? col(R.color.w_late) : gone || "n".equals(r.k) ? col(R.color.w_past) : col(R.color.w_ink));
            v.setTextViewText(R.id.wTag, late ? "хоцорсон" : "");
            v.setOnClickFillInIntent(R.id.wRow, new Intent());
            return v;
        }

        public RemoteViews getLoadingView() { return null; }
        public int getViewTypeCount() { return 2; }
        public long getItemId(int i) { return i; }
        public boolean hasStableIds() { return false; }
    }
}
