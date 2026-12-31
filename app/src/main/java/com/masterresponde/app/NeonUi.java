package com.masterresponde.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

/**
 * Design system "Master Play Neon": preto, verde neon e detalhes dourados,
 * no modelo da arte do robô. Todas as telas usam estas peças: cabeçalho hero
 * com o robô, cartões de vidro escuro com borda verde, botões em pílula,
 * selos de status e títulos de seção.
 */
final class NeonUi {

    // Paleta Master Play Neon
    static final int BG = Color.rgb(2, 8, 5);
    static final int PANEL = Color.rgb(6, 20, 12);
    static final int PANEL_DEEP = Color.rgb(3, 12, 7);
    static final int NEON = Color.rgb(57, 255, 120);
    static final int NEON_SOFT = Color.rgb(0, 230, 125);
    static final int NEON_DEEP = Color.rgb(0, 170, 80);
    static final int GOLD = Color.rgb(255, 196, 64);
    static final int GOLD_DEEP = Color.rgb(214, 150, 32);
    static final int TEXT = Color.WHITE;
    static final int TEXT_SOFT = Color.rgb(205, 228, 214);
    static final int TEXT_DIM = Color.rgb(150, 175, 160);
    static final int DANGER = Color.rgb(255, 90, 90);
    static final int WARN = Color.rgb(255, 190, 70);

    private NeonUi() {
    }

    static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    // ------------------------------------------------------------------
    // Fundos
    // ------------------------------------------------------------------

    /** Cartão de vidro escuro com borda verde neon em degradê. */
    static LayerDrawable glass(Context c, int radiusDp) {
        return glass(c, radiusDp, NEON_DEEP, GOLD_DEEP);
    }

