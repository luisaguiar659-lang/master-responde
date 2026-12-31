package com.masterresponde.app;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.content.SharedPreferences;
import android.widget.Toast;

public class StvTriggerSettingsActivity extends Activity {
    public static final String KEY_TRIGGERS = "cfg_stv_test_triggers";
    public static final String KEY_MATCH_EXACT = "cfg_stv_test_match_exact";
    public static final String DEFAULT_TRIGGERS =
            "teste stv\\n" +
            "teste stv+\\n" +
            "teste stv plus\\n" +
            "quero teste stv\\n" +
            "quero teste stv+\\n" +
            "quero um teste stv\\n" +
            "quero um teste stv+\\n" +
            "gerar teste stv\\n" +
            "gerar teste stv+\\n" +
            "gerar um teste stv\\n" +
            "gerar um teste stv+";

    private EditText triggers;
    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("master_responde_stv", MODE_PRIVATE);

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(16), dp(16), dp(16), dp(24));
        body.setBackgroundResource(R.drawable.app_background);

        LinearLayout root = NeonUi.card(this);
        body.addView(root);

        TextView hint = new TextView(this);
        hint.setText("Um gatilho por linha. O STV+ começa com frases equivalentes às do MasterFlix, mas identificadas com STV+ para não haver conflito entre os módulos.");
        hint.setTextColor(NeonUi.TEXT_DIM);
        hint.setTextSize(14);
        hint.setPadding(0, 12, 0, 16);
        root.addView(hint);

        triggers = new EditText(this);
        triggers.setTextColor(Color.WHITE);
        triggers.setHintTextColor(Color.GRAY);
        triggers.setHint("Digite um gatilho por linha");
        triggers.setGravity(Gravity.TOP | Gravity.START);
        triggers.setMinLines(7);
        triggers.setPadding(16, 16, 16, 16);
        
        triggers.setText(prefs.getString(KEY_TRIGGERS, DEFAULT_TRIGGERS));
        root.addView(triggers, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(220)));

        Button save = new Button(this);
        save.setText("SALVAR GATILHOS");
        save.setOnClickListener(v -> {
            String value = triggers.getText().toString().trim();
            if (value.isEmpty()) {
                Toast.makeText(this, "Cadastre pelo menos um gatilho.", Toast.LENGTH_SHORT).show();
                return;
            }
            prefs.edit().putString(KEY_TRIGGERS, value).apply();
            Toast.makeText(this, "Gatilhos do STV+ salvos.", Toast.LENGTH_SHORT).show();
            finish();
        });
        root.addView(save);

        Button restore = new Button(this);
        restore.setText("RESTAURAR PADRÃO");
        restore.setOnClickListener(v -> triggers.setText(DEFAULT_TRIGGERS));
        root.addView(restore);

        setContentView(NeonUi.wrap(this, "GATILHOS STV+",
                "Frases que disparam o teste STV+", body));
    }
    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
