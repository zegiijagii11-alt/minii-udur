package io.github.zegiijagii11alt.miniiudur;

import android.Manifest;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import org.json.JSONObject;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Iterator;
import java.util.Locale;

/**
 * Өдөр бүрийн алхам — утасны алхам тоологч мэдрэгч (TYPE_STEP_COUNTER, утас асснаас хойшх нийт тоо).
 * 30 мин тутам (TodayNote alarm) болон апп нээх үед уншиж, өдөр бүрийн дүнг хадгална. Утас дахин асвал тоо 0-ээс эхэлдгийг тооцно.
 */
public class StepCounter {
    static final String P = "miniiudur_steps";

    interface Done { void run(); }

    static boolean available(Context c) {
        SensorManager sm = (SensorManager) c.getSystemService(Context.SENSOR_SERVICE);
        return sm != null && sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) != null;
    }

    static boolean permitted(Context c) {
        return Build.VERSION.SDK_INT < 29 || c.checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED;
    }

    static boolean on(Context c) { return c.getSharedPreferences(P, Context.MODE_PRIVATE).getBoolean("on", false); }

    /** Мэдрэгчийн одоогийн утгыг нэг удаа уншаад хадгална (4 сек-ээс удвал алгасна). */
    static void sample(Context c, Done done) {
        if (!available(c) || !permitted(c)) { done.run(); return; }
        final SensorManager sm = (SensorManager) c.getSystemService(Context.SENSOR_SERVICE);
        final Sensor s = sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER);
        final boolean[] fin = {false};
        final Handler h = new Handler(Looper.getMainLooper());
        final SensorEventListener l = new SensorEventListener() {
            @Override public void onSensorChanged(SensorEvent e) {
                if (fin[0]) return;
                fin[0] = true;
                sm.unregisterListener(this);
                record(c, (long) e.values[0]);
                done.run();
            }
            @Override public void onAccuracyChanged(Sensor sensor, int a) {}
        };
        sm.registerListener(l, s, SensorManager.SENSOR_DELAY_NORMAL, h);
        h.postDelayed(() -> { if (!fin[0]) { fin[0] = true; sm.unregisterListener(l); done.run(); } }, 4000);
    }

    static synchronized void record(Context c, long counter) {
        SharedPreferences p = c.getSharedPreferences(P, Context.MODE_PRIVATE);
        String day = TodayWidget.todayKey();
        long last = p.getLong("last", -1);
        String d0 = p.getString("day", day);
        long acc = p.getLong("acc", 0);
        JSONObject hist;
        try { hist = new JSONObject(p.getString("hist", "{}")); } catch (Exception e) { hist = new JSONObject(); }
        long delta = last < 0 ? 0 : (counter >= last ? counter - last : counter); // утас дахин ассан бол тоо 0-ээс
        if (delta > 60000) delta = 0; // алдаатай үсрэлт
        if (!day.equals(d0)) {
            try { hist.put(d0, acc); } catch (Exception e) { }
            acc = 0;
        }
        acc += delta;
        try {
            hist.put(day, acc);
            Calendar cal = Calendar.getInstance();
            cal.add(Calendar.DAY_OF_YEAR, -62);
            String cut = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.getTime());
            for (Iterator<String> it = hist.keys(); it.hasNext(); ) { if (it.next().compareTo(cut) < 0) it.remove(); }
        } catch (Exception e) { }
        p.edit().putLong("last", counter).putString("day", day).putLong("acc", acc).putString("hist", hist.toString()).apply();
    }

    /** Health Connect-ийн өдөр бүрийн дүнгээр түүхийг дарж бичнэ (тэдгээр нь зөв). Өнөөдрийн тоо = HC-ийн тоо, дараагийн
     *  мэдрэгчийн нэмэгдэл түүн дээр түр нэмэгдэж, дараагийн HC уншилтаар засагдана. */
    static synchronized void putHc(Context c, JSONObject days) {
        SharedPreferences p = c.getSharedPreferences(P, Context.MODE_PRIVATE);
        String day = TodayWidget.todayKey();
        JSONObject hist;
        try { hist = new JSONObject(p.getString("hist", "{}")); } catch (Exception e) { hist = new JSONObject(); }
        for (Iterator<String> it = days.keys(); it.hasNext(); ) {
            String k = it.next();
            try { hist.put(k, days.getLong(k)); } catch (Exception e) { }
        }
        long acc = days.optLong(day, hist.optLong(day, 0));
        try { hist.put(day, acc); } catch (Exception e) { }
        p.edit().putString("day", day).putLong("acc", acc).putString("hist", hist.toString())
            .putLong("hcAt", System.currentTimeMillis()).apply();
    }

    static long today(Context c) {
        SharedPreferences p = c.getSharedPreferences(P, Context.MODE_PRIVATE);
        return TodayWidget.todayKey().equals(p.getString("day", "")) ? p.getLong("acc", 0) : 0;
    }

    static String history(Context c) { return c.getSharedPreferences(P, Context.MODE_PRIVATE).getString("hist", "{}"); }

    static String fmt(long n) { return String.format(Locale.US, "%,d", n); }
}
