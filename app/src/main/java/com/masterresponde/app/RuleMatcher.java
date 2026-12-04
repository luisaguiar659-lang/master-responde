package com.masterresponde.app;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Motor de correspondência das regras de resposta automática.
 *
 * Sem dependências do Android para poder ser testado no computador.
 *
 * Sintaxe do campo "gatilho":
 *   preço, valor, quanto custa     -> qualquer uma das alternativas (separadas por vírgula, ; , | ou linha)
 *   plano + mensal                 -> todas as partes precisam aparecer (em qualquer ordem)
 *   *                              -> qualquer mensagem (resposta padrão; deixe por último)
 *
 * Modos:
 *   smart    (padrão)  palavras inteiras, plural/derivações, erros de digitação, "oiii", "bomdia"
 *   exact              mensagem inteira igual ao gatilho (ignora acento, caixa e pontuação)
 *   starts             mensagem começa com o gatilho
 *   contains           texto literal contido na mensagem (comportamento antigo)
 */
final class RuleMatcher {

    static final String MODE_SMART = "smart";
    static final String MODE_EXACT = "exact";
    static final String MODE_STARTS = "starts";
    static final String MODE_CONTAINS = "contains";

    private RuleMatcher() {
    }

    // ------------------------------------------------------------------
    // Normalização
    // ------------------------------------------------------------------

