package io.github.zegiijagii11alt.miniiudur;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

/** Виджетийн жагсаалтын мөрүүд. Мөр бүр: {"t":"💊 08:00 Амокс","s":1|0|-1} (1=хийсэн ногоон, 0=хийгээгүй улаан, -1=энгийн). */
public class TodayWidgetService extends RemoteViewsService {
    @Override
    public RemoteViewsFactory onGetViewFactory(Intent intent) { return new Factory(getApplicationContext()); }

    static class Factory implements RemoteViewsFactory {
        final Context c;
        final List<String> txt = new ArrayList<>();
        final List<Integer> st = new ArrayList<>();
        Factory(Context c) { this.c = c; }
        public void onCreate() {}
        public void onDestroy() {}
        public void onDataSetChanged() {
            txt.clear(); st.clear();
            JSONObject d = TodayWidget.todayData(c);
            JSONArray a = d == null ? null : d.optJSONArray("items");
            if (a == null) return;
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.optJSONObject(i);
                if (o == null) continue;
                txt.add(o.optString("t"));
                st.add(o.optInt("s", -1));
            }
        }
        public int getCount() { return txt.size(); }
        public RemoteViews getViewAt(int i) {
            RemoteViews r = new RemoteViews(c.getPackageName(), R.layout.widget_row);
            if (i >= txt.size()) return r;
            int s = st.get(i);
            r.setTextViewText(R.id.wItem, (s == 1 ? "✓ " : s == 0 ? "○ " : "") + txt.get(i));
            r.setTextColor(R.id.wItem, s == 1 ? Color.parseColor("#4E8A5E") : s == 0 ? Color.parseColor("#B5524A") : Color.parseColor("#3A3A36"));
            r.setOnClickFillInIntent(R.id.wItem, new Intent());
            return r;
        }
        public RemoteViews getLoadingView() { return null; }
        public int getViewTypeCount() { return 1; }
        public long getItemId(int i) { return i; }
        public boolean hasStableIds() { return false; }
    }
}
