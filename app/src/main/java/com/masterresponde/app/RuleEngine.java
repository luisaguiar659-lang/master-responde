package com.masterresponde.app;

import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Calendar;
import java.util.List;
import java.util.Random;

/** Regras de resposta: usado pela tela Regras e pelo atendimento. */
final class RuleEngine {

    static final String KEY_RULES = "text_rules";

    private static final Random RANDOM = new Random();

    private RuleEngine() {}

    static JSONArray load(SharedPreferences prefs) {
        try {
            return new JSONArray(prefs.getString(KEY_RULES, "[]"));
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    /** Regras antigas (sem "mode") mantêm o comportamento anterior. */
    static String modeOf(JSONObject rule) {
        String mode = rule.optString("mode", "");
        if (!mode.isEmpty()) return mode;
        return rule.optBoolean("exact", false)
                ? RuleMatcher.MODE_EXACT : RuleMatcher.MODE_CONTAINS;
    }

    /** null = a regra responde; caso contrário, o motivo. */
    static String blockReason(JSONObject rule, String message, int nowMinutes) {
        if (!RuleMatcher.matches(rule.optString("trigger", ""), modeOf(rule), message)) {
            return "o gatilho não corresponde";
        }
        if (!rule.optBoolean("enabled", true)) return "pausada";
        String text = RuleMatcher.normalize(message);
        for (String word : RuleMatcher.splitList(rule.optString("exclude", ""))) {
            if (RuleMatcher.hasWords(text, RuleMatcher.normalize(word))) {
                return "bloqueada pela palavra \"" + word + "\"";
            }
        }
        String from = rule.optString("active_from", "");
        String to = rule.optString("active_to", "");
        if (!RuleMatcher.inWindow(nowMinutes,
                RuleMatcher.parseMinutes(from), RuleMatcher.parseMinutes(to))) {
            return "fora do horário (" + from + " às " + to + ")";
        }
        return null;
    }

    static int nowMinutes() {
        Calendar c = Calendar.getInstance();
        return c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE);
    }

    static String render(String reply, String contactName) {
        List<String> options = RuleMatcher.variants(reply);
        if (options.isEmpty()) return "";
        int hour = nowMinutes() / 60;
        String greeting = hour >= 5 && hour < 12 ? "Bom dia"
                : hour >= 12 && hour < 18 ? "Boa tarde" : "Boa noite";
        String name = contactName == null ? "" : contactName.trim();
        int space = name.indexOf(' ');
        if (space > 0) name = name.substring(0, space);
        String out = options.get(RANDOM.nextInt(options.size()))
                .replace("{saudacao}", greeting)
                .replace("{nome}", name);
        return name.isEmpty() ? out.replace(", !", "!") : out;
    }

    static int hits(SharedPreferences prefs, String ruleId) {
        return prefs.getInt("rule_hits_" + ruleId, 0);
    }

    static long lastHit(SharedPreferences prefs, String ruleId) {
        return prefs.getLong("rule_last_" + ruleId, 0L);
    }

    static boolean coolingDown(SharedPreferences prefs, JSONObject rule,
                               String ruleId, String contact) {
        long wait = rule.optInt("cooldown_min", 0) * 60000L;
        long last = prefs.getLong("rule_cd_" + ruleId + "_" + contact, 0L);
        return wait > 0 && System.currentTimeMillis() - last < wait;
    }

    static void recordHit(SharedPreferences prefs, String ruleId, String contact) {
        long now = System.currentTimeMillis();
        prefs.edit()
                .putInt("rule_hits_" + ruleId, hits(prefs, ruleId) + 1)
                .putLong("rule_last_" + ruleId, now)
                .putLong("rule_cd_" + ruleId + "_" + contact, now)
                .apply();
    }
}
