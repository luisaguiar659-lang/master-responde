package com.masterresponde.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class OfflineAssistantActivity extends Activity {
    private static final int BG = Color.rgb(3, 10, 24);
    private static final int ORANGE = Color.rgb(255, 145, 20);
    private static final int CYAN = Color.rgb(0, 220, 255);
    private SharedPreferences prefs;
    private CheckBox enabled;
    private EditText businessName;
    private EditText businessAddress;
    private EditText businessHours;
    private EditText businessPayments;
    private EditText businessDelivery;
    private LinearLayout rulesContainer;
    private final List<JSONObject> rules = new ArrayList<>();

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("master_responde", MODE_PRIVATE);
        loadRules();
        buildScreen();
    }

    private void loadRules() {
        try {
            JSONArray array = new JSONArray(prefs.getString("offline_assistant_rules", "[]"));
            for (int i = 0; i < array.length(); i++) {
                JSONObject item = array.optJSONObject(i);
                if (item != null) rules.add(item);
            }
        } catch (Exception ignored) { }
    }

    private void buildScreen() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(12), dp(8), dp(12), dp(8));
        Button back = button("← VOLTAR", false);
        back.setOnClickListener(v -> finish());
        header.addView(back, new LinearLayout.LayoutParams(dp(105), dp(48)));
        TextView title = text("ASSISTENTE OFFLINE", 18, Color.WHITE, true);
        title.setPadding(dp(12), 0, 0, 0);
        header.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));
        root.addView(header);

        ScrollView scroll = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(16), dp(12), dp(16), dp(24));

        LinearLayout intro = card();
        intro.addView(text("RESPOSTAS AUTOMÁTICAS SEM API", 14, ORANGE, true));
        intro.addView(text("Funciona no próprio celular, sem chave, mensalidade ou internet para gerar as respostas. Cadastre palavras-chave e a resposta que o cliente deverá receber.", 13, Color.LTGRAY, false));
        body.addView(intro);
        gap(body, 10);

        LinearLayout toggleCard = card();
        enabled = new CheckBox(this);
        enabled.setText("Ativar assistente offline");
        enabled.setTextColor(Color.WHITE);
        enabled.setTextSize(16);
        enabled.setChecked(prefs.getBoolean("offline_assistant_enabled", false));
        toggleCard.addView(enabled);
        toggleCard.addView(text("Quando desativado, as regras deste módulo não respondem mensagens. Os outros módulos continuam funcionando normalmente.", 11, Color.LTGRAY, false));
        body.addView(toggleCard);
        gap(body, 14);

        LinearLayout businessCard = card();
        businessCard.addView(text("INFORMAÇÕES DA EMPRESA", 14, ORANGE, true));
        businessCard.addView(text("Preencha os dados verdadeiros do negócio. Eles podem ser usados nas respostas personalizadas com os campos indicados abaixo.", 11, Color.LTGRAY, false));
        businessName = businessField("Nome da empresa", "offline_business_name");
        businessAddress = businessField("Endereço", "offline_business_address");
        businessHours = businessField("Horário de atendimento", "offline_business_hours");
        businessPayments = businessField("Formas de pagamento", "offline_business_payments");
        businessDelivery = businessField("Entrega e frete", "offline_business_delivery");
        businessCard.addView(businessName);
        businessCard.addView(businessAddress);
        businessCard.addView(businessHours);
        businessCard.addView(businessPayments);
        businessCard.addView(businessDelivery);
        body.addView(businessCard);
        gap(body, 14);

        TextView section = text("MINHAS RESPOSTAS", 14, CYAN, true);
        body.addView(section);
        rulesContainer = new LinearLayout(this);
        rulesContainer.setOrientation(LinearLayout.VERTICAL);
        body.addView(rulesContainer);
        renderRules();

        Button add = button("+ ADICIONAR RESPOSTA", false);
        add.setOnClickListener(v -> showRuleDialog(-1));
        body.addView(add, matchHeight(dp(54)));
        gap(body, 10);

        Button save = button("SALVAR CONFIGURAÇÕES", true);
        save.setOnClickListener(v -> save());
        body.addView(save, matchHeight(dp(56)));

        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));
        setContentView(root);
    }

    private void renderRules() {
        rulesContainer.removeAllViews();
        if (rules.isEmpty()) {
            TextView empty = text("Nenhuma resposta personalizada cadastrada. Adicione uma para começar.", 12, Color.LTGRAY, false);
            empty.setPadding(0, dp(10), 0, dp(12));
            rulesContainer.addView(empty);
            return;
        }
        for (int i = 0; i < rules.size(); i++) {
            final int index = i;
            JSONObject rule = rules.get(i);
            LinearLayout item = card();
            String keywords = rule.optString("keywords", "");
            String reply = rule.optString("reply", "");
            item.addView(text("PALAVRAS-CHAVE: " + keywords, 13, Color.WHITE, true));
            TextView answer = text("RESPOSTA: " + reply, 12, Color.LTGRAY, false);
            answer.setMaxLines(4);
            item.addView(answer);
            TextView state = text(rule.optBoolean("enabled", true) ? "Ativa" : "Pausada", 11,
                    rule.optBoolean("enabled", true) ? Color.GREEN : ORANGE, true);
            item.addView(state);
            LinearLayout actions = new LinearLayout(this);
            actions.setOrientation(LinearLayout.HORIZONTAL);
            Button edit = button("EDITAR", false);
            edit.setOnClickListener(v -> showRuleDialog(index));
            actions.addView(edit, new LinearLayout.LayoutParams(0, dp(44), 1f));
            Button remove = button("EXCLUIR", false);
            remove.setOnClickListener(v -> new AlertDialog.Builder(this)
                    .setMessage("Excluir esta resposta?")
                    .setNegativeButton("Cancelar", null)
                    .setPositiveButton("Excluir", (d, w) -> { rules.remove(index); renderRules(); })
                    .show());
            LinearLayout.LayoutParams removeLp = new LinearLayout.LayoutParams(0, dp(44), 1f);
            removeLp.leftMargin = dp(8);
            actions.addView(remove, removeLp);
            item.addView(actions);
            rulesContainer.addView(item);
            gap(rulesContainer, 8);
        }
    }

    private void showRuleDialog(int editIndex) {
        JSONObject old = editIndex >= 0 ? rules.get(editIndex) : new JSONObject();
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(18), dp(8), dp(18), dp(4));
        EditText keywords = field("Ex.: preço; valor; quanto custa", old.optString("keywords", ""), false);
        EditText reply = field("Digite a resposta automática", old.optString("reply", ""), true);
        CheckBox active = new CheckBox(this);
        active.setText("Regra ativa");
        active.setTextColor(Color.WHITE);
        active.setChecked(old.optBoolean("enabled", true));
        form.addView(text("Palavras ou frases que ativam a resposta (separe por ponto e vírgula):", 12, Color.LTGRAY, false));
        form.addView(keywords);
        gap(form, 8);
        form.addView(text("Resposta enviada ao cliente:", 12, Color.LTGRAY, false));
        form.addView(reply);
        form.addView(active);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(editIndex >= 0 ? "Editar resposta" : "Nova resposta")
                .setView(form)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Adicionar", null)
                .create();
        dialog.setOnShowListener(v -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            String k = keywords.getText().toString().trim();
            String r = reply.getText().toString().trim();
            if (k.isEmpty() || r.isEmpty()) {
                Toast.makeText(this, "Preencha as palavras-chave e a resposta.", Toast.LENGTH_SHORT).show();
                return;
            }
            try {
                JSONObject item = new JSONObject();
                item.put("keywords", k);
                item.put("reply", r);
                item.put("enabled", active.isChecked());
                if (editIndex >= 0) rules.set(editIndex, item); else rules.add(item);
                renderRules();
                dialog.dismiss();
            } catch (Exception ignored) { }
        }));
        dialog.show();
    }

    private void save() {
        JSONArray array = new JSONArray();
        for (JSONObject rule : rules) array.put(rule);
        prefs.edit()
                .putBoolean("offline_assistant_enabled", enabled.isChecked())
                .putString("offline_assistant_rules", array.toString())
                .putString("offline_business_name", businessName.getText().toString().trim())
                .putString("offline_business_address", businessAddress.getText().toString().trim())
                .putString("offline_business_hours", businessHours.getText().toString().trim())
                .putString("offline_business_payments", businessPayments.getText().toString().trim())
                .putString("offline_business_delivery", businessDelivery.getText().toString().trim())
                .apply();
        Toast.makeText(this, "Assistente offline salvo.", Toast.LENGTH_SHORT).show();
    }

    private EditText businessField(String hint, String key) {
        EditText e = field(hint, prefs.getString(key, ""), false);
        e.setHint(hint);
        e.setSingleLine(true);
        e.setPadding(dp(10), dp(4), dp(10), dp(4));
        return e;
    }

    private EditText field(String hint, String value, boolean multiline) {
        EditText e = new EditText(this);
        e.setTextColor(Color.WHITE);
        e.setHintTextColor(Color.GRAY);
        e.setHint(hint);
        e.setText(value);
        e.setTextSize(14);
        e.setPadding(dp(10), dp(8), dp(10), dp(8));
        e.setBackgroundColor(Color.rgb(12, 29, 48));
        if (multiline) {
            e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
            e.setMinLines(3);
            e.setGravity(Gravity.TOP);
        } else {
            e.setSingleLine(true);
        }
        return e;
    }

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(14), dp(12), dp(14), dp(12));
        c.setBackgroundColor(Color.rgb(8, 25, 44));
        return c;
    }

    private Button button(String label, boolean primary) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextColor(Color.WHITE);
        b.setTextSize(12);
        b.setAllCaps(false);
        b.setBackgroundColor(primary ? Color.rgb(185, 92, 8) : Color.rgb(15, 65, 92));
        return b;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(null, android.graphics.Typeface.BOLD);
        return t;
    }

    private LinearLayout.LayoutParams matchHeight(int height) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, height);
        p.topMargin = dp(6);
        return p;
    }
    private void gap(LinearLayout parent, int height) {
        parent.addView(new View(this), new LinearLayout.LayoutParams(1, dp(height)));
    }
    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
