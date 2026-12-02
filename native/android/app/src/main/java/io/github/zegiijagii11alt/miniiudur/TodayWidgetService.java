package io.github.zegiijagii11alt.miniiudur;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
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
 * Виджетийн жагсаалт. Мөр бүр: {"tm":"08:00","t":"💊 Амокс · 500мг","s":1|0|-1}
 * s: 1 = хийсэн (харуулахгүй), 0 = хийх ёстой, -1 = уулзалт/тэмдэглэл (чагтлахгүй).
 * Цаг нь өнгөрсөн, хийгээгүй зүйл улаан; өнгөрсөн уулзалт бүдэг.
 */
public class TodayWidgetService extends RemoteViewsService {
    @Override
    public RemoteViewsFactory onGetViewFactory(Intent intent) { return new Factory(getApplicationContext()); }

    static class Factory implements RemoteViewsFactory {
        final Context c;
        final List<String> tm = new ArrayList<>(), txt = new ArrayList<>();
        final List<Integer> st = new ArrayList<>();
        String now = "00:00";
        Factory(Context c) { this.c = c; }
        public void onCreate() {}
        public void onDestroy() {}
        public void onDataSetChanged() {
            tm.clear(); txt.clear(); st.clear();
            now = new SimpleDateFormat("HH:mm", Locale.US).format(new Date());
            JSONObject d = TodayWidget.todayData(c);
            JSONArray a = d == null ? null : d.optJSONArray("items");
            if (a == null) return;
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.optJSONObject(i);
                if (o == null || o.optInt("s", -1) == 1) continue; // хийсэн нь жагсаалтаас алга
                tm.add(o.optString("tm", ""));
                txt.add(o.optString("t"));
                st.add(o.optInt("s", -1));
            }
        }
        public int getCount() { return txt.size(); }
        public RemoteViews getViewAt(int i) {
            RemoteViews r = new RemoteViews(c.getPackageName(), R.layout.widget_row);
            if (i >= txt.size()) return r;
            String t = tm.get(i);
            int s = st.get(i);
            boolean past = !t.isEmpty() && t.compareTo(now) < 0;
            int timeCol, textCol;
            if (s == 0 && past) { timeCol = Color.parseColor("#C0473D"); textCol = Color.parseColor("#C0473D"); } // хоцорсон
            else if (s == -1 && past) { timeCol = Color.parseColor("#A9A69D"); textCol = Color.parseColor("#A9A69D"); } // өнгөрсөн уулзалт
            else { timeCol = Color.parseColor("#5B8C7B"); textCol = Color.parseColor("#2E2E2B"); }
            r.setTextViewText(R.id.wTime, t);
            r.setTextColor(R.id.wTime, timeCol);
            r.setTextViewText(R.id.wItem, txt.get(i));
            r.setTextColor(R.id.wItem, textCol);
            r.setOnClickFillInIntent(R.id.wRow, new Intent());
            return r;
        }
        public RemoteViews getLoadingView() { return null; }
        public int getViewTypeCount() { return 1; }
        public long getItemId(int i) { return i; }
        public boolean hasStableIds() { return false; }
    }
}
