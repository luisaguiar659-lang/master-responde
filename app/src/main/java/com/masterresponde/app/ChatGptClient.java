package com.masterresponde.app;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class ChatGptClient {
    private static final String ENDPOINT = "https://api.openai.com/v1/responses";
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();

    public interface Callback {
        void onSuccess(String text);
        void onError(String message);
    }

    private ChatGptClient() { }

    public static void generate(Context context, String message, Callback callback) {
        SecureStore store = new SecureStore(context.getApplicationContext());
        String apiKey = store.get("openai_api_key");
        String model = context.getSharedPreferences("master_responde", Context.MODE_PRIVATE)
                .getString("ai_model", "gpt-6.3-astra");
        String instructions = context.getSharedPreferences("master_responde", Context.MODE_PRIVATE)
                .getString("ai_instructions",
                        "Você é o assistente virtual da empresa. Responda em português brasileiro, com educação, clareza e objetividade. Não invente preços, prazos, dados de clientes ou informações que não foram fornecidas. Quando não souber, diga que vai encaminhar para um atendente. Responda somente com a mensagem que será enviada ao cliente.");

        generate(apiKey, model, instructions, message, callback);
    }

    public static void generate(String apiKey, String model, String instructions,
                                String message, Callback callback) {
        EXECUTOR.execute(() -> {
            HttpURLConnection connection = null;
            try {
                if (apiKey == null || apiKey.trim().isEmpty()) {
                    throw new IllegalStateException("Configure sua chave da OpenAI nas configurações da IA.");
                }
                if (message == null || message.trim().isEmpty()) {
                    throw new IllegalArgumentException("Mensagem recebida vazia.");
                }

                JSONObject body = new JSONObject();
                body.put("model", model == null || model.trim().isEmpty() ? "gpt-6.3-astra" : model.trim());
                body.put("instructions", instructions == null ? "" : instructions.trim());
                body.put("input", message.trim());
                body.put("max_output_tokens", 220);

                connection = (HttpURLConnection) new URL(ENDPOINT).openConnection();
                connection.setRequestMethod("POST");
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(30000);
                connection.setDoOutput(true);
                connection.setRequestProperty("Authorization", "Bearer " + apiKey.trim());
                connection.setRequestProperty("Content-Type", "application/json");
                connection.setRequestProperty("Accept", "application/json");

                byte[] payload = body.toString().getBytes(StandardCharsets.UTF_8);
                connection.setFixedLengthStreamingMode(payload.length);
                try (OutputStream out = connection.getOutputStream()) {
                    out.write(payload);
                }

                int status = connection.getResponseCode();
                InputStream stream = status >= 200 && status < 300
                        ? connection.getInputStream() : connection.getErrorStream();
                String raw = readFully(stream);
                if (status < 200 || status >= 300) {
                    String detail = "A OpenAI retornou HTTP " + status + ".";
                    try {
                        JSONObject error = new JSONObject(raw).optJSONObject("error");
                        if (error != null) detail = error.optString("message", detail);
                    } catch (Exception ignored) { }
                    throw new IllegalStateException(detail);
                }

                String answer = extractOutputText(new JSONObject(raw));
                if (answer.trim().isEmpty()) {
                    throw new IllegalStateException("A IA não retornou uma resposta de texto.");
                }
                callback.onSuccess(answer.trim());
            } catch (Exception e) {
                callback.onError(e.getMessage() == null ? "Não foi possível consultar a IA." : e.getMessage());
            } finally {
                if (connection != null) connection.disconnect();
            }
        });
    }

    private static String extractOutputText(JSONObject response) {
        StringBuilder result = new StringBuilder();
        JSONArray output = response.optJSONArray("output");
        if (output == null) return "";
        for (int i = 0; i < output.length(); i++) {
            JSONObject item = output.optJSONObject(i);
            if (item == null || !"message".equals(item.optString("type"))) continue;
            JSONArray content = item.optJSONArray("content");
            if (content == null) continue;
            for (int j = 0; j < content.length(); j++) {
                JSONObject part = content.optJSONObject(j);
                if (part != null && "output_text".equals(part.optString("type"))) {
                    String text = part.optString("text", "").trim();
                    if (!text.isEmpty()) {
                        if (result.length() > 0) result.append("\n");
                        result.append(text);
                    }
                }
            }
        }
        return result.toString();
    }

    private static String readFully(InputStream stream) throws Exception {
        if (stream == null) return "";
        try (InputStream in = stream; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int count;
            while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }
}
