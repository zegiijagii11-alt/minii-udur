package io.github.zegiijagii11alt.miniiudur;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Улаанбаатарын цаг агаар (Open-Meteo, түлхүүргүй) — виджет, түгжээтэй дэлгэцэд.
 * 30 мин тутмын TodayNote tick болон апп нээх үед арын thread-ээр татна. Сүлжээг үндсэн thread дээр дуудаж болохгүй.
 */
public class Weather {
    static final String P = "miniiudur_wx";
    static final String URL_S = "https://api.open-meteo.com/v1/forecast?latitude=47.92&longitude=106.92"
        + "&current=temperature_2m,apparent_temperature,weather_code,is_day,wind_speed_10m"
        + "&daily=temperature_2m_min,temperature_2m_max&timezone=Asia%2FUlaanbaatar&forecast_days=1&wind_speed_unit=ms";

    /** Сүүлийн татсанаас 25 мин өнгөрсөн бол дахин татна (блоклоно — арын thread-ээс дууд). */
    static void fetch(Context c) {
        SharedPreferences p = c.getSharedPreferences(P, Context.MODE_PRIVATE);
        if (System.currentTimeMillis() - p.getLong("at", 0) < 25 * 60000L) return;
        HttpURLConnection h = null;
        try {
            h = (HttpURLConnection) new URL(URL_S).openConnection();
            h.setConnectTimeout(4000);
            h.setReadTimeout(4000);
            if (h.getResponseCode() != 200) return;
            StringBuilder sb = new StringBuilder();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(h.getInputStream(), "UTF-8"))) {
                String l; while ((l = r.readLine()) != null) sb.append(l);
            }
            JSONObject j = new JSONObject(sb.toString()), cu = j.getJSONObject("current");
            JSONObject d = j.optJSONObject("daily");
            JSONObject o = new JSONObject()
                .put("t", cu.getDouble("temperature_2m"))
                .put("f", cu.getDouble("apparent_temperature"))
                .put("c", cu.getInt("weather_code"))
                .put("day", cu.optInt("is_day", 1))
                .put("w", cu.optDouble("wind_speed_10m", 0));
            if (d != null) {
                o.put("min", d.getJSONArray("temperature_2m_min").getDouble(0));
                o.put("max", d.getJSONArray("temperature_2m_max").getDouble(0));
            }
            p.edit().putString("d", o.toString()).putLong("at", System.currentTimeMillis()).apply();
        } catch (Exception e) {
            // сүлжээгүй — хуучин мэдээ үлдэнэ
        } finally { if (h != null) h.disconnect(); }
    }

    /** Арын thread-ээр татаад дараа нь виджет, түгжээтэй дэлгэцийг шинэчилнэ. */
    static void fetchAsync(Context c) {
        SharedPreferences p = c.getSharedPreferences(P, Context.MODE_PRIVATE);
        if (System.currentTimeMillis() - p.getLong("at", 0) < 25 * 60000L) return;
        new Thread(() -> { fetch(c); TodayWidget.refreshAll(c); TodayNote.refresh(c); }).start();
    }

    /** 3 цагаас хуучин бол null. */
    static JSONObject data(Context c) {
        SharedPreferences p = c.getSharedPreferences(P, Context.MODE_PRIVATE);
        if (System.currentTimeMillis() - p.getLong("at", 0) > 3 * 3600000L) return null;
        try { return new JSONObject(p.getString("d", "")); } catch (Exception e) { return null; }
    }

    static String icon(int code, boolean night) {
        if (code == 0) return night ? "🌙" : "☀️";
        if (code <= 2) return night ? "☁️" : "🌤";
        if (code == 3) return "☁️";
        if (code == 45 || code == 48) return "🌫";
        if ((code >= 71 && code <= 77) || code == 85 || code == 86) return "🌨";
        if (code >= 95) return "⛈";
        if (code >= 51) return "🌧";
        return "🌡";
    }

    static String deg(double v) { long r = Math.round(v); return (r > 0 ? "+" : "") + r + "°"; }

    /** "🌙 −26°" */
    static String shortLine(Context c) {
        JSONObject o = data(c);
        if (o == null) return "";
        return icon(o.optInt("c"), o.optInt("day", 1) == 0) + " " + deg(o.optDouble("t"));
    }

    /** Хувцасны зөвлөгөө: "Мэдрэгдэх −31° · Маш хүйтэн! Малгай, бээлий, ороолт 🧤🧣" */
    static String tip(Context c) {
        JSONObject o = data(c);
        if (o == null) return "";
        double f = o.optDouble("f"), m = Math.min(f, o.optDouble("min", f));
        int code = o.optInt("c");
        String a;
        if (m <= -30) a = "Маш хүйтэн! Малгай, бээлий, ороолт 🧤🧣";
        else if (m <= -15) a = "Хүйтэн байна, дулаан хувцаслаарай 🧣";
        else if (m <= 0) a = "Хүйтэвтэр, дулаан хүрэм өмсөөрэй 🧥";
        else if (m <= 12) a = "Сэрүүхэн, хүрэм авч яваарай";
        else if (f >= 28) a = "Халуун байна, ус их уугаарай 💧";
        else a = "Тааламжтай цаг агаар";
        if ((code >= 71 && code <= 77) || code == 85 || code == 86) a += " · цастай, болгоомжтой алхаарай";
        else if ((code >= 51 && code <= 67) || (code >= 80 && code <= 82) || code >= 95) a += " · шүхрээ аваарай ☂";
        return "Мэдрэгдэх " + deg(f) + " · " + a;
    }
}
