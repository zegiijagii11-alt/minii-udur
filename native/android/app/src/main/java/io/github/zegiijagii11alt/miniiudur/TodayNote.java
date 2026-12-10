package io.github.zegiijagii11alt.miniiudur;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import org.json.JSONArray;
import org.json.JSONObject;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Түгжээтэй дэлгэц дээрх байнгын, чимээгүй мэдэгдэл: өнөөдрийн хураангуй + дараагийн зүйл.
 * Виджетийн өгөгдлийг (TodayWidget.todayData) ашиглана. Апп өөрчлөгдөх бүрт, 30 мин тутам, утас асахад шинэчлэгдэнэ.
 */
public class TodayNote extends BroadcastReceiver {
    static final String CH = "today_summary";
    static final int ID = 7001;
    static final String TICK = "io.github.zegiijagii11alt.miniiudur.TODAY_TICK";

    @Override
    public void onReceive(Context c, Intent i) {
        final PendingResult pr = goAsync();
        StepCounter.sample(c, () -> {           // алхам уншаад дараа нь хураангуй, виджетийг шинэчилнэ
            Runnable fin = () -> { try { refresh(c); TodayWidget.refreshAll(c); } finally { pr.finish(); } };
            // Health Connect холбогдсон бол түүнээс зөв тоог уншина (арын уншилтын зөвшөөрөлгүй бол алдаа өгч мэдрэгчийн тоо үлдэнэ)
            // дараа нь цаг агаар (сүлжээ — арын thread)
            Runnable wx = () -> new Thread(() -> { Weather.fetch(c); try { SleepTracker.update(c); } catch (Exception e) { } fin.run(); }).start();
            if (HealthSteps.on(c)) HealthSteps.read(c, 2, r -> wx.run());
            else wx.run();
        });
    }

    static void refresh(Context c) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        boolean on = c.getSharedPreferences(TodayWidget.PREFS, Context.MODE_PRIVATE).getBoolean("lock", false);
        if (!on) { nm.cancel(ID); alarm(c, StepCounter.on(c)); return; }

        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(CH, "Өнөөдрийн хураангуй (түгжээтэй дэлгэц)", NotificationManager.IMPORTANCE_DEFAULT);
            ch.setSound(null, null);
            ch.enableVibration(false);
            ch.setShowBadge(false);
            ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
            nm.createNotificationChannel(ch);
        }

        String title, text;
        StringBuilder big = new StringBuilder();
        JSONObject d = TodayWidget.todayData(c);
        if (d == null) {
            title = "Өнөөдөр";
            text = "Аппыг нээж шинэчилнэ үү";
        } else {
            String now = new SimpleDateFormat("HH:mm", Locale.US).format(new Date());
            String sum = d.optString("sum", "");
            int pct = d.optInt("pct", -1);
            title = "Өнөөдөр · " + sum + (pct >= 0 ? "  · " + pct + "%" : "");
            if (StepCounter.on(c)) title += "  · 👣 " + StepCounter.fmt(StepCounter.today(c));
            String wx = Weather.shortLine(c);
            if (!wx.isEmpty()) title += "  · " + wx;
            String next = null, late = null, untimed = null;
            JSONArray a = d.optJSONArray("items");
            int left = 0;
            if (a != null) for (int k = 0; k < a.length(); k++) {
                JSONObject o = a.optJSONObject(k);
                if (o == null) continue;
                int s = o.optInt("s", -1);
                String tm = o.optString("tm", ""), kind = o.optString("k", "t");
                String t = ("m".equals(kind) ? "💊 " : "e".equals(kind) ? "📅 " : "✅ ") + (o.optInt("star", 0) == 1 ? "★ " : "") + o.optString("t", "");
                if (s == 1) continue;                       // хийсэн
                if ("n".equals(kind)) continue;             // тэмдэглэлийг энд харуулахгүй
                boolean past = !tm.isEmpty() && tm.compareTo(now) < 0;
                if (s == -1 && past) continue;              // өнгөрсөн уулзалт
                String line = (tm.isEmpty() ? "" : tm + "  ") + t;
                if (s == 0) left++;
                if (big.length() > 0) big.append('\n');
                big.append(s == 0 && past ? "⚠ " : "• ").append(line);
                if (s == 0 && past && late == null) late = line;
                else if (!tm.isEmpty() && !past && next == null) next = line;
                else if (tm.isEmpty() && s == 0 && untimed == null) untimed = line;
            }
            if (next != null) text = "Дараагийнх: " + next;
            else if (late != null) text = "Хоцорсон: " + late;
            else if (untimed != null) text = "Үлдсэн: " + untimed;
            else text = "🎉 Өнөөдрийн бүх зүйл хийгдсэн";
            if (late != null && next != null) text += "   ⚠ хоцорсон байна";
            if (left == 0 && big.length() == 0) big.append(text);
            String tip = Weather.tip(c);
            if (!tip.isEmpty()) big.insert(0, "🌡 " + tip + '\n');
        }

        Intent open = c.getPackageManager().getLaunchIntentForPackage(c.getPackageName());
        PendingIntent pi = null;
        if (open != null) {
            open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            pi = PendingIntent.getActivity(c, 2, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        }
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(c, CH) : new Notification.Builder(c);
        b.setSmallIcon(R.drawable.ic_stat_day)
            .setColor(0xFF5B8C7B)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(new Notification.BigTextStyle().bigText(big.length() > 0 ? big.toString() : text))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setCategory(Notification.CATEGORY_STATUS);
        if (Build.VERSION.SDK_INT < 26) b.setPriority(Notification.PRIORITY_DEFAULT).setSound(null).setVibrate(null);
        if (pi != null) b.setContentIntent(pi);
        try { nm.notify(ID, b.build()); } catch (SecurityException e) { /* мэдэгдлийн зөвшөөрөлгүй */ }
        alarm(c, true);
    }

    /** 30 мин тутам шинэчлэх (яг цагийн зөвшөөрөл шаардахгүй). */
    static void alarm(Context c, boolean on) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        Intent i = new Intent(c, TodayNote.class).setAction(TICK);
        PendingIntent pi = PendingIntent.getBroadcast(c, 3, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        if (on) am.setInexactRepeating(AlarmManager.RTC, System.currentTimeMillis() + AlarmManager.INTERVAL_FIFTEEN_MINUTES, AlarmManager.INTERVAL_HALF_HOUR, pi);
        else am.cancel(pi);
    }
}