    /** minúsculas, sem acento, sem pontuação, espaços simples. */
    static String clean(String value) {
        if (value == null) return "";
        String s = Normalizer.normalize(value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT);
        StringBuilder out = new StringBuilder(s.length());
        boolean lastSpace = true;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (Character.isLetterOrDigit(c)) {
                out.append(c);
                lastSpace = false;
            } else if (!lastSpace) {
                out.append(' ');
                lastSpace = true;
            }
        }
        return out.toString().trim();
    }

    /** "oiii" -> "oi", "boaaa" -> "boa", "passo" -> "paso" (aplicado dos dois lados). */
    static String squash(String token) {
        if (token.length() < 2) return token;
        StringBuilder out = new StringBuilder(token.length());
        char prev = 0;
        for (int i = 0; i < token.length(); i++) {
            char c = token.charAt(i);
            if (c != prev) out.append(c);
            prev = c;
        }
        return out.toString();
    }

    private static String[] tokens(String cleaned) {
        return cleaned.isEmpty() ? new String[0] : cleaned.split(" ");
    }

    /** Divide "a, b; c | d" em alternativas. */
    static List<String> splitList(String raw) {
        List<String> result = new ArrayList<>();
        if (raw == null) return result;
        for (String part : raw.split("[,;|\\n]")) {
            if (part.trim().equals("*") || !clean(part).isEmpty()) result.add(part.trim());
        }
        return result;
    }

    // ------------------------------------------------------------------
    // Correspondência
    // ------------------------------------------------------------------

    /** true se a mensagem casa com alguma alternativa do gatilho. */
    static boolean matches(String triggerRaw, String messageRaw, String mode) {
        String msg = clean(messageRaw);
        if (msg.isEmpty()) return false;
        String[] toks = tokens(msg);
        String m = mode == null || mode.isEmpty() ? MODE_SMART : mode;

        for (String alt : splitList(triggerRaw)) {
            // "*" = qualquer mensagem (resposta padrão; coloque por último na lista).
            if (alt.equals("*")) return true;
            boolean all = true;
            boolean any = false;
            for (String part : alt.split("\\+")) {
                if (clean(part).isEmpty()) continue;
                any = true;
                if (!matchPart(part, msg, toks, m)) {
                    all = false;
                    break;
                }
            }
            if (any && all) return true;
        }
        return false;
    }

    /** true se a mensagem contém alguma palavra/frase da lista de exclusão. */
    static boolean hitsExclusion(String excludeRaw, String messageRaw) {
        String msg = clean(messageRaw);
        if (msg.isEmpty()) return false;
        String[] toks = tokens(msg);
        for (String alt : splitList(excludeRaw)) {
            if (matchPart(alt, msg, toks, MODE_SMART)) return true;
        }
        return false;
    }

    private static boolean matchPart(String partRaw, String msg, String[] toks, String mode) {
        String p = clean(partRaw);
        if (p.isEmpty()) return false;

        switch (mode) {
            case MODE_EXACT:
                return msg.equals(p) || squashAll(msg).equals(squashAll(p));
            case MODE_STARTS:
                return msg.equals(p) || msg.startsWith(p + " ") || msg.startsWith(p);
            case MODE_CONTAINS:
                return msg.contains(p);
            default:
                return smartPhrase(p, msg, toks);
        }
    }

    private static String squashAll(String cleaned) {
        String[] t = tokens(cleaned);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < t.length; i++) {
            if (i > 0) sb.append(' ');
            sb.append(squash(t[i]));
        }
        return sb.toString();
    }

    private static boolean smartPhrase(String p, String msg, String[] toks) {
        String[] pt = tokens(p);
        if (pt.length == 0) return false;

        for (int i = 0; i + pt.length <= toks.length; i++) {
            boolean ok = true;
            for (int j = 0; j < pt.length; j++) {
                if (!tokenMatch(pt[j], toks[i + j])) {
                    ok = false;
                    break;
                }
            }
            if (ok) return true;
        }

        // "bomdia" / "boa tarde" digitado junto: só para frases com 6+ letras.
        if (pt.length > 1) {
            String joinedP = p.replace(" ", "");
            if (joinedP.length() >= 6 && msg.replace(" ", "").contains(joinedP)) return true;
        }
        return false;
    }

    /** t = palavra do gatilho, w = palavra da mensagem. */
    static boolean tokenMatch(String t, String w) {
        if (t.equals(w)) return true;

        String a = squash(t);
        String b = squash(w);
        if (a.equals(b)) return true;

        // plural / derivação: "plano" -> "planos", "pagar" -> "pagamento"? (até 3 letras a mais)
        if (a.length() >= 4 && b.startsWith(a) && b.length() - a.length() <= 3) return true;
        if (b.length() >= 4 && a.startsWith(b) && a.length() - b.length() <= 1) return true;

        // erro de digitação (letra trocada, faltando ou sobrando), só em palavras maiores.
        int len = Math.min(a.length(), b.length());
        if (len >= 5 && a.charAt(0) == b.charAt(0)) {
            int max = len >= 9 ? 2 : 1;
            if (Math.abs(a.length() - b.length()) <= max && distance(a, b) <= max) return true;
        }
        return false;
    }

    /** Distância de Damerau-Levenshtein (com troca de letras vizinhas). */
    static int distance(String s, String t) {
        int n = s.length(), m = t.length();
        int[][] d = new int[n + 1][m + 1];
        for (int i = 0; i <= n; i++) d[i][0] = i;
        for (int j = 0; j <= m; j++) d[0][j] = j;
        for (int i = 1; i <= n; i++) {
            for (int j = 1; j <= m; j++) {
                int cost = s.charAt(i - 1) == t.charAt(j - 1) ? 0 : 1;
                int v = Math.min(Math.min(d[i - 1][j] + 1, d[i][j - 1] + 1), d[i - 1][j - 1] + cost);
                if (i > 1 && j > 1
                        && s.charAt(i - 1) == t.charAt(j - 2)
                        && s.charAt(i - 2) == t.charAt(j - 1)) {
                    v = Math.min(v, d[i - 2][j - 2] + 1);
                }
                d[i][j] = v;
            }
        }
        return d[n][m];
    }

    // ------------------------------------------------------------------
    // Horário
    // ------------------------------------------------------------------

    /** "08:00" -> 480; -1 se vazio/inválido. */
    static int parseMinutes(String hhmm) {
        if (hhmm == null) return -1;
        String s = hhmm.trim();
        if (s.isEmpty()) return -1;
        try {
            String[] p = s.split(":");
            int h = Integer.parseInt(p[0].trim());
            int m = p.length > 1 ? Integer.parseInt(p[1].trim()) : 0;
            if (h < 0 || h > 23 || m < 0 || m > 59) return -1;
            return h * 60 + m;
        } catch (Exception e) {
            return -1;
        }
    }

    /** Janela vazia = sempre ativa. Aceita virada de dia (18:00 -> 08:00). */
    static boolean inWindow(String from, String to, int nowMinutes) {
        int a = parseMinutes(from);
        int b = parseMinutes(to);
        if (a < 0 || b < 0 || a == b) return true;
        return a < b
                ? nowMinutes >= a && nowMinutes < b
                : nowMinutes >= a || nowMinutes < b;
    }

    // ------------------------------------------------------------------
    // Respostas com variações
    // ------------------------------------------------------------------

    /** Variações separadas por uma linha contendo apenas "---". */
    static List<String> variants(String reply) {
        List<String> out = new ArrayList<>();
        if (reply == null) return out;
        StringBuilder cur = new StringBuilder();
        for (String line : reply.split("\\r?\\n", -1)) {
            if (line.trim().equals("---")) {
                if (cur.toString().trim().length() > 0) out.add(cur.toString().trim());
                cur.setLength(0);
            } else {
                if (cur.length() > 0) cur.append('\n');
                cur.append(line);
            }
        }
        if (cur.toString().trim().length() > 0) out.add(cur.toString().trim());
        return out;
    }

    static String pickVariant(String reply, Random random) {
        List<String> v = variants(reply);
        if (v.isEmpty()) return "";
        if (v.size() == 1) return v.get(0);
        return v.get(random.nextInt(v.size()));
    }

    // ------------------------------------------------------------------
    // Variáveis
    // ------------------------------------------------------------------

    static String greeting(int hour) {
        if (hour >= 5 && hour < 12) return "Bom dia";
        if (hour >= 12 && hour < 18) return "Boa tarde";
        return "Boa noite";
    }

    static String firstName(String contactTitle) {
        if (contactTitle == null) return "";
        String t = contactTitle.trim();
        if (t.isEmpty() || t.equalsIgnoreCase("contato")) return "";
        // Se o contato está salvo como número de telefone, não use como nome.
        if (t.matches("^[+\\d\\s().-]{6,}$")) return "";
        String[] parts = t.split("\\s+");
        String first = parts[0];
        if (first.length() > 1) {
            first = first.substring(0, 1).toUpperCase(Locale.ROOT)
                    + first.substring(1).toLowerCase(Locale.ROOT);
        }
        return first;
    }
}
