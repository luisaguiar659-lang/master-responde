package com.masterresponde.app;

import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;

/** Leitura, validação e renderização das regras de resposta automática. */
public final class RuleEngine {
    public static final String KEY_RULES = "rules";
    private static final String STATS_PREFIX = "rule_stats_";

    private RuleEngine() {}

    public static JSONArray load(SharedPreferences prefs) {
        try {
            JSONArray a = new JSONArray(prefs.getString(KEY_RULES, "[]"));
            return a;
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    public static String modeOf(JSONObject rule) {
        String mode = rule == null ? "" : rule.optString("mode", "");
        if (mode.isEmpty()) return rule != null && rule.optBoolean("exact", false)
                ? RuleMatcher.MODE_EXACT : RuleMatcher.MODE_SMART;
        return mode;
    }

    public static int hits(SharedPreferences prefs, String id) {
        return prefs.getInt(STATS_PREFIX + id + "_hits", 0);
    }

    public static long lastHit(SharedPreferences prefs, String id) {
        return prefs.getLong(STATS_PREFIX + id + "_last", 0L);
    }

    public static void recordHit(SharedPreferences prefs, String id) {
        String key = STATS_PREFIX + id;
        prefs.edit().putInt(key + "_hits", hits(prefs, id) + 1)
                .putLong(key + "_last", System.currentTimeMillis()).apply();
    }

    public static int nowMinutes() {
        java.util.Calendar c = java.util.Calendar.getInstance();
        return c.get(java.util.Calendar.HOUR_OF_DAY) * 60 + c.get(java.util.Calendar.MINUTE);
    }

    /** Retorna null quando a regra responde; caso contrário, explica o bloqueio. */
    public static String blockReason(JSONObject rule, String message, int now) {
        if (rule == null) return "regra inválida";
        if (!rule.optBoolean("enabled", true)) return "bloqueada (regra pausada)";
        String trigger = rule.optString("trigger", "").trim();
        if (!RuleMatcher.matches(trigger, message, modeOf(rule))) return "gatilho não corresponde";
        String exclude = rule.optString("exclude", "").trim();
        if (!exclude.isEmpty() && RuleMatcher.matches(exclude, message, RuleMatcher.MODE_SMART)) {
            return "bloqueada por exceção";
        }
        String from = rule.optString("active_from", "").trim();
        String to = rule.optString("active_to", "").trim();
        if (!from.isEmpty() && !to.isEmpty()) {
            int start = RuleMatcher.parseMinutes(from);
            int end = RuleMatcher.parseMinutes(to);
            if (start < 0 || end < 0) return "horário inválido";
            boolean inside = start <= end ? now >= start && now < end : now >= start || now < end;
            if (!inside) return "fora do horário";
        }
        return null;
    }

    public static String render(String template, String name) {
        String s = template == null ? "" : template;
        java.util.Calendar c = java.util.Calendar.getInstance();
        String greeting;
        int hour = c.get(java.util.Calendar.HOUR_OF_DAY);
        if (hour < 12) greeting = "Bom dia";
        else if (hour < 18) greeting = "Boa tarde";
        else greeting = "Boa noite";
        s = s.replace("{nome}", name == null || name.trim().isEmpty() ? "cliente" : name.trim());
        s = s.replace("{saudacao}", greeting);
        s = s.replace("{hora}", new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date()));
        s = s.replace("{data}", new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(new Date()));
        java.util.List<String> options = RuleMatcher.variants(s);
        if (options.size() > 1) {
            int index = ThreadLocalRandom.current().nextInt(options.size());
            return options.get(index);
        }
        return options.isEmpty() ? s.trim() : options.get(0);
    }
}
