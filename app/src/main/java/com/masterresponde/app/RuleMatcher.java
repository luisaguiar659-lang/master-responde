package com.masterresponde.app;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** Comparação de texto das regras, sem dependências do Android. */
final class RuleMatcher {

    static final String MODE_SMART = "smart";
    static final String MODE_EXACT = "exact";
    static final String MODE_STARTS = "starts";
    static final String MODE_CONTAINS = "contains";

    private RuleMatcher() {}

    static String normalize(String value) {
        if (value == null) return "";
        return Normalizer.normalize(value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .trim();
    }

    /** Itens separados por vírgula, ponto e vírgula ou linha. */
    static List<String> splitList(String value) {
        List<String> out = new ArrayList<>();
        if (value == null) return out;
        for (String item : value.split("[,;\\n]")) {
            if (!item.trim().isEmpty()) out.add(item.trim());
        }
        return out;
    }

    /** Respostas alternativas, separadas por uma linha com --- */
    static List<String> variants(String reply) {
        List<String> out = new ArrayList<>();
        if (reply == null) return out;
        for (String item : reply.split("(?m)^\\s*---\\s*$")) {
            if (!item.trim().isEmpty()) out.add(item.trim());
        }
        return out;
    }

    static boolean matches(String trigger, String mode, String message) {
        String text = normalize(message);
        String whole = normalize(trigger);
        if (whole.isEmpty() || text.isEmpty()) return false;
        if (whole.equals("*")) return true;
        if (MODE_CONTAINS.equals(mode)) return text.contains(whole);
        if (MODE_EXACT.equals(mode) && text.equals(whole)) return true;
        for (String item : splitList(trigger)) {
            String term = normalize(item);
            if (MODE_EXACT.equals(mode)) {
                if (text.equals(term)) return true;
            } else if (MODE_STARTS.equals(mode)) {
                if (text.startsWith(term)) return true;
            } else if (hasWords(text, term)) {
                return true;
            }
        }
        return false;
    }

    /** O termo precisa aparecer como palavra inteira ("oi" não casa com "noite"). */
    static boolean hasWords(String normalizedText, String normalizedTerm) {
        if (normalizedTerm.isEmpty()) return false;
        return Pattern.compile("(?<![\\p{L}\\p{N}])" + Pattern.quote(normalizedTerm)
                + "(?![\\p{L}\\p{N}])").matcher(normalizedText).find();
    }

    /** "HH:mm" em minutos; -1 se inválido. */
    static int parseMinutes(String value) {
        if (value == null || !value.trim().matches("\\d{1,2}:\\d{2}")) return -1;
        String[] p = value.trim().split(":");
        int h = Integer.parseInt(p[0]);
        int m = Integer.parseInt(p[1]);
        return h > 23 || m > 59 ? -1 : h * 60 + m;
    }

    /** Aceita intervalos que atravessam a meia-noite (18:00 até 08:00). */
    static boolean inWindow(int now, int from, int to) {
        if (from < 0 || to < 0 || from == to) return true;
        return from < to ? now >= from && now < to : now >= from || now < to;
    }
}
