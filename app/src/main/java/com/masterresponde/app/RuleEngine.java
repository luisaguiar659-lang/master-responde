package com.masterresponde.app;

import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.Random;

/**
 * Lê as regras salvas em "text_rules", decide qual responde a uma mensagem
 * e prepara o texto final (variações + variáveis).
 *
 * Campos de uma regra (todos opcionais, exceto id/trigger/reply):
 *   mode          smart | exact | starts | contains   (regras antigas: exact=true -> exact)
 *   exclude       palavras que BLOQUEIAM a regra (separadas por vírgula)
 *   active_from   "HH:mm"  início da janela de horário
 *   active_to     "HH:mm"  fim da janela (aceita virada de dia)
 *   cooldown_min  minutos sem repetir esta regra para o MESMO contato (0 = sem limite)
 *   enabled       true/false
 */
public final class RuleEngine {

    public static final String KEY_RULES = "text_rules";
    private static final String KEY_STATS = "text_rules_stats";
    private static final String COOLDOWN_PREFIX = "rule_cd|";

    private static final Random RANDOM = new Random();

    private RuleEngine() {
    }

    public static final class Match {
        public final String ruleId;
        public final String trigger;
        public final String reply;      // resposta bruta (com variações e variáveis)
        public final int cooldownMin;

        Match(String ruleId, String trigger, String reply, int cooldownMin) {
            this.ruleId = ruleId;
            this.trigger = trigger;
            this.reply = reply;
            this.cooldownMin = cooldownMin;
        }
    }

    public static String modeOf(JSONObject rule) {
        String mode = rule.optString("mode", "");
        if (!mode.isEmpty()) return mode;
        return rule.optBoolean("exact", false) ? RuleMatcher.MODE_EXACT : RuleMatcher.MODE_SMART;
    }

    /** Por que uma regra não respondeu (usado no simulador). null = ela pode responder. */
    public static String blockReason(JSONObject rule, String incoming, int nowMinutes) {
        if (!rule.optString("category_id", "").isEmpty()) {
            return "regra antiga de categoria (desativada)";
        }
        if (!rule.optBoolean("enabled", true)) return "pausada";
        String trigger = rule.optString("trigger", "");
        if (RuleMatcher.splitList(trigger).isEmpty()) return "sem gatilho";
        if (!RuleMatcher.matches(trigger, incoming, modeOf(rule))) return "mensagem não corresponde";
        if (RuleMatcher.hitsExclusion(rule.optString("exclude", ""), incoming)) {
            return "bloqueada por palavra de exclusão";
        }
        if (!RuleMatcher.inWindow(
                rule.optString("active_from", ""),
                rule.optString("active_to", ""),
                nowMinutes)) {
            return "fora do horário da regra";
        }
        return null;
    }

    /** Primeira regra (na ordem de prioridade) que pode responder, ou null. */
    public static Match find(SharedPreferences prefs, String incoming, String contactKey) {
        JSONArray rules = load(prefs);
        int nowMin = nowMinutes();
        long now = System.currentTimeMillis();

        for (int i = 0; i < rules.length(); i++) {
            JSONObject rule = rules.optJSONObject(i);
            if (rule == null) continue;
            if (blockReason(rule, incoming, nowMin) != null) continue;

            String id = rule.optString("id", String.valueOf(i));
            int cooldown = Math.max(0, rule.optInt("cooldown_min", 0));

            if (cooldown > 0 && contactKey != null) {
                long last = prefs.getLong(COOLDOWN_PREFIX + id + "|" + contactKey, 0L);
                long elapsed = now - last;
                // Regra em cooldown para este contato: deixa passar para a próxima.
                if (last > 0 && elapsed >= 0 && elapsed < cooldown * 60_000L) continue;
            }

            String reply = rule.optString("reply", "").trim();
            if (reply.isEmpty()) continue;

            return new Match(id, rule.optString("trigger", ""), reply, cooldown);
        }
        return null;
    }

    /** Escolhe uma variação e troca as variáveis. */
    public static String render(String rawReply, String contactTitle) {
        String text = RuleMatcher.pickVariant(rawReply, RANDOM);
        Calendar cal = Calendar.getInstance();
        String first = RuleMatcher.firstName(contactTitle);
        String full = first.isEmpty() ? "" : contactTitle.trim();
        String greeting = RuleMatcher.greeting(cal.get(Calendar.HOUR_OF_DAY));
        Date d = cal.getTime();

        text = text.replace("{saudacao}", greeting)
                .replace("{saudação}", greeting)
                .replace("{nome_completo}", full)
                .replace("{hora}", new SimpleDateFormat("HH:mm", Locale.getDefault()).format(d))
                .replace("{data}", new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(d));

        // {nome} some junto com a vírgula/espaço quando o contato não tem nome.
        if (first.isEmpty()) {
            text = text.replaceAll("[ ]*,?[ ]*\\{nome\\}", "");
        } else {
            text = text.replace("{nome}", first);
        }
        return text.trim();
    }

    /** Chamar quando a resposta foi realmente enviada. */
    public static void recordHit(SharedPreferences prefs, Match m, String contactKey) {
        long now = System.currentTimeMillis();
        SharedPreferences.Editor ed = prefs.edit();

        if (m.cooldownMin > 0 && contactKey != null) {
            ed.putLong(COOLDOWN_PREFIX + m.ruleId + "|" + contactKey, now);
        }

        try {
            JSONObject stats = new JSONObject(prefs.getString(KEY_STATS, "{}"));
            JSONObject s = stats.optJSONObject(m.ruleId);
            if (s == null) s = new JSONObject();
            s.put("hits", s.optInt("hits", 0) + 1);
            s.put("last", now);
            stats.put(m.ruleId, s);
            ed.putString(KEY_STATS, stats.toString());
        } catch (Exception ignored) {
        }
        ed.apply();
    }

    public static int hits(SharedPreferences prefs, String ruleId) {
        try {
            JSONObject s = new JSONObject(prefs.getString(KEY_STATS, "{}")).optJSONObject(ruleId);
            return s == null ? 0 : s.optInt("hits", 0);
        } catch (Exception e) {
            return 0;
        }
    }

    public static long lastHit(SharedPreferences prefs, String ruleId) {
        try {
            JSONObject s = new JSONObject(prefs.getString(KEY_STATS, "{}")).optJSONObject(ruleId);
            return s == null ? 0L : s.optLong("last", 0L);
        } catch (Exception e) {
            return 0L;
        }
    }

    public static JSONArray load(SharedPreferences prefs) {
        try {
            return new JSONArray(prefs.getString(KEY_RULES, "[]"));
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    public static int nowMinutes() {
        Calendar c = Calendar.getInstance();
        return c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE);
    }
}
