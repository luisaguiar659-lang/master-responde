package com.masterresponde.app;

import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.Normalizer;
import java.util.Locale;

/**
 * Assistente local e gratuito. Não usa rede, chave ou serviço externo.
 * Respostas personalizadas são configuradas em SharedPreferences:
 * offline_assistant_rules = [{"keywords":"preço;valor;quanto custa","reply":"..."}]
 */
public final class OfflineAssistantEngine {
    private OfflineAssistantEngine() {}

    public static String findReply(SharedPreferences prefs, String message) {
        if (prefs == null || message == null || message.trim().isEmpty()) return null;
        if (!prefs.getBoolean("offline_assistant_enabled", false)) return null;

        String input = normalize(message);
        if (input.isEmpty()) return null;

        String configured = prefs.getString("offline_assistant_rules", "[]");
        try {
            JSONArray rules = new JSONArray(configured == null ? "[]" : configured);
            int bestScore = 0;
            String bestReply = null;
            for (int i = 0; i < rules.length(); i++) {
                JSONObject rule = rules.optJSONObject(i);
                if (rule == null || !rule.optBoolean("enabled", true)) continue;
                String reply = rule.optString("reply", "").trim();
                String keywords = rule.optString("keywords", "");
                if (reply.isEmpty() || keywords.trim().isEmpty()) continue;

                int score = 0;
                String[] terms = keywords.split("[;,\\n]");
                for (String term : terms) {
                    String keyword = normalize(term);
                    if (keyword.length() < 2) continue;
                    if (input.equals(keyword)) score += 4;
                    else if (input.contains(keyword)) score += 2;
                }
                if (score > bestScore) {
                    bestScore = score;
                    bestReply = reply;
                }
            }
            if (bestScore > 0) return applyBusinessInfo(prefs, bestReply);
        } catch (Exception ignored) {
            // Configuração inválida não interrompe o atendimento principal.
        }

        return builtInReply(input);
    }

    private static String applyBusinessInfo(SharedPreferences prefs, String reply) {
        if (reply == null) return null;
        return reply
                .replace("{EMPRESA}", prefs.getString("offline_business_name", ""))
                .replace("{ENDERECO}", prefs.getString("offline_business_address", ""))
                .replace("{HORARIO}", prefs.getString("offline_business_hours", ""))
                .replace("{PAGAMENTO}", prefs.getString("offline_business_payments", ""))
                .replace("{ENTREGA}", prefs.getString("offline_business_delivery", ""));
    }

    private static String builtInReply(String input) {
        if (containsAny(input, "bom dia", "boa tarde", "boa noite", "ola", "oi", "e ai")) {
            return "Olá! 😊 Como podemos ajudar? Pode nos dizer o que você precisa.";
        }
        if (containsAny(input, "obrigado", "obrigada", "valeu", "agradeco")) {
            return "Nós que agradecemos pelo contato! 😊 Se precisar, estamos à disposição.";
        }
        if (containsAny(input, "atendente", "humano", "pessoa", "falar com alguem")) {
            return "Claro! 😊 Vamos encaminhar seu atendimento para nossa equipe. Assim que possível, retornaremos.";
        }
        if (containsAny(input, "endereco", "localizacao", "onde fica", "como chegar")) {
            return "Para informar nossa localização corretamente, consulte nosso endereço no perfil ou aguarde um atendente.";
        }
        if (containsAny(input, "horario", "abre", "fecha", "funciona")) {
            return "Obrigado pelo contato! Nosso horário de atendimento pode variar. Um atendente poderá confirmar para você.";
        }
        if (containsAny(input, "pix", "pagamento", "pagar", "cartao", "boleto")) {
            return "Aceitamos sua solicitação! Para confirmar formas de pagamento e dados atualizados, aguarde nossa equipe.";
        }
        if (containsAny(input, "preco", "valor", "quanto custa", "orcamento")) {
            return "Será um prazer informar os valores! 😊 Qual produto ou serviço você deseja consultar?";
        }
        if (containsAny(input, "entrega", "frete", "envio")) {
            return "Podemos verificar a entrega para você. Informe seu bairro ou cidade, por favor.";
        }
        return null;
    }

    private static boolean containsAny(String text, String... terms) {
        for (String term : terms) if (text.contains(normalize(term))) return true;
        return false;
    }

    private static String normalize(String value) {
        return Normalizer.normalize(value == null ? "" : value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9 ]", " ")
                .replaceAll("\\s+", " ").trim();
    }
}
