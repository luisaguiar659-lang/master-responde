package com.masterresponde.app;

import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Random;

public final class RuleEngine {
    public static final String KEY_RULES = "rules";
    private static final String KEY_STATS = "rule_stats";
    private RuleEngine() {}

    public static JSONArray load(SharedPreferences prefs) {
        try { return new JSONArray(prefs.getString(KEY_RULES, "[]")); }
        catch (Exception e) { return new JSONArray(); }
    }

    public static String modeOf(JSONObject rule) {
        String mode = rule == null ? "" : rule.optString("mode", "");
        if (mode.isEmpty()) return rule != null && rule.optBoolean("exact", false)
                ? RuleMatcher.MODE_EXACT : RuleMatcher.MODE_SMART;
        return mode;
    }

    public static int nowMinutes() {
        java.util.Calendar c = java.util.Calendar.getInstance();
        return c.get(java.util.Calendar.HOUR_OF_DAY) * 60 + c.get(java.util.Calendar.MINUTE);
    }

    public static String blockReason(JSONObject rule, String message, int now) {
        if (rule == null) return "regra inválida";
        if (!rule.optBoolean("enabled", true)) return "bloqueada (pausada)";
        String trigger = rule.optString("trigger", "");
        if (!RuleMatcher.matches(trigger, message, modeOf(rule))) return "gatilho não corresponde";
        String exclude = rule.optString("exclude", "");
        for (String term : RuleMatcher.splitList(exclude)) {
            if (RuleMatcher.matches(term, message, RuleMatcher.MODE_CONTAINS))
                return "bloqueada por exceção";
        }
        String from = rule.optString("active_from", "");
        String to = rule.optString("active_to", "");
        if (!from.isEmpty() && !to.isEmpty()) {
            int start = RuleMatcher.parseMinutes(from), end = RuleMatcher.parseMinutes(to);
            if (start >= 0 && end >= 0) {
                boolean inside = start <= end ? now >= start && now <= end : now >= start || now <= end;
                if (!inside) return "fora do horário";
            }
        }
        return null;
    }

    public static String render(String template, String name) {
        Date date = new Date();
        String greeting = new SimpleDateFormat("HH", Locale.getDefault()).format(date);
        int hour;
        try { hour = Integer.parseInt(greeting); } catch (Exception e) { hour = 12; }
        String salutation = hour < 12 ? "Bom dia" : hour < 18 ? "Boa tarde" : "Boa noite";
        String time = new SimpleDateFormat("HH:mm", Locale.getDefault()).format(date);
        String day = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(date);
        String result = template == null ? "" : template;
        result = result.replace("{nome}", name == null ? "" : name)
                .replace("{saudacao}", salutation)
                .replace("{hora}", time).replace("{data}", day);
        java.util.List<String> variants = RuleMatcher.variants(result);
        if (variants.size() > 1) return variants.get(new Random().nextInt(variants.size()));
        return result;
    }

    public static int hits(SharedPreferences prefs, String id) {
        return prefs.getInt(KEY_STATS + "_" + id + "_hits", 0);
    }

    public static long lastHit(SharedPreferences prefs, String id) {
        return prefs.getLong(KEY_STATS + "_" + id + "_last", 0L);
    }

    public static void recordHit(SharedPreferences prefs, String id) {
        prefs.edit().putInt(KEY_STATS + "_" + id + "_hits", hits(prefs, id) + 1)
                .putLong(KEY_STATS + "_" + id + "_last", System.currentTimeMillis()).apply();
    }
}
