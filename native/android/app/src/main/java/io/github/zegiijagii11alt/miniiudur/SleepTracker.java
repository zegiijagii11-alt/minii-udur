package io.github.zegiijagii11alt.miniiudur;

import android.app.AppOpsManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.os.Process;
import android.provider.Settings;
import org.json.JSONArray;
import org.json.JSONObject;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

/**
 * Нойр: 22:00 – 09:30 хооронд утасны дэлгэц унтарснаас асах хүртэл = унтсан, шөнө дэлгэц асвал = сэрсэн.
 * Android-ын «Ашиглалтын мэдээлэл» (Usage access)-ээс дэлгэц асч/унтарсан цагийг уншина — арын үйлчилгээ хэрэггүй,
 * апп хаалттай байсан ч дараа нь нээхэд тооцоолно. Систем ~7 хоногийн мэдээлэл хадгалдаг тул тооцоолсныг prefs-д хадгална.
 * Шөнө бүр өглөөний огноогоор: {"bed":"23:10","wake":"06:30","min":410,"wk":[{"t":"02:14","m":5},...]}
 */
public class SleepTracker {
    static final String P = "miniiudur_sleep";
    static final int FROM_H = 22, FROM_M = 0, TO_H = 9, TO_M = 30;
    static final long BED_MIN_MS = 20 * 60000L; // эхний 20+ минут унтарсан үеэс «унтсан» гэж тооцно (утас ашиглаж байхад түр унтрахыг тоолохгүй)

    static boolean available() { return Build.VERSION.SDK_INT >= 28; }

