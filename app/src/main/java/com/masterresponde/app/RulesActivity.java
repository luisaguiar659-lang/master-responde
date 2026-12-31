package com.masterresponde.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.graphics.Color;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class RulesActivity extends Activity {

    private static final String[] MODE_IDS = {
            RuleMatcher.MODE_SMART,
            RuleMatcher.MODE_EXACT,
            RuleMatcher.MODE_STARTS,
            RuleMatcher.MODE_CONTAINS
    };

    private static final String[] MODE_LABELS = {
            "Inteligente (recomendado)",
            "Mensagem exatamente igual",
            "Começa com o gatilho",
            "Contém o texto (literal)"
    };

    /** Modelos prontos: nome, gatilho, resposta, cooldown(min), de, até. */
    private static final String[][] TEMPLATES = {
            {
                    "Saudação",
                    "oi, olá, bom dia, boa tarde, boa noite, opa, e aí",
                    "{saudacao}, {nome}! 👋 Seja bem-vindo(a)! Como posso ajudar você hoje?\n---\n{saudacao}! 😊 Em que posso ajudar?",
                    "120", "", ""
            },
            {
                    "Valores e planos",
                    "preço, valor, quanto custa, planos, mensalidade, quanto é",
                    "Nossos planos:\n\n• Mensal: R$ XX,XX\n• Trimestral: R$ XX,XX\n• Anual: R$ XX,XX\n\nQuer que eu gere um teste para você conhecer? 😉",
                    "30", "", ""
            },
            {
                    "Formas de pagamento",
                    "pix, pagamento, pagar, como pago, boleto, cartão, chave",
                    "Aceitamos PIX e cartão.\n\nChave PIX: SUA-CHAVE-AQUI\nNome: SEU NOME\n\nApós pagar, envie o comprovante por aqui. ✅",
                    "30", "", ""
            },
            {
                    "Horário de atendimento",
                    "horário, que horas, funciona, está aberto, atendem",
                    "Nosso atendimento funciona de segunda a sábado, das 08:00 às 18:00. ⏰",
                    "60", "", ""
            },
            {
                    "Suporte / problema técnico",
                    "não funciona, travando, travou, sem sinal, erro, problema, suporte, ajuda",
                    "Sinto muito pelo transtorno! 😕\nPara agilizar, me diga:\n1) Qual aparelho você usa (TV, celular, box)?\n2) Qual mensagem aparece na tela?\n\nJá vamos te ajudar.",
                    "15", "", ""
            },
            {
                    "Fora do expediente (qualquer mensagem)",
                    "*",
                    "{saudacao}! Recebemos sua mensagem, mas estamos fora do horário de atendimento. Responderemos assim que possível. 🙏",
                    "180", "18:00", "08:00"
            }
            ,
            {
                    "Kit de apps (revendedor)",
                    "kit de apps, apps, aplicativo, aplicativos, código do app, codigo do app, downloader, ntdown, baixar app, lojinha",
                    "{saudacao}, {nome}! 📲 Kit de apps oficiais:\n\n"
                            + "• MasterFlix IBO PRO\n  Downloader: 4604769\n  NTDown: 17876\n"
                            + "• MasterFlix Ultimate\n  Downloader: 1506819\n  NTDown: 14533\n"
                            + "• S.A Player\n  Downloader: 8083076\n  NTDown: 71895\n\n"
                            + "Todos os apps e códigos atualizados na lojinha oficial:\n"
                            + "https://lojinhamasterflix.lovable.app/\n\n"
                            + "Quer o código de algum aplicativo específico? É só pedir pelo nome. 😉",
                    "10", "", ""
            },
            {
                    "App MasterFlix IBO PRO",
                    "ibo pro, masterflix ibo, ibo",
                    "📲 MasterFlix IBO PRO\n\n"
                            + "Downloader: 4604769\n"
                            + "NTDown: 17876\n"
                            + "Baixar direto: https://fui.ai/masteribo\n\n"
                            + "Lojinha oficial com todos os apps:\n"
                            + "https://lojinhamasterflix.lovable.app/",
                    "10", "", ""
            },
            {
                    "App MasterFlix Ultimate",
                    "ultimate, masterflix ultimate",
                    "📲 MasterFlix Ultimate\n\n"
                            + "Downloader: 1506819\n"
                            + "NTDown: 14533\n"
                            + "Baixar direto: http://aftv.news/1506819\n\n"
                            + "Lojinha oficial com todos os apps:\n"
                            + "https://lojinhamasterflix.lovable.app/",
                    "10", "", ""
            },
            {
                    "App S.A Player",
                    "s.a player, sa player, s a player",
                    "📲 S.A Player\n\n"
                            + "Downloader: 8083076\n"
                            + "NTDown: 71895\n"
                            + "Baixar direto: http://aftv.news/8083076\n\n"
                            + "Lojinha oficial com todos os apps:\n"
                            + "https://lojinhamasterflix.lovable.app/",
                    "10", "", ""
            },
            {
                    "Apps para Smart TV",
                    "smart tv, tv lg, lg, samsung, roku, vidaa, fire tv, android tv",
                    "📺 Aplicativos parceiros para Smart TV:\n\n"
                            + "• Lótus\n• Zuxo\n• Foco X Play\n• Lazer Play\n• Fun Play\n• NOMA APP\n\n"
                            + "Instale pelo site oficial de cada app, a partir da lojinha:\n"
                            + "https://lojinhamasterflix.lovable.app/\n\n"
                            + "Me diga a marca da TV que eu te passo o caminho certo. 😉",
                    "10", "", ""
            },
            {
                    "Material do revendedor",
                    "material, material de divulgação, divulgação, banner, texto de venda, kit do revendedor, kit revendedor",
                    "{saudacao}, {nome}! 🎨 Material do revendedor:\n\n"
                            + "• Apps e códigos oficiais:\n  https://lojinhamasterflix.lovable.app/\n"
                            + "• Material de divulgação:\n  COLE-AQUI-O-LINK-DO-MATERIAL\n\n"
                            + "Se precisar de algum material específico, me chama por aqui. 🚀",
                    "30", "", ""
            }

    };

    private static final int REQUEST_EXPORT_RULES = 7201;
    private static final int REQUEST_IMPORT_RULES = 7202;
    private static final int FILTER_ALL = 0;
    private static final int FILTER_ACTIVE = 1;
    private static final int FILTER_PAUSED = 2;

    private SharedPreferences prefs;
    private LinearLayout content;
    private String searchQuery = "";
    private int filterMode = FILTER_ALL;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences("master_responde", MODE_PRIVATE);
        buildScreen();
        renderRules();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (content != null) renderRules();
    }

    private void buildScreen() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundResource(R.drawable.app_background);

        root.addView(NeonUi.heroHeader(this, "REGRAS", "Respostas automáticas inteligentes"),

                new LinearLayout.LayoutParams(-1, dp(104)));
