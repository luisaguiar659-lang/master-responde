package com.masterresponde.app;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.json.JSONArray;

public final class RuleMatcher {
    public static final String MODE_SMART = "smart";
    public static final String MODE_EXACT = "exact";
    public static final String MODE_STARTS = "starts";
    public static final String MODE_CONTAINS = "contains";

    private RuleMatcher() {}

    public static List<String> splitList(String value) {
        List<String> out = new ArrayList<>();
        if (value == null) return out;
        for (String item : value.split("[,;\\n]+")) {
            String s = item.trim();
            if (!s.isEmpty()) out.add(s);
        }
        return out;
    }

    public static List<String> variants(String reply) {
        List<String> out = new ArrayList<>();
        if (reply == null || reply.trim().isEmpty()) return out;
        for (String item : reply.split("(?m)^\\s*---\\s*$")) {
            String s = item.trim();
            if (!s.isEmpty()) out.add(s);
        }
        return out;
    }

    public static int parseMinutes(String value) {
        if (value == null || !value.matches("\\d{1,2}:\\d{2}")) return -1;
        try {
            String[] p = value.split(":");
            int h = Integer.parseInt(p[0]), m = Integer.parseInt(p[1]);
            return h <= 23 && m <= 59 ? h * 60 + m : -1;
        } catch (Exception e) { return -1; }
    }

    public static boolean matches(String trigger, String message, String mode) {
        String msg = normalize(message);
        if (msg.isEmpty()) return false;
        if ("*".equals(trigger.trim())) return true;
        for (String term : splitList(trigger)) {
            if (term.contains("+")) {
                boolean all = true;
                for (String part : term.split("\\+")) {
                    String p = normalize(part);
                    if (p.isEmpty() || !containsWordOrPhrase(msg, p)) { all = false; break; }
                }
                if (all) return true;
                continue;
            }
            String t = normalize(term);
            if (t.isEmpty()) continue;
            if (MODE_EXACT.equals(mode) && msg.equals(t)) return true;
            if (MODE_STARTS.equals(mode) && msg.startsWith(t)) return true;
            if (MODE_CONTAINS.equals(mode) && msg.contains(t)) return true;
            if (MODE_SMART.equals(mode)) {
                if (containsWordOrPhrase(msg, t) || typoMatch(msg, t)) return true;
            }
        }
        return false;
    }

    private static boolean containsWordOrPhrase(String message, String term) {
        return (" " + message + " ").contains(" " + term + " ");
    }

    private static boolean typoMatch(String message, String term) {
        if (term.length() < 4 || term.contains(" ")) return false;
        for (String word : message.split(" ")) {
            if (word.length() >= 4 && Math.abs(word.length() - term.length()) <= 1
                    && editDistanceAtMostOne(word, term)) return true;
        }
        return false;
    }

    private static boolean editDistanceAtMostOne(String a, String b) {
        if (Math.abs(a.length() - b.length()) > 1) return false;
        int i=0, j=0, edits=0;
        while (i<a.length() && j<b.length()) {
            if (a.charAt(i)==b.charAt(j)) { i++; j++; }
            else {
                if (++edits>1) return false;
                if (a.length()>b.length()) i++;
                else if (b.length()>a.length()) j++;
                else { i++; j++; }
            }
        }
        if (i<a.length() || j<b.length()) edits++;
        return edits<=1;
    }

    private static String normalize(String value) {
        if (value == null) return "";
        String s = Normalizer.normalize(value.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "");
        s = s.replaceAll("[^\\p{L}\\p{N}]+", " ").trim();
        return s.replaceAll("\\s+", " ");
    }
}