    static boolean permitted(Context c) {
        try {
            AppOpsManager ao = (AppOpsManager) c.getSystemService(Context.APP_OPS_SERVICE);
            int m = Build.VERSION.SDK_INT >= 29
                ? ao.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.getPackageName())
                : ao.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.getPackageName());
            return m == AppOpsManager.MODE_ALLOWED;
        } catch (Exception e) { return false; }
    }

    /** «Ашиглалтын мэдээлэлд хандах» тохиргоог нээнэ (тэнд «Миний өдөр»-ийг асаана). */
    static void openSettings(Context c) {
        Intent i = new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            Intent j = new Intent(i).setData(Uri.parse("package:" + c.getPackageName()));
            c.startActivity(j);
        } catch (Exception e) {
            try { c.startActivity(i); } catch (Exception ignored) { }
        }
    }

    /** Виджетэд: өнгөрсөн шөнийн нойр «7ц 05м», мэдээлэлгүй бол "". */
    static String lastNight(Context c) {
        try {
            JSONObject h = new JSONObject(c.getSharedPreferences(P, Context.MODE_PRIVATE).getString("hist", "{}"));
            JSONObject n = h.optJSONObject(new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date()));
            if (n == null) return "";
            int m = n.optInt("min", 0);
            return m / 60 + "ц " + String.format(Locale.US, "%02d", m % 60) + "м";
        } catch (Exception e) { return ""; }
    }

    static String hm(long t) { return new SimpleDateFormat("HH:mm", Locale.US).format(new Date(t)); }

    /** Сүүлийн 8 шөнийг тооцоолж хадгална, бүх түүхийг JSON мөрөөр буцаана. */
    static String update(Context c) {
        SharedPreferences sp = c.getSharedPreferences(P, Context.MODE_PRIVATE);
        JSONObject hist;
        try { hist = new JSONObject(sp.getString("hist", "{}")); } catch (Exception e) { hist = new JSONObject(); }
        if (available() && permitted(c)) {
            UsageStatsManager um = (UsageStatsManager) c.getSystemService(Context.USAGE_STATS_SERVICE);
            long now = System.currentTimeMillis();
            for (int k = 0; k < 8; k++) {
                Calendar e = Calendar.getInstance();
                e.add(Calendar.DAY_OF_MONTH, -k);
                e.set(Calendar.HOUR_OF_DAY, TO_H); e.set(Calendar.MINUTE, TO_M); e.set(Calendar.SECOND, 0); e.set(Calendar.MILLISECOND, 0);
                long end = e.getTimeInMillis();
                if (end > now) continue;                       // энэ шөнө дуусаагүй
                Calendar s = (Calendar) e.clone();
                s.add(Calendar.DAY_OF_MONTH, -1);
                s.set(Calendar.HOUR_OF_DAY, FROM_H); s.set(Calendar.MINUTE, FROM_M);
                String key = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(e.getTime());
                try {
                    JSONObject n = night(um, s.getTimeInMillis(), end);
                    if (n != null) hist.put(key, n);
                } catch (Exception ignored) { }
            }
            // 62 хоногоос хуучныг хаяна
            Calendar old = Calendar.getInstance(); old.add(Calendar.DAY_OF_MONTH, -62);
            String cut = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(old.getTime());
            List<String> rm = new ArrayList<>();
            for (Iterator<String> it = hist.keys(); it.hasNext(); ) { String d = it.next(); if (d.compareTo(cut) < 0) rm.add(d); }
            for (String d : rm) hist.remove(d);
            sp.edit().putString("hist", hist.toString()).apply();
        }
        return hist.toString();
    }

    /** Нэг шөнө [start, end]: дэлгэц унтарсан үеүдийг нийлүүлнэ. Мэдээлэлгүй бол null. */
    static JSONObject night(UsageStatsManager um, long start, long end) throws Exception {
        UsageEvents ev = um.queryEvents(start - 12 * 3600000L, end);
        if (ev == null) return null;
        UsageEvents.Event x = new UsageEvents.Event();
        Boolean on = null;                                  // 22:00 цагт дэлгэц асаалттай байсан уу
        List<long[]> chg = new ArrayList<>();               // [цаг, 1=асав / 0=унтрав]
        boolean any = false;
        while (ev.hasNextEvent()) {
            ev.getNextEvent(x);
            int t = x.getEventType();
            if (t != UsageEvents.Event.SCREEN_INTERACTIVE && t != UsageEvents.Event.SCREEN_NON_INTERACTIVE) continue;
            any = true;
            boolean o = t == UsageEvents.Event.SCREEN_INTERACTIVE;
            long ts = x.getTimeStamp();
            if (ts <= start) on = o;
            else if (ts < end) chg.add(new long[]{ts, o ? 1 : 0});
        }
        if (!any) return null;                              // систем энэ өдрийн мэдээллийг устгасан
        boolean cur = on == null ? true : on;
        // Унтарсан үеүд [эхлэл, төгсгөл]
        List<long[]> off = new ArrayList<>();
        long from = cur ? -1 : start;
        for (long[] ch : chg) {
            if (ch[1] == 0 && cur) { from = ch[0]; cur = false; }
            else if (ch[1] == 1 && !cur) { off.add(new long[]{from, ch[0]}); cur = true; }
        }
        if (!cur) off.add(new long[]{from, end});
        // Унтсан цаг = эхний 20+ минутын унтарсан үе
        int b = -1;
        for (int i = 0; i < off.size(); i++) if (off.get(i)[1] - off.get(i)[0] >= BED_MIN_MS) { b = i; break; }
        if (b < 0) return null;
        long bed = off.get(b)[0], wake = off.get(off.size() - 1)[1], ms = 0;
        JSONArray wk = new JSONArray();
        for (int i = b; i < off.size(); i++) {
            ms += off.get(i)[1] - off.get(i)[0];
            if (i > b) {                                    // өмнөх унтарсан үе ба энэ хоорондох асаалттай үе = сэрсэн
                long a = off.get(i - 1)[1], z = off.get(i)[0];
                wk.put(new JSONObject().put("t", hm(a)).put("m", Math.max(1, Math.round((z - a) / 60000.0))));
            }
        }
        JSONObject n = new JSONObject();
        n.put("bed", hm(bed));
        n.put("wake", hm(wake));
        n.put("min", Math.round(ms / 60000.0));
        n.put("wk", wk);
        return n;
    }
}