    static LayerDrawable glass(Context c, int radiusDp, int borderA, int borderB) {
        GradientDrawable outer = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR, new int[]{borderA, borderB});
        outer.setCornerRadius(dp(c, radiusDp));
        GradientDrawable inner = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{PANEL, PANEL_DEEP});
        inner.setCornerRadius(dp(c, Math.max(0, radiusDp - 1)));
        LayerDrawable layers = new LayerDrawable(new GradientDrawable[]{outer, inner});
        layers.setLayerInset(1, dp(c, 1), dp(c, 1), dp(c, 1), dp(c, 1));
        return layers;
    }

    /** Pílula principal: degradê verde neon. */
    static GradientDrawable pillPrimary(Context c) {
        GradientDrawable d = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{Color.rgb(20, 220, 95), NEON});
        d.setCornerRadius(dp(c, 27));
        d.setStroke(dp(c, 1), Color.rgb(170, 255, 200));
        return d;
    }

    /** Pílula secundária: vidro escuro com borda verde. */
    static GradientDrawable pillSecondary(Context c) {
        GradientDrawable d = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.rgb(10, 34, 20), Color.rgb(4, 16, 9)});
        d.setCornerRadius(dp(c, 27));
        d.setStroke(dp(c, 1), NEON_DEEP);
        return d;
    }

    static GradientDrawable pillDanger(Context c) {
        GradientDrawable d = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.rgb(40, 10, 12), Color.rgb(22, 5, 7)});
        d.setCornerRadius(dp(c, 27));
        d.setStroke(dp(c, 1), Color.rgb(190, 60, 70));
        return d;
    }

    static GradientDrawable rounded(Context c, int fill, int stroke, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(dp(c, radiusDp));
        if (stroke != 0) {
            d.setStroke(dp(c, 1), stroke);
        }
        return d;
    }

    static GradientDrawable circle(Context c, int fill, int stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(fill);
        if (stroke != 0) {
            d.setStroke(dp(c, 1), stroke);
        }
        return d;
    }

    // ------------------------------------------------------------------
    // Textos da marca
    // ------------------------------------------------------------------

    /** "MASTER RESPONDE" com RESPONDE em verde neon, fonte pesada. */
    static TextView brandTitle(Context c, float size) {
        SpannableString s = new SpannableString("MASTER RESPONDE");
        s.setSpan(new ForegroundColorSpan(NEON), 7, s.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(Color.WHITE);
        t.setMaxLines(1);
        t.setTypeface(Typeface.create("sans-serif-black", Typeface.NORMAL));
        return t;
    }

    static TextView text(Context c, String value, float size, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setIncludeFontPadding(false);
        if (bold) {
            t.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        }
        return t;
    }

    /** Título de seção: barra verde neon + texto branco em caixa alta. */
    static TextView sectionTitle(Context c, String value) {
        TextView t = text(c, value, 13, Color.WHITE, true);
        t.setLetterSpacing(0.05f);
        GradientDrawable bar = new GradientDrawable();
        bar.setColor(NEON);
        bar.setCornerRadius(dp(c, 2));
        bar.setBounds(0, 0, dp(c, 4), dp(c, 16));
        t.setCompoundDrawables(bar, null, null, null);
        t.setCompoundDrawablePadding(dp(c, 8));
        return t;
    }

    /** Selo em pílula com bolinha de status (ex.: ● BOT ATIVO). */
    static TextView statusPill(Context c, String label, int color) {
        TextView t = text(c, "● " + label, 10, color, true);
        t.setGravity(Gravity.CENTER);
        t.setMaxLines(1);
        t.setPadding(dp(c, 12), dp(c, 5), dp(c, 12), dp(c, 5));
        t.setBackground(rounded(c,
                Color.argb(46, Color.red(color), Color.green(color), Color.blue(color)),
                color, 14));
        return t;
    }

    // ------------------------------------------------------------------
    // Cabeçalho hero + tela completa
    // ------------------------------------------------------------------

    /**
     * Cabeçalho hero no modelo da prévia: robô em círculo dourado, marca,
     * título da tela, subtítulo e selo do BOT. O botão de voltar é uma
     * pílula circular verde à esquerda.
     */
    static View heroHeader(Activity a, String title, String subtitle) {
        FrameLayout frame = new FrameLayout(a);
        GradientDrawable bg = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{Color.rgb(2, 10, 6), Color.rgb(4, 34, 18),
                        Color.rgb(3, 16, 9), Color.rgb(46, 32, 6)});
        frame.setBackground(bg);
        frame.addView(new NeonAccentView(a), new FrameLayout.LayoutParams(-1, -1));

        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(a, 10), dp(a, 8), dp(a, 12), dp(a, 8));

        FrameLayout back = new FrameLayout(a);
        back.setBackground(circle(a, Color.rgb(6, 30, 17), NEON_DEEP));
        back.addView(new NeonIconView(a, "back", NEON),
                new FrameLayout.LayoutParams(dp(a, 24), dp(a, 24), Gravity.CENTER));
        back.setContentDescription("Voltar");
        back.setOnClickListener(v -> a.finish());
        row.addView(back, new LinearLayout.LayoutParams(dp(a, 46), dp(a, 46)));

        FrameLayout robotRing = new FrameLayout(a);
        robotRing.setBackground(circle(a, Color.rgb(8, 26, 14), GOLD));
        ImageView robot = new ImageView(a);
        robot.setImageResource(R.drawable.mascot_head);
        robot.setScaleType(ImageView.ScaleType.FIT_CENTER);
        robotRing.addView(robot,
                new FrameLayout.LayoutParams(dp(a, 52), dp(a, 52), Gravity.CENTER));
        LinearLayout.LayoutParams ringLp = new LinearLayout.LayoutParams(dp(a, 62), dp(a, 62));
        ringLp.leftMargin = dp(a, 8);
        row.addView(robotRing, ringLp);

        LinearLayout titles = new LinearLayout(a);
        titles.setOrientation(LinearLayout.VERTICAL);
        titles.setGravity(Gravity.CENTER_VERTICAL);
        titles.setPadding(dp(a, 10), 0, dp(a, 6), 0);
        titles.addView(brandTitle(a, 13), new LinearLayout.LayoutParams(-1, -2));
        TextView t = text(a, title, 20, Color.WHITE, true);
        t.setMaxLines(1);
        t.setTypeface(Typeface.create("sans-serif-black", Typeface.NORMAL));
        titles.addView(t, new LinearLayout.LayoutParams(-1, -2));
        if (subtitle != null && !subtitle.isEmpty()) {
            TextView s = text(a, subtitle, 11.5f, TEXT_DIM, false);
            s.setMaxLines(2);
            titles.addView(s, new LinearLayout.LayoutParams(-1, -2));
        }
        row.addView(titles, new LinearLayout.LayoutParams(0, -2, 1f));

        SharedPreferences prefs =
                a.getSharedPreferences("master_responde", Context.MODE_PRIVATE);
        boolean enabled = prefs.getBoolean("bot_enabled", false);
        row.addView(statusPill(a, enabled ? "BOT ATIVO" : "BOT PAUSADO",
                enabled ? NEON : WARN), new LinearLayout.LayoutParams(-2, -2));

        frame.addView(row, new FrameLayout.LayoutParams(-1, -1));

        View line = new View(a);
        line.setBackground(new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{NEON, GOLD, Color.argb(0, 255, 196, 64)}));
        frame.addView(line,
                new FrameLayout.LayoutParams(-1, dp(a, 2), Gravity.BOTTOM));
        return frame;
    }

    /** Tela completa: fundo preto neon, cabeçalho hero e o conteúdo abaixo. */
    static View wrap(Activity a, String title, String subtitle, View body) {
        LinearLayout outer = new LinearLayout(a);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackgroundResource(R.drawable.app_background);
        outer.addView(heroHeader(a, title, subtitle),
                new LinearLayout.LayoutParams(-1, dp(a, 104)));
        outer.addView(body, new LinearLayout.LayoutParams(-1, 0, 1f));
        styleButtons(body, new boolean[]{true});
        watch(body);
        return outer;
    }

    // ------------------------------------------------------------------
    // Botões em pílula
    // ------------------------------------------------------------------

    static boolean isPrimaryLabel(String label) {
        if (label == null) {
            return false;
        }
        String s = label.toUpperCase();
        return s.contains("SALVAR") || s.contains("EDITAR") || s.contains("NOVA")
                || s.contains("NOVO") || s.contains("ADICIONAR") || s.contains("GERAR")
                || (s.contains("ATIVAR") && !s.contains("DESATIVAR"))
                || s.contains("ENVIAR") || s.contains("CONFIRMAR")
                || s.contains("CONECTAR") || s.contains("INICIAR")
                || s.contains("FERRAMENTAS")
                || s.startsWith("+");
    }

    static void styleButton(Button b, boolean primary) {
        Context c = b.getContext();
        String label = b.getText() == null ? "" : b.getText().toString();
        boolean danger = label.toUpperCase().contains("EXCLUIR")
                || label.toUpperCase().contains("APAGAR");
        b.setBackground(danger ? pillDanger(c)
                : primary ? pillPrimary(c) : pillSecondary(c));
        b.setTextColor(danger ? Color.rgb(255, 170, 170)
                : primary ? Color.rgb(2, 26, 12) : Color.WHITE);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        b.setAllCaps(true);
        b.setStateListAnimator(null);
        ViewGroup.LayoutParams lp = b.getLayoutParams();
        if (lp instanceof ViewGroup.MarginLayoutParams) {
            ViewGroup.MarginLayoutParams m = (ViewGroup.MarginLayoutParams) lp;
            if (m.height > 0) {
                m.height = Math.max(m.height, dp(c, 52));
            }
            m.topMargin = Math.max(m.topMargin, dp(c, 5));
            m.bottomMargin = Math.max(m.bottomMargin, dp(c, 5));
        }
    }

    /** O primeiro botão de cada tela é a ação principal (verde neon). */
    static void styleButtons(View v, boolean[] first) {
        if (v instanceof Button) {
            Button b = (Button) v;
            if ("neon_keep".equals(b.getTag())) {
                return;
            }
            String label = b.getText() == null ? "" : b.getText().toString();
            boolean primary = first[0] || isPrimaryLabel(label);
            first[0] = false;
            styleButton(b, primary);
            return;
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                styleButtons(g.getChildAt(i), first);
            }
        }
    }

    // ------------------------------------------------------------------
    // Auto-estilo: aplica o visual neon a qualquer view criada, inclusive
    // as adicionadas depois (listas redesenhadas).
    // ------------------------------------------------------------------

    private static final ViewGroup.OnHierarchyChangeListener WATCHER =
            new ViewGroup.OnHierarchyChangeListener() {
                @Override
                public void onChildViewAdded(View parent, View child) {
                    watch(child);
                }

                @Override
                public void onChildViewRemoved(View parent, View child) {
                }
            };

    static void watch(View v) {
        if (v == null) {
            return;
        }
        style(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            g.setOnHierarchyChangeListener(WATCHER);
            for (int i = 0; i < g.getChildCount(); i++) {
                watch(g.getChildAt(i));
            }
        }
    }

    private static void style(View v) {
        Context c = v.getContext();
        if (v instanceof EditText) {
            EditText e = (EditText) v;
            e.setBackground(rounded(c, Color.rgb(4, 18, 10), NEON_DEEP, 16));
            e.setTextColor(Color.WHITE);
            e.setHintTextColor(Color.rgb(120, 150, 130));
            e.setPadding(dp(c, 14), dp(c, 12), dp(c, 14), dp(c, 12));
            return;
        }
        if (v instanceof Spinner) {
            v.setBackground(rounded(c, Color.rgb(4, 18, 10), NEON_DEEP, 16));
            v.setPadding(dp(c, 10), dp(c, 6), dp(c, 10), dp(c, 6));
            return;
        }
        if (v instanceof CompoundButton) {
            CompoundButton cb = (CompoundButton) v;
            cb.setButtonTintList(ColorStateList.valueOf(NEON_SOFT));
            return;
        }
        if (v instanceof Button) {
            Button b = (Button) v;
            if ("neon_keep".equals(b.getTag())) {
                return;
            }
            String label = b.getText() == null ? "" : b.getText().toString();
            // Botões só de ícone (voltar/recarregar) ficam circulares.
            if (label.trim().length() <= 1) {
                b.setBackground(circle(c, Color.rgb(6, 30, 17), NEON_DEEP));
                b.setTextColor(NEON);
                b.setStateListAnimator(null);
                return;
            }
            styleButton(b, isPrimaryLabel(label));
            return;
        }
        if (v instanceof TextView) {
            TextView t = (TextView) v;
            if (t.getCompoundDrawables()[0] != null) {
                return;
            }
            CharSequence cs = t.getText();
            if (cs == null) {
                return;
            }
            String str = cs.toString();
            int col = t.getCurrentTextColor();
            boolean accent = (Color.red(col) >= 230 && Color.green(col) >= 110
                    && Color.green(col) <= 210 && Color.blue(col) <= 110)
                    || (Color.green(col) >= 200 && Color.red(col) <= 90
                    && Color.blue(col) <= 160);
            boolean bold = t.getTypeface() != null && t.getTypeface().isBold();
            if (accent && bold && str.length() >= 3 && str.length() <= 48
                    && str.equals(str.toUpperCase())) {
                GradientDrawable bar = new GradientDrawable();
                bar.setColor(NEON);
                bar.setCornerRadius(dp(c, 2));
                bar.setBounds(0, 0, dp(c, 4), dp(c, 16));
                t.setCompoundDrawables(bar, null, null, null);
                t.setCompoundDrawablePadding(dp(c, 8));
                t.setTextColor(Color.WHITE);
                t.setLetterSpacing(0.04f);
            }
        }
    }

    /** Aplica o visual neon à janela de um diálogo já criado. */
    static void styleDialog(AlertDialog dialog) {
        if (dialog == null || dialog.getWindow() == null) {
            return;
        }
        Context c = dialog.getContext();
        dialog.getWindow().setBackgroundDrawable(glass(c, 24));
        Button positive = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        if (positive != null) {
            positive.setTextColor(NEON);
            positive.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        }
        Button negative = dialog.getButton(AlertDialog.BUTTON_NEGATIVE);
        if (negative != null) {
            negative.setTextColor(TEXT_DIM);
        }
        Button neutral = dialog.getButton(AlertDialog.BUTTON_NEUTRAL);
        if (neutral != null) {
            neutral.setTextColor(GOLD);
        }
    }

    // ------------------------------------------------------------------
    // Cartões
    // ------------------------------------------------------------------

    /** Círculo com ícone colorido (usado nos cartões de status). */
    static View iconTile(Context c, String icon, int color) {
        FrameLayout f = new FrameLayout(c);
        f.setBackground(circle(c,
                Color.argb(40, Color.red(color), Color.green(color), Color.blue(color)),
                Color.argb(190, Color.red(color), Color.green(color), Color.blue(color))));
        f.addView(new NeonIconView(c, icon, color),
                new FrameLayout.LayoutParams(dp(c, 24), dp(c, 24), Gravity.CENTER));
        return f;
    }

    /** Cartão de status em linha: ícone circular, rótulo, valor e descrição. */
    static LinearLayout statusCard(Context c, String icon, int color, String label,
                                   String value, String desc) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(c, 14), dp(c, 12), dp(c, 14), dp(c, 12));
        row.setBackground(glass(c, 20));
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
        rlp.setMargins(0, dp(c, 5), 0, dp(c, 5));
        row.setLayoutParams(rlp);

        row.addView(iconTile(c, icon, color),
                new LinearLayout.LayoutParams(dp(c, 48), dp(c, 48)));

        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(c, 12), 0, dp(c, 8), 0);

        TextView l = text(c, label.toUpperCase(), 10.5f, TEXT_DIM, true);
        l.setLetterSpacing(0.08f);
        col.addView(l);

        TextView val = text(c, value, 16, color, true);
        val.setTypeface(Typeface.create("sans-serif-black", Typeface.NORMAL));
        col.addView(val);

        if (desc != null && !desc.isEmpty()) {
            col.addView(text(c, desc, 11, TEXT_DIM, false));
        }
        row.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
        row.addView(new NeonIconView(c, "chevron", NEON_DEEP),
                new LinearLayout.LayoutParams(dp(c, 20), dp(c, 20)));
        return row;
    }

    /** Cartão de vidro vazio para montar o conteúdo da tela. */
    static LinearLayout card(Context c) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(c, 16), dp(c, 16), dp(c, 16), dp(c, 16));
        box.setBackground(glass(c, 22));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, dp(c, 6), 0, dp(c, 6));
        box.setLayoutParams(lp);
        return box;
    }

    /** Atalho em grade: ícone circular e título. */
    static LinearLayout gridTile(Context c, String icon, int color, String label,
                                 Runnable action) {
        LinearLayout tile = new LinearLayout(c);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER);
        tile.setPadding(dp(c, 6), dp(c, 14), dp(c, 6), dp(c, 12));
        tile.setBackground(glass(c, 20));
        tile.addView(iconTile(c, icon, color),
                new LinearLayout.LayoutParams(dp(c, 52), dp(c, 52)));
        TextView caption = text(c, label, 12, Color.WHITE, true);
        caption.setGravity(Gravity.CENTER);
        caption.setPadding(0, dp(c, 8), 0, 0);
        tile.addView(caption);
        if (action != null) {
            tile.setClickable(true);
            tile.setFocusable(true);
            tile.setOnClickListener(v -> action.run());
        }
        return tile;
    }
}
