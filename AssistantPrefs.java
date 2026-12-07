package vn.namtrinh.assistant.core;

import android.content.Context;
import android.content.SharedPreferences;

public final class AssistantPrefs {
    private static final String FILE = "assistant_settings";
    private AssistantPrefs() {}
    private static SharedPreferences p(Context c) { return c.getSharedPreferences(FILE, Context.MODE_PRIVATE); }
    public static String maleName(Context c) { return p(c).getString("male_name", "Nam"); }
    public static String femaleName(Context c) { return p(c).getString("female_name", "Trinh"); }
    public static void names(Context c, String male, String female) {
        p(c).edit().putString("male_name", clean(male, "Nam")).putString("female_name", clean(female, "Trinh")).apply();
    }
    public static String active(Context c) { return p(c).getString("active_persona", "male"); }
    public static void active(Context c, String value) { p(c).edit().putString("active_persona", value).apply(); }
    public static int idleSeconds(Context c) { return p(c).getInt("idle_seconds", 90); }
    public static void idleSeconds(Context c, int v) { p(c).edit().putInt("idle_seconds", Math.max(60, Math.min(120, v))).apply(); }
    private static String clean(String s, String fallback) { if (s == null || s.trim().isEmpty()) return fallback; return s.trim().replaceAll("\\s+", " "); }
}