ScrollView scroll = new ScrollView(this);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), dp(16), dp(16), dp(40));
        scroll.addView(content);

        root.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);
        NeonUi.watch(root);
    }

    // ------------------------------------------------------------------
    // Lista
    // ------------------------------------------------------------------

    private void renderRules() {
        content.removeAllViews();

        Button create = actionButton("+ NOVA REGRA", true);
        create.setOnClickListener(v -> showRuleDialog(null));
        content.addView(create);

        LinearLayout toolsRow = new LinearLayout(this);
        toolsRow.setOrientation(LinearLayout.HORIZONTAL);
        Button test = actionButton("TESTAR", false);
        test.setOnClickListener(v -> showSimulator());
        toolsRow.addView(test, new LinearLayout.LayoutParams(0, dp(54), 1f));
        Button templates = actionButton("MODELOS", false);
        templates.setOnClickListener(v -> showTemplates());
        LinearLayout.LayoutParams templatesLp = new LinearLayout.LayoutParams(0, dp(54), 1f);
        templatesLp.leftMargin = dp(8);
        toolsRow.addView(templates, templatesLp);
        Button tools = actionButton("FERRAMENTAS", true);
        tools.setOnClickListener(v -> showTools());
        LinearLayout.LayoutParams toolsLp = new LinearLayout.LayoutParams(0, dp(54), 1.2f);
        toolsLp.leftMargin = dp(8);
        toolsRow.addView(tools, toolsLp);
        content.addView(toolsRow);

        gap(10);
        content.addView(filterChips());
        if (!searchQuery.isEmpty()) {
            Button clearSearch = actionButton("BUSCA: \"" + searchQuery + "\"  ✕ LIMPAR", false);
            clearSearch.setOnClickListener(v -> {
                searchQuery = "";
                renderRules();
            });
            content.addView(clearSearch);
        }

        gap(12);

        content.addView(text(
                "O bot entende palavras inteiras, plural, erros de digitação (\"preco\", \"vlaor\") e "
                        + "alongamentos (\"oiii\"). Use vírgula para sinônimos e + para exigir várias palavras. "
                        + "A primeira regra da lista que corresponder responde; use as setas para ajustar a prioridade.",
                12,
                Color.rgb(145, 165, 153),
                false
        ));

        gap(16);

        JSONArray rules = loadRules();

        if (rules.length() == 0) {
            LinearLayout empty = card();
            empty.addView(text(
                    "Nenhuma regra cadastrada. Toque em \"MODELOS\" para começar rápido.",
                    15,
                    Color.rgb(170, 190, 178),
                    false
            ));
            content.addView(empty);
            return;
        }

        int shown = 0;
        for (int i = 0; i < rules.length(); i++) {
            JSONObject rule = rules.optJSONObject(i);
            if (rule == null) continue;
            if (!matchesFilter(rule)) continue;
            shown++;

            final String id = rule.optString("id");
            String trigger = rule.optString("trigger");
            String reply = rule.optString("reply");
            String categoryId = rule.optString("category_id");
            String categoryName = rule.optString("category_name");

            LinearLayout c = card();

            c.addView(text((i + 1) + ". " + trigger, 17, Color.WHITE, true));

            c.addView(text(
                    "Correspondência: " + modeLabelShort(RuleEngine.modeOf(rule)),
                    11,
                    Color.rgb(255, 196, 64),
                    true
            ));

            String details = detailsLine(rule);
            if (!details.isEmpty()) {
                c.addView(text(details, 11, Color.rgb(0, 242, 95), false));
            }

            String destination;
            if (!categoryId.isEmpty()) {
                destination = "DESATIVADA — regra antiga vinculada à categoria de mídia: " + categoryName;
            } else {
                int variants = RuleMatcher.variants(reply).size();
                destination = "Resposta"
                        + (variants > 1 ? " (" + variants + " variações)" : "")
                        + ": " + reply;
            }

            TextView response = text(
                    destination,
                    13,
                    Color.rgb(205, 215, 220),
                    false
            );
            response.setPadding(0, dp(10), 0, dp(8));
            c.addView(response);

            boolean enabled = rule.optBoolean("enabled", true);
            c.addView(text(
                    enabled ? "STATUS: ATIVA" : "STATUS: PAUSADA",
                    11,
                    enabled ? Color.rgb(0, 214, 143) : Color.rgb(255, 196, 64),
                    true
            ));

            int hits = RuleEngine.hits(prefs, id);
            long last = RuleEngine.lastHit(prefs, id);
            c.addView(text(
                    hits == 0
                            ? "Ainda não respondeu nenhuma mensagem"
                            : "Respondeu " + hits + (hits == 1 ? " vez" : " vezes")
                            + " • última: " + new SimpleDateFormat("dd/MM HH:mm", Locale.getDefault())
                            .format(new Date(last)),
                    11,
                    Color.rgb(150, 170, 158),
                    false
            ));

            if (categoryId.isEmpty()) {
                Button toggle = actionButton(enabled ? "DESATIVAR REGRA" : "ATIVAR REGRA", false);
                toggle.setOnClickListener(v -> toggleRule(id));
                c.addView(toggle);

                Button duplicate = actionButton("DUPLICAR REGRA", false);
                duplicate.setOnClickListener(v -> duplicateRule(id));
                c.addView(duplicate);

                Button up = actionButton("MOVER PARA CIMA (MAIOR PRIORIDADE)", false);
                up.setOnClickListener(v -> moveRule(id, -1));
                c.addView(up);

                Button down = actionButton("MOVER PARA BAIXO", false);
                down.setOnClickListener(v -> moveRule(id, 1));
                c.addView(down);

                Button edit = actionButton("EDITAR REGRA", true);
                edit.setOnClickListener(v -> showRuleDialog(id));
                c.addView(edit);
            }

            Button delete = actionButton("EXCLUIR", false);
            delete.setOnClickListener(v -> confirmDelete(id));
            c.addView(delete);

            content.addView(c);
            gap(10);
        }

        if (shown == 0) {
            LinearLayout empty = card();
            empty.addView(text(
                    "Nenhuma regra encontrada com esse filtro/busca.",
                    15,
                    Color.rgb(170, 190, 178),
                    false
            ));
            content.addView(empty);
        }
    }

    private String modeLabelShort(String mode) {
        for (int i = 0; i < MODE_IDS.length; i++) {
            if (MODE_IDS[i].equals(mode)) {
                return MODE_LABELS[i].replace(" (recomendado)", "").toUpperCase(Locale.ROOT);
            }
        }
        return "INTELIGENTE";
    }

    private String detailsLine(JSONObject rule) {
        StringBuilder sb = new StringBuilder();

        String exclude = rule.optString("exclude", "").trim();
        if (!exclude.isEmpty()) sb.append("Não responde se tiver: ").append(exclude).append("\n");

        String from = rule.optString("active_from", "").trim();
        String to = rule.optString("active_to", "").trim();
        if (!from.isEmpty() && !to.isEmpty()) {
            sb.append("Horário: ").append(from).append(" às ").append(to).append("\n");
        }

        int cd = rule.optInt("cooldown_min", 0);
        if (cd > 0) sb.append("Não repete para o mesmo contato por ").append(cd).append(" min\n");

        return sb.toString().trim();
    }

    // ------------------------------------------------------------------
    // Formulário (criar / editar)
    // ------------------------------------------------------------------

    private final class RuleForm {
        final LinearLayout box = dialogBox();
        final EditText trigger = field("Gatilhos (ex.: preço, valor, quanto custa)");
        final EditText reply = field("Resposta automática");
        final Spinner mode = new Spinner(RulesActivity.this);
        final EditText exclude = field("Não responder se tiver (opcional, ex.: cancelar, reclamação)");
        final EditText from = field("Ativa a partir de (opcional, ex.: 18:00)");
        final EditText to = field("Ativa até (opcional, ex.: 08:00)");
        final EditText cooldown = field("Não repetir para o mesmo contato por (minutos, 0 = sempre)");
        final EditText testMsg = field("Mensagem para testar esta regra");
        final TextView testResult = text("", 12, NeonUi.TEXT_SOFT, false);

        RuleForm(JSONObject r) {
            reply.setMinLines(3);
            reply.setGravity(Gravity.TOP);
            cooldown.setInputType(InputType.TYPE_CLASS_NUMBER);

            ArrayAdapter<String> adapter = new ArrayAdapter<>(
                    RulesActivity.this,
                    android.R.layout.simple_spinner_dropdown_item,
                    MODE_LABELS
            );
            mode.setAdapter(adapter);

            box.addView(label("Quando a mensagem tiver…"));
            box.addView(trigger);
            box.addView(hint("Vírgula separa sinônimos. Use + para exigir várias palavras "
                    + "(ex.: plano + mensal). Use * para responder qualquer mensagem "
                    + "(deixe essa regra por último)."));

            box.addView(label("Responder"));
            box.addView(reply);
            box.addView(hint("Para variar o texto, separe as versões com uma linha contendo só ---. "
                    + "Variáveis: {nome} {saudacao} {hora} {data}"));

            box.addView(label("Tipo de correspondência"));
            box.addView(mode);

            box.addView(label("Exceções (opcional)"));
            box.addView(exclude);

            box.addView(label("Horário (opcional)"));
            box.addView(from);
            box.addView(to);

            box.addView(label("Anti-repetição (opcional)"));
            box.addView(cooldown);

            box.addView(label("Testar"));
            box.addView(testMsg);

            Button testBtn = actionButton("TESTAR ESTA REGRA", false);
            testBtn.setOnClickListener(v -> runTest());
            box.addView(testBtn);
            box.addView(testResult);

            if (r != null) {
                trigger.setText(r.optString("trigger", ""));
                reply.setText(r.optString("reply", ""));
                exclude.setText(r.optString("exclude", ""));
                from.setText(r.optString("active_from", ""));
                to.setText(r.optString("active_to", ""));
                int cd = r.optInt("cooldown_min", 0);
                cooldown.setText(cd > 0 ? String.valueOf(cd) : "");
                String m = RuleEngine.modeOf(r);
                for (int i = 0; i < MODE_IDS.length; i++) {
                    if (MODE_IDS[i].equals(m)) mode.setSelection(i);
                }
            }
        }

        void runTest() {
            JSONObject tmp = collect(null, false);
            if (tmp == null) {
                testResult.setText("Preencha o gatilho e corrija os campos marcados antes de testar.");
                return;
            }
            String msg = testMsg.getText().toString().trim();
            if (msg.isEmpty()) {
                testResult.setText("Digite uma mensagem de cliente para testar.");
                return;
            }
            try {
                tmp.put("enabled", true);
            } catch (Exception ignored) {
            }
            String why = RuleEngine.blockReason(tmp, msg, RuleEngine.nowMinutes());
            if (why == null) {
                String preview = RuleEngine.render(tmp.optString("reply", ""), "Maria Silva");
                testResult.setText("✅ Esta regra responderia"
                        + (preview.isEmpty() ? "." : ":\n\n" + preview));
            } else {
                testResult.setText("❌ Não responderia: " + why + ".");
            }
        }

        /** Monta a regra a partir dos campos. null = inválida. */
        JSONObject collect(JSONObject base, boolean strict) {
            String t = trigger.getText().toString().trim();
            String rp = reply.getText().toString().trim();

            if (RuleMatcher.splitList(t).isEmpty()) {
                if (strict) trigger.setError("Informe a palavra ou frase.");
                return null;
            }
            if (strict && rp.isEmpty()) {
                reply.setError("Informe a resposta.");
                return null;
            }

            String f = from.getText().toString().trim();
            String tt = to.getText().toString().trim();
            if (!f.isEmpty() || !tt.isEmpty()) {
                if (RuleMatcher.parseMinutes(f) < 0 || RuleMatcher.parseMinutes(tt) < 0) {
                    if (strict) from.setError("Preencha os dois horários no formato HH:mm (ex.: 08:00).");
                    return null;
                }
            }

            int cd = 0;
            String cdText = cooldown.getText().toString().trim();
            if (!cdText.isEmpty()) {
                try {
                    cd = Math.max(0, Integer.parseInt(cdText));
                } catch (Exception e) {
                    if (strict) cooldown.setError("Use apenas números.");
                    return null;
                }
            }

            try {
                JSONObject o = base == null ? new JSONObject() : new JSONObject(base.toString());
                if (!o.has("id")) o.put("id", UUID.randomUUID().toString());
                String modeId = MODE_IDS[Math.max(0, mode.getSelectedItemPosition())];

                o.put("trigger", t);
                o.put("reply", rp);
                o.put("mode", modeId);
                o.put("exact", RuleMatcher.MODE_EXACT.equals(modeId));
                putOrRemove(o, "exclude", exclude.getText().toString().trim());
                putOrRemove(o, "active_from", f.isEmpty() || tt.isEmpty() ? "" : f);
                putOrRemove(o, "active_to", f.isEmpty() || tt.isEmpty() ? "" : tt);
                if (cd > 0) o.put("cooldown_min", cd);
                else o.remove("cooldown_min");
                return o;
            } catch (Exception e) {
                return null;
            }
        }
    }

    private void putOrRemove(JSONObject o, String key, String value) throws Exception {
        if (value == null || value.isEmpty()) o.remove(key);
        else o.put(key, value);
    }

    /** id == null cria uma regra nova. */
    private void showRuleDialog(String id) {
        JSONObject existing = id == null ? null : findRule(id);
        if (id != null && existing == null) {
            Toast.makeText(this, "Regra não encontrada.", Toast.LENGTH_SHORT).show();
            return;
        }

        RuleForm form = new RuleForm(existing);

        ScrollView sv = new ScrollView(this);
        sv.addView(form.box);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(existing == null ? "Nova regra" : "Editar regra")
                .setView(sv)
                .setNegativeButton("CANCELAR", null)
                .setPositiveButton(existing == null ? "SALVAR" : "SALVAR ALTERAÇÕES", null)
                .create();

        dialog.setOnShowListener(d -> {
            Button save = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            save.setOnClickListener(v -> {
                JSONObject rule = form.collect(existing, true);
                if (rule == null) return;

                JSONArray rules = loadRules();
                if (existing == null) {
                    rules.put(rule);
                } else {
                    for (int i = 0; i < rules.length(); i++) {
                        JSONObject r = rules.optJSONObject(i);
                        if (r != null && id.equals(r.optString("id"))) {
                            try {
                                rules.put(i, rule);
                            } catch (Exception ignored) {
                            }
                            break;
                        }
                    }
                }
                saveRules(rules);
                dialog.dismiss();
                Toast.makeText(this,
                        existing == null ? "Regra salva." : "Regra atualizada.",
                        Toast.LENGTH_SHORT).show();
                renderRules();
            });
        });

        dialog.show();
    }

    // ------------------------------------------------------------------
    // Simulador
    // ------------------------------------------------------------------

    private void showSimulator() {
        LinearLayout box = dialogBox();
        EditText msg = field("Digite o que o cliente enviaria");
        TextView result = text("", 13, NeonUi.TEXT_SOFT, false);
        result.setPadding(0, dp(8), 0, dp(8));
        box.addView(msg);
        box.addView(result);
        box.addView(hint("Comandos fixos (teste, revenda, menu) têm prioridade sobre as regras. "
                + "O anti-repetição por contato não é simulado."));

        ScrollView sv = new ScrollView(this);
        sv.addView(box);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Testar mensagem")
                .setView(sv)
                .setNegativeButton("FECHAR", null)
                .setPositiveButton("TESTAR", null)
                .create();

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    String m = msg.getText().toString().trim();
                    if (m.isEmpty()) {
                        msg.setError("Digite uma mensagem.");
                        return;
                    }
                    result.setText(simulate(m));
                }));

        dialog.show();
    }

    private String simulate(String message) {
        JSONArray rules = loadRules();
        int now = RuleEngine.nowMinutes();
        StringBuilder out = new StringBuilder();
        StringBuilder notes = new StringBuilder();
        boolean found = false;

        for (int i = 0; i < rules.length(); i++) {
            JSONObject rule = rules.optJSONObject(i);
            if (rule == null) continue;

            String why = RuleEngine.blockReason(rule, message, now);
            String trig = rule.optString("trigger", "");

            if (why == null) {
                if (rule.optString("reply", "").trim().isEmpty()) continue;
                if (!found) {
                    found = true;
                    out.append("✅ Responde a regra ").append(i + 1)
                            .append(" (").append(trig).append("):\n\n")
                            .append(RuleEngine.render(rule.optString("reply", ""), "Maria Silva"));
                } else {
                    notes.append("• Regra ").append(i + 1).append(" (").append(trig)
                            .append(") também casa, mas fica atrás por prioridade.\n");
                }
            } else if (why.startsWith("bloqueada") || why.startsWith("fora do horário")) {
                notes.append("• Regra ").append(i + 1).append(" (").append(trig)
                        .append(") casou, mas está ").append(why).append(".\n");
            }
        }

        if (!found) {
            out.append("❌ Nenhuma regra responderia a essa mensagem.");
        }
        if (notes.length() > 0) {
            out.append("\n\n").append(notes.toString().trim());
        }
        return out.toString();
    }

    // ------------------------------------------------------------------
    // Modelos prontos
    // ------------------------------------------------------------------

    private void showTemplates() {
        final String[] names = new String[TEMPLATES.length];
        final boolean[] checked = new boolean[TEMPLATES.length];
        for (int i = 0; i < TEMPLATES.length; i++) names[i] = TEMPLATES[i][0];

        new AlertDialog.Builder(this)
                .setTitle("Modelos prontos")
                .setMultiChoiceItems(names, checked, (d, which, isChecked) -> checked[which] = isChecked)
                .setNegativeButton("CANCELAR", null)
                .setPositiveButton("ADICIONAR", (d, w) -> {
                    int added = 0;
                    JSONArray rules = loadRules();
                    for (int i = 0; i < TEMPLATES.length; i++) {
                        if (!checked[i]) continue;
                        try {
                            String[] t = TEMPLATES[i];
                            JSONObject rule = new JSONObject();
                            rule.put("id", UUID.randomUUID().toString());
                            rule.put("trigger", t[1]);
                            rule.put("reply", t[2]);
                            rule.put("mode", RuleMatcher.MODE_SMART);
                            rule.put("exact", false);
                            if (!t[3].isEmpty()) rule.put("cooldown_min", Integer.parseInt(t[3]));
                            if (!t[4].isEmpty() && !t[5].isEmpty()) {
                                rule.put("active_from", t[4]);
                                rule.put("active_to", t[5]);
                            }
                            rules.put(rule);
                            added++;
                        } catch (Exception ignored) {
                        }
                    }
                    if (added > 0) {
                        saveRules(rules);
                        Toast.makeText(this,
                                added + " regra(s) adicionada(s). Edite os textos com seus dados (valores, PIX…).",
                                Toast.LENGTH_LONG).show();
                        renderRules();
                    }
                })
                .show();
    }

    // ------------------------------------------------------------------
    // Ferramentas de regras
    // ------------------------------------------------------------------

    private LinearLayout filterChips() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        String[] labels = {"TODAS", "ATIVAS", "PAUSADAS"};
        for (int i = 0; i < labels.length; i++) {
            final int mode = i;
            Button chip = new Button(this);
            chip.setText(labels[i]);
            chip.setTextSize(12);
            boolean selected = filterMode == mode;
            chip.setBackground(selected ? NeonUi.pillPrimary(this)
                    : NeonUi.pillSecondary(this));
            chip.setTextColor(selected ? Color.rgb(2, 26, 12) : Color.WHITE);
            chip.setTag("neon_keep");
            chip.setOnClickListener(v -> {
                filterMode = mode;
                renderRules();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(46), 1f);
            if (i > 0) lp.leftMargin = dp(8);
            row.addView(chip, lp);
        }
        return row;
    }

    private boolean matchesFilter(JSONObject rule) {
        boolean enabled = rule.optBoolean("enabled", true);
        if (filterMode == FILTER_ACTIVE && !enabled) return false;
        if (filterMode == FILTER_PAUSED && enabled) return false;
        if (searchQuery.isEmpty()) return true;
        String haystack = normalize(rule.optString("trigger") + " "
                + rule.optString("reply"));
        return haystack.contains(normalize(searchQuery));
    }

    private String normalize(String value) {
        if (value == null) return "";
        String n = Normalizer.normalize(value.toLowerCase(Locale.ROOT),
                Normalizer.Form.NFD);
        return n.replaceAll("\\p{M}", "").trim();
    }

    private void showTools() {
        JSONArray rules = loadRules();
        int active = 0;
        for (int i = 0; i < rules.length(); i++) {
            JSONObject r = rules.optJSONObject(i);
            if (r != null && r.optBoolean("enabled", true)) active++;
        }
        String[] options = {
                "🔎 Buscar regra",
                "✅ Ativar todas (" + rules.length() + ")",
                "⏸ Desativar todas",
                "⬆ Exportar regras (backup)",
                "⬇ Importar regras",
                "⚠ Detectar duplicadas e conflitos"
        };
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Ferramentas de regras")
                .setMessage(rules.length() + " regra(s) • " + active + " ativa(s) • "
                        + (rules.length() - active) + " pausada(s)")
                .setItems(options, (d, which) -> {
                    if (which == 0) showSearchDialog();
                    else if (which == 1) confirmSetAllEnabled(true);
                    else if (which == 2) confirmSetAllEnabled(false);
                    else if (which == 3) showExportOptions();
                    else if (which == 4) startImport();
                    else showConflicts();
                })
                .setNegativeButton("FECHAR", null)
                .create();
        dialog.show();
        NeonUi.styleDialog(dialog);
    }

    private void showSearchDialog() {
        EditText input = field("Buscar pelo gatilho ou pela resposta");
        input.setText(searchQuery);
        input.setSelection(input.getText().length());
        LinearLayout box = dialogBox();
        box.addView(input);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Buscar regra")
                .setView(box)
                .setNegativeButton("CANCELAR", null)
                .setNeutralButton("LIMPAR", (d, w) -> {
                    searchQuery = "";
                    renderRules();
                })
                .setPositiveButton("BUSCAR", (d, w) -> {
                    searchQuery = input.getText().toString().trim();
                    renderRules();
                })
                .create();
        dialog.show();
        NeonUi.styleDialog(dialog);
    }

    private void confirmSetAllEnabled(boolean enabled) {
        JSONArray rules = loadRules();
        if (rules.length() == 0) {
            Toast.makeText(this, "Nenhuma regra cadastrada.", Toast.LENGTH_SHORT).show();
            return;
        }
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(enabled ? "Ativar todas as regras?" : "Desativar todas as regras?")
                .setMessage(enabled
                        ? "Todas as " + rules.length() + " regra(s) voltarão a responder."
                        : "Nenhuma regra responderá até você ativar de novo. "
                        + "Nada é apagado.")
                .setNegativeButton("CANCELAR", null)
                .setPositiveButton(enabled ? "ATIVAR TODAS" : "DESATIVAR TODAS", (d, w) -> {
                    for (int i = 0; i < rules.length(); i++) {
                        JSONObject r = rules.optJSONObject(i);
                        if (r == null) continue;
                        try {
                            r.put("enabled", enabled);
                        } catch (Exception ignored) {
                        }
                    }
                    saveRules(rules);
                    renderRules();
                    Toast.makeText(this,
                            enabled ? "Todas as regras ativadas." : "Todas as regras pausadas.",
                            Toast.LENGTH_SHORT).show();
                })
                .create();
        dialog.show();
        NeonUi.styleDialog(dialog);
    }

    private String exportJson() {
        try {
            JSONObject root = new JSONObject();
            root.put("app", "MASTER RESPONDE");
            root.put("tipo", "regras");
            root.put("versao", 1);
            root.put("exportado_em", new SimpleDateFormat("yyyy-MM-dd HH:mm",
                    Locale.getDefault()).format(new Date()));
            root.put("rules", loadRules());
            return root.toString(2);
        } catch (Exception e) {
            return loadRules().toString();
        }
    }

    private void showExportOptions() {
        if (loadRules().length() == 0) {
            Toast.makeText(this, "Nenhuma regra para exportar.", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] options = {"Salvar arquivo de backup", "Compartilhar (WhatsApp, e-mail…)"};
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Exportar regras")
                .setItems(options, (d, which) -> {
                    if (which == 0) {
                        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                        intent.addCategory(Intent.CATEGORY_OPENABLE);
                        intent.setType("application/json");
                        intent.putExtra(Intent.EXTRA_TITLE, "master-responde-regras.json");
                        startActivityForResult(intent, REQUEST_EXPORT_RULES);
                    } else {
                        Intent send = new Intent(Intent.ACTION_SEND);
                        send.setType("text/plain");
                        send.putExtra(Intent.EXTRA_SUBJECT, "Regras do MASTER RESPONDE");
                        send.putExtra(Intent.EXTRA_TEXT, exportJson());
                        startActivity(Intent.createChooser(send, "Compartilhar regras"));
                    }
                })
                .setNegativeButton("CANCELAR", null)
                .create();
        dialog.show();
        NeonUi.styleDialog(dialog);
    }

    private void startImport() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        startActivityForResult(intent, REQUEST_IMPORT_RULES);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        if (requestCode == REQUEST_EXPORT_RULES) {
            try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                if (out == null) throw new IllegalStateException("sem saída");
                out.write(exportJson().getBytes(StandardCharsets.UTF_8));
                Toast.makeText(this, "Backup das regras salvo.", Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                Toast.makeText(this, "Não consegui salvar o backup.",
                        Toast.LENGTH_LONG).show();
            }
        } else if (requestCode == REQUEST_IMPORT_RULES) {
            importFromUri(uri);
        }
    }

    private void importFromUri(Uri uri) {
        StringBuilder sb = new StringBuilder();
        try (InputStream in = getContentResolver().openInputStream(uri);
             BufferedReader reader = new BufferedReader(
                     new InputStreamReader(in, StandardCharsets.UTF_8))) {
            char[] buffer = new char[4096];
            int read;
            while ((read = reader.read(buffer)) > 0) {
                sb.append(buffer, 0, read);
                if (sb.length() > 2_000_000) break;
            }
        } catch (Exception e) {
            Toast.makeText(this, "Não consegui ler o arquivo.", Toast.LENGTH_LONG).show();
            return;
        }

        JSONArray imported = parseImportedRules(sb.toString());
        if (imported == null || imported.length() == 0) {
            Toast.makeText(this,
                    "Arquivo inválido: nenhuma regra válida encontrada.",
                    Toast.LENGTH_LONG).show();
            return;
        }

        JSONArray current = loadRules();
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Importar " + imported.length() + " regra(s)?")
                .setMessage("Você tem " + current.length() + " regra(s) hoje.\n\n"
                        + "SUBSTITUIR apaga as atuais e fica só com as do arquivo. "
                        + "ADICIONAR mantém as atuais e soma as importadas no fim da lista.")
                .setNegativeButton("CANCELAR", null)
                .setNeutralButton("ADICIONAR", (d, w) -> {
                    JSONArray merged = loadRules();
                    for (int i = 0; i < imported.length(); i++) {
                        merged.put(imported.optJSONObject(i));
                    }
                    saveRules(merged);
                    renderRules();
                    Toast.makeText(this, imported.length() + " regra(s) adicionada(s).",
                            Toast.LENGTH_SHORT).show();
                })
                .setPositiveButton("SUBSTITUIR", (d, w) -> {
                    saveRules(imported);
                    renderRules();
                    Toast.makeText(this, "Regras substituídas pelo backup.",
                            Toast.LENGTH_SHORT).show();
                })
                .create();
        dialog.show();
        NeonUi.styleDialog(dialog);
    }

    /** Aceita o formato exportado ({rules:[...]}) ou uma lista pura de regras. */
    private JSONArray parseImportedRules(String text) {
        try {
            JSONArray raw;
            String trimmed = text.trim();
            if (trimmed.startsWith("{")) {
                JSONObject root = new JSONObject(trimmed);
                raw = root.optJSONArray("rules");
                if (raw == null) raw = root.optJSONArray("regras");
                if (raw == null) return null;
            } else {
                raw = new JSONArray(trimmed);
            }
            JSONArray valid = new JSONArray();
            Set<String> ids = new HashSet<>();
            for (int i = 0; i < raw.length(); i++) {
                JSONObject r = raw.optJSONObject(i);
                if (r == null) continue;
                String trigger = r.optString("trigger", "").trim();
                String reply = r.optString("reply", "").trim();
                if (trigger.isEmpty() || reply.isEmpty()) continue;
                JSONObject copy = new JSONObject(r.toString());
                String id = copy.optString("id", "");
                if (id.isEmpty() || ids.contains(id)) {
                    id = UUID.randomUUID().toString();
                    copy.put("id", id);
                }
                ids.add(id);
                if (!copy.has("enabled")) copy.put("enabled", true);
                valid.put(copy);
            }
            return valid;
        } catch (Exception e) {
            return null;
        }
    }

    private void showConflicts() {
        JSONArray rules = loadRules();
        List<String> problems = new ArrayList<>();
        Map<String, Integer> synonymOwner = new HashMap<>();
        Map<String, Integer> exactSeen = new HashMap<>();

        for (int i = 0; i < rules.length(); i++) {
            JSONObject rule = rules.optJSONObject(i);
            if (rule == null) continue;
            String trigger = rule.optString("trigger", "").trim();
            boolean enabled = rule.optBoolean("enabled", true);

            if (rule.optString("reply", "").trim().isEmpty()
                    && rule.optString("category_id", "").isEmpty()) {
                problems.add("• Regra " + (i + 1) + " (\"" + trigger
                        + "\") está sem resposta.");
            }
            if ("*".equals(trigger) && i < rules.length() - 1) {
                problems.add("• Regra " + (i + 1) + " usa * (qualquer mensagem) "
                        + "mas não é a última: ela pode roubar mensagens das seguintes.");
            }

            String exactKey = normalize(trigger) + "|" + RuleEngine.modeOf(rule);
            Integer previous = exactSeen.get(exactKey);
            if (previous != null) {
                problems.add("• Regras " + (previous + 1) + " e " + (i + 1)
                        + " são duplicadas (mesmo gatilho \"" + trigger + "\").");
            } else {
                exactSeen.put(exactKey, i);
            }

            if (!enabled) continue;
            for (String synonym : RuleMatcher.splitList(trigger)) {
                String key = normalize(synonym);
                if (key.isEmpty() || "*".equals(key)) continue;
                Integer owner = synonymOwner.get(key);
                if (owner != null && owner != i) {
                    problems.add("• \"" + synonym + "\" aparece nas regras "
                            + (owner + 1) + " e " + (i + 1)
                            + ": só a primeira responde.");
                } else {
                    synonymOwner.put(key, i);
                }
            }
        }

        String message = problems.isEmpty()
                ? "✅ Nenhuma duplicidade ou conflito encontrado em "
                + rules.length() + " regra(s)."
                : String.join("\n\n", problems);
        TextView body = text(message, 14, Color.rgb(230, 245, 235), false);
        body.setPadding(dp(20), dp(12), dp(20), dp(12));
        ScrollView sv = new ScrollView(this);
        sv.addView(body);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Duplicadas e conflitos")
                .setView(sv)
                .setPositiveButton("FECHAR", null)
                .create();
        dialog.show();
        NeonUi.styleDialog(dialog);
    }

    // ------------------------------------------------------------------
    // Operações na lista
    // ------------------------------------------------------------------

    private JSONObject findRule(String id) {
        JSONArray rules = loadRules();
        for (int i = 0; i < rules.length(); i++) {
            JSONObject rule = rules.optJSONObject(i);
            if (rule != null && id.equals(rule.optString("id"))) return rule;
        }
        return null;
    }

    private void confirmDelete(String id) {
        new AlertDialog.Builder(this)
                .setTitle("Excluir regra?")
                .setMessage("Essa regra deixará de responder automaticamente.")
                .setNegativeButton("CANCELAR", null)
                .setPositiveButton("EXCLUIR", (d, w) -> {
                    deleteRule(id);
                    renderRules();
                })
                .show();
    }

    private void deleteRule(String id) {
        JSONArray oldRules = loadRules();
        JSONArray newRules = new JSONArray();

        for (int i = 0; i < oldRules.length(); i++) {
            JSONObject rule = oldRules.optJSONObject(i);
            if (rule == null) continue;

            if (!id.equals(rule.optString("id"))) {
                newRules.put(rule);
            }
        }

        saveRules(newRules);
    }

    private void toggleRule(String id) {
        JSONArray rules = loadRules();
        for (int i = 0; i < rules.length(); i++) {
            JSONObject rule = rules.optJSONObject(i);
            if (rule == null || !id.equals(rule.optString("id"))) continue;
            try {
                rule.put("enabled", !rule.optBoolean("enabled", true));
            } catch (Exception ignored) {
            }
            break;
        }
        saveRules(rules);
        renderRules();
    }

    private void duplicateRule(String id) {
        JSONArray rules = loadRules();
        for (int i = 0; i < rules.length(); i++) {
            JSONObject rule = rules.optJSONObject(i);
            if (rule == null || !id.equals(rule.optString("id"))) continue;
            try {
                JSONObject copy = new JSONObject(rule.toString());
                copy.put("id", UUID.randomUUID().toString());
                copy.put("enabled", false);
                copy.put("trigger", rule.optString("trigger") + " (cópia)");
                JSONArray updated = new JSONArray();
                for (int j = 0; j < rules.length(); j++) {
                    updated.put(rules.opt(j));
                    if (j == i) updated.put(copy);
                }
                saveRules(updated);
                Toast.makeText(this,
                        "Regra duplicada e pausada. Edite o gatilho e ative-a.",
                        Toast.LENGTH_LONG).show();
                renderRules();
            } catch (Exception ignored) {
            }
            return;
        }
    }

    private void moveRule(String id, int direction) {
        JSONArray rules = loadRules();
        int from = -1;
        for (int i = 0; i < rules.length(); i++) {
            JSONObject rule = rules.optJSONObject(i);
            if (rule != null && id.equals(rule.optString("id"))) {
                from = i;
                break;
            }
        }
        int to = from + direction;
        if (from < 0 || to < 0 || to >= rules.length()) return;
        JSONArray reordered = new JSONArray();
        for (int i = 0; i < rules.length(); i++) {
            if (i == to) reordered.put(rules.optJSONObject(from));
            else if (i == from) reordered.put(rules.optJSONObject(to));
            else reordered.put(rules.optJSONObject(i));
        }
        saveRules(reordered);
        renderRules();
    }

    private JSONArray loadRules() {
        return RuleEngine.load(prefs);
    }

    private void saveRules(JSONArray rules) {
        prefs.edit()
                .putString(RuleEngine.KEY_RULES, rules.toString())
                .apply();
    }

    // ------------------------------------------------------------------
    // UI helpers
    // ------------------------------------------------------------------

    private TextView label(String value) {
        TextView t = text(value, 13, Color.WHITE, true);
        t.setPadding(0, dp(10), 0, 0);
        return t;
    }

    private TextView hint(String value) {
        return text(value, 11, NeonUi.TEXT_DIM, false);
    }

    private LinearLayout dialogBox() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18), dp(8), dp(18), dp(8));
        return box;
    }

    private LinearLayout card() {
        return NeonUi.card(this);
    }

    private EditText field(String hint) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setTextColor(Color.WHITE);
        e.setHintTextColor(Color.rgb(120, 120, 120));
        e.setTextSize(14);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        lp.setMargins(0, dp(5), 0, dp(10));
        e.setLayoutParams(lp);

        return e;
    }

    private Button actionButton(String label, boolean orange) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextColor(Color.WHITE);
        b.setTextSize(12);
        b.setTypeface(null, 1);
        b.setBackgroundResource(getResources().getIdentifier(
                orange ? "button_orange" : "button_dark",
                "drawable",
                getPackageName()
        ));

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(54)
        );
        lp.setMargins(0, dp(4), 0, dp(4));
        b.setLayoutParams(lp);

        return b;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(null, 1);
        return t;
    }

    private void gap(int height) {
        View v = new View(this);
        content.addView(v, new LinearLayout.LayoutParams(1, dp(height)));
    }

    private int dp(int value) {
        return Math.round(
                value * getResources().getDisplayMetrics().density
        );
    }
}
