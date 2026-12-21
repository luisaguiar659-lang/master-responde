package com.masterresponde.app;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Utilitários de correspondência e variações das regras automáticas. */
public final class RuleMatcher {
    public static final String MODE_SMART = "smart";
    public static final String MODE_EXACT = "exact";
    public static final String MODE_STARTS = "starts";
    public static final String MODE_CONTAINS = "contains";

    private RuleMatcher() {}

    public static List<String> splitList(String value) {
        List<String> out = new ArrayList<>();
        if (value == null) return out;
        for (String part : value.split("[,;\\n]")) {
            String item = part.trim();
            if (!item.isEmpty()) out.add(item);
        }
        return out;
    }

    public static int parseMinutes(String value) {
        if (value == null) return -1;
        String s = value.trim();
        if (!s.matches("(?:[01]\\d|2[0-3]):[0-5]\\d")) return -1;
        try {
            String[] p = s.split(":");
            return Integer.parseInt(p[0]) * 60 + Integer.parseInt(p[1]);
        } catch (Exception e) {
            return -1;
        }
    }

    public static List<String> variants(String reply) {
        List<String> out = new ArrayList<>();
        if (reply == null) return out;
        for (String part : reply.split("(?m)^\\s*---\\s*$")) {
            String s = part.trim();
            if (!s.isEmpty()) out.add(s);
        }
        return out;
    }

    public static boolean matches(String trigger, String message, String mode) {
        if (trigger == null || message == null) return false;
        String msg = normalize(message);
        if (msg.isEmpty()) return false;
        for (String alternative : splitList(trigger)) {
            if ("*".equals(alternative.trim())) return true;
            String candidate = normalize(alternative);
            if (candidate.isEmpty()) continue;
            boolean matched;
            if (MODE_EXACT.equals(mode)) {
                matched = msg.equals(candidate);
            } else if (MODE_STARTS.equals(mode)) {
                matched = msg.startsWith(candidate);
            } else if (MODE_CONTAINS.equals(mode)) {
                matched = msg.contains(candidate);
            } else {
                // Modo inteligente: '+' exige todos os termos; caso contrário,
                // procura a expressão como frase ou conjunto de palavras inteiras.
                if (alternative.contains("+")) {
                    matched = true;
                    for (String term : alternative.split("\\+")) {
                        String n = normalize(term);
                        if (!n.isEmpty() && !containsWord(msg, n)) matched = false;
                    }
                } else {
                    matched = containsWord(msg, candidate);
                }
            }
            if (matched) return true;
        }
        return false;
    }

    private static boolean containsWord(String text, String phrase) {
        if (text.equals(phrase) || text.contains(" " + phrase + " ")) return true;
        return (" " + text + " ").contains(" " + phrase + " ");
    }

    public static String normalize(String value) {
        String s = Normalizer.normalize(value == null ? "" : value.toLowerCase(Locale.ROOT),
                Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
        s = s.replaceAll("[^\\p{L}\\p{N}+* ]", " ").replaceAll("\\s+", " ").trim();
        return s;
    }
}
