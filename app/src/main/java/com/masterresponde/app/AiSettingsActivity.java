package com.masterresponde.app;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public class AiSettingsActivity extends Activity {
    private SharedPreferences prefs;
    private CheckBox enabled;
    private EditText apiKey;
    private EditText model;
    private EditText instructions;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("master_responde", MODE_PRIVATE);
        build();
    }

    private void build() {
        int white = Color.WHITE;
        int muted = Color.rgb(155, 168, 185);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(18), dp(18), dp(28));
        root.setBackgroundColor(Color.rgb(3, 10, 24));

        TextView title = new TextView(this);
        title.setText("INTELIGÊNCIA ARTIFICIAL");
        title.setTextColor(white);
        title.setTextSize(20);
        title.setTypeface(null, 1);
        root.addView(title);

        TextView desc = new TextView(this);
        desc.setText("A IA só será consultada quando nenhuma regra ou automação do MASTER RESPONDE tratar a mensagem. Não responde em grupos.");
        desc.setTextColor(muted);
        desc.setTextSize(13);
        desc.setPadding(0, dp(8), 0, dp(14));
        root.addView(desc);

        ScrollView scroll = new ScrollView(this);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(content);

        enabled = new CheckBox(this);
        enabled.setText("Ativar respostas inteligentes");
        enabled.setTextColor(white);
        enabled.setChecked(prefs.getBoolean("ai_enabled", false));
        content.addView(enabled);

        apiKey = field("Chave da API OpenAI", true);
        apiKey.setHint("Cole sua chave sk-...");
        apiKey.setText(new SecureStore(this).get("openai_api_key"));
        content.addView(apiKey);

        model = field("Modelo", false);
        model.setText(prefs.getString("ai_model", "gpt-6.3-astra"));
        content.addView(model);

        instructions = field("Instruções da IA", false);
        instructions.setMinLines(5);
        instructions.setGravity(Gravity.TOP);
        instructions.setText(prefs.getString("ai_instructions",
                "Você é o assistente virtual da empresa. Responda em português brasileiro, com educação, clareza e objetividade. Não invente preços, prazos ou informações. Quando não souber, diga que vai encaminhar para um atendente. Responda somente com a mensagem que será enviada ao cliente."));
        content.addView(instructions);

        TextView warning = new TextView(this);
        warning.setText("A chave será criptografada com Android Keystore neste aparelho. Como o aplicativo faz a chamada diretamente, uma pessoa com acesso avançado ao aparelho ainda pode tentar extraí-la. A API pode gerar cobranças conforme o uso.");
        warning.setTextColor(muted);
        warning.setTextSize(12);
        warning.setPadding(0, dp(12), 0, dp(14));
        content.addView(warning);

        Button save = button("SALVAR CONFIGURAÇÕES");
        save.setOnClickListener(v -> save());
        content.addView(save);

        Button test = button("TESTAR CONEXÃO");
        test.setOnClickListener(v -> testConnection());
        content.addView(test);

        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));
        setContentView(root);
    }

    private EditText field(String label, boolean secret) {
        LinearLayout wrapper = new LinearLayout(this);
        wrapper.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(this);
        title.setText(label);
        title.setTextColor(Color.WHITE);
        title.setTextSize(14);
        title.setPadding(0, dp(12), 0, dp(4));
        wrapper.addView(title);
        EditText input = new EditText(this);
        input.setTextColor(Color.WHITE);
        input.setHintTextColor(Color.GRAY);
        input.setTextSize(14);
        input.setSingleLine(!label.equals("Instruções da IA"));
        if (secret) input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        wrapper.addView(input);
        // The wrapper is returned through the input's parent when added below.
        return input;
    }

    private Button button(String label) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextColor(Color.WHITE);
        b.setAllCaps(false);
        return b;
    }

    private void save() {
        String key = apiKey.getText().toString().trim();
        if (!key.isEmpty()) {
            try {
                new SecureStore(this).put("openai_api_key", key);
            } catch (Exception e) {
                Toast.makeText(this, "Não foi possível proteger a chave neste aparelho.", Toast.LENGTH_LONG).show();
                return;
            }
        } else {
            new SecureStore(this).remove("openai_api_key");
        }
        prefs.edit()
                .putBoolean("ai_enabled", enabled.isChecked())
                .putString("ai_model", model.getText().toString().trim().isEmpty() ? "gpt-6.3-astra" : model.getText().toString().trim())
                .putString("ai_instructions", instructions.getText().toString().trim())
                .apply();
        Toast.makeText(this, "Configurações da IA salvas.", Toast.LENGTH_SHORT).show();
    }

    private void testConnection() {
        String key = apiKey.getText().toString().trim();
        if (key.isEmpty()) {
            apiKey.setError("Informe sua chave da OpenAI.");
            return;
        }
        Toast.makeText(this, "Testando conexão...", Toast.LENGTH_SHORT).show();
        ChatGptClient.generate(key,
                model.getText().toString().trim().isEmpty() ? "gpt-6.3-astra" : model.getText().toString().trim(),
                instructions.getText().toString().trim(),
                "Responda apenas: conexão funcionando.",
                new ChatGptClient.Callback() {
                    @Override public void onSuccess(String text) {
                        runOnUiThread(() -> Toast.makeText(AiSettingsActivity.this, "Conexão funcionando: " + text, Toast.LENGTH_LONG).show());
                    }
                    @Override public void onError(String message) {
                        runOnUiThread(() -> Toast.makeText(AiSettingsActivity.this, "Erro: " + message, Toast.LENGTH_LONG).show());
                    }
                });
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
