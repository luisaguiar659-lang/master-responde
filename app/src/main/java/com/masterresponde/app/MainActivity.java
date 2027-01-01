package com.masterresponde.app;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.masterresponde.app.engines.AutomationCloudEngine;
import com.masterresponde.app.engines.MasterIBOEngine;

import java.util.Calendar;
import java.util.HashSet;
import java.util.Set;

public class MainActivity extends Activity {

    // Paleta Master Play Neon (preto + verde neon + dourado)
    private static final int BG = Color.BLACK;
    private static final int CYAN = Color.rgb(0, 242, 110);
    private static final int BLUE = Color.rgb(0, 242, 70);
    private static final int GREEN = Color.rgb(0, 230, 125);
    private static final int ORANGE = Color.rgb(255, 196, 64);
    private static final int PURPLE = Color.rgb(150, 230, 90);
    private static final int RED = Color.rgb(255, 65, 85);
    private static final int YELLOW = Color.rgb(255, 196, 64);
    private static final int GREY = Color.rgb(145, 168, 153);
    private static final int PANEL_EDGE = Color.rgb(0, 90, 38);

    private static final int PERIOD_TODAY = 0;
    private static final int PERIOD_WEEK = 1;
    private static final int PERIOD_ALL = 2;
    private static final long DAY_MS = 86400000L;
    private static final long REFRESH_MS = 4000L;

    private LinearLayout content;
    private SharedPreferences prefs;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            refreshStatus();
            refreshData();
            ui.postDelayed(this, REFRESH_MS);
        }
    };

    private TextView dashboardBotBadge;
    private View bellDot;
    private Chip botChip;
    private Chip waChip;
    private Chip masterflixChip;
    private Chip stvChip;
    private Chip gerenciaChip;
    private Chip engineChip;

    private NeonToggleView botToggle;

    // Dashboard (atualizados no lugar, sem recriar a tela)
    private TextView tvReceived;
    private TextView tvSent;
    private TextView tvErrors;
    private TextView tvRingSuffix;
    private NeonRingView ring;
    private NeonBarChartView chart;
    private TextView tvSumTotal;
    private TextView tvSumToday;
    private TextView tvSumTests;
    private TextView tvSumResellers;
    private final TextView[] periodTabs = new TextView[3];
    private int period = PERIOD_TODAY;
    private long lastRebindAt;

    private FrameLayout menuOverlay;
    private FrameLayout navWrapper;
    private ScrollView drawerScroll;
    private LinearLayout drawerPanel;
    private int drawerWidth;

    /** Pílula de status: bolinha colorida + texto, com a cor da borda seguindo o estado. */
    private final class Chip {
        final TextView label;
        final TextView sub;
        final View dot;
        final View pill;

        Chip(TextView label, View dot, View pill) {
            this(label, null, dot, pill);
        }

        Chip(TextView label, TextView sub, View dot, View pill) {
            this.label = label;
            this.sub = sub;
            this.dot = dot;
            this.pill = pill;
        }

        void set(String text, String subText, int color) {
            if (sub != null) {
                sub.setText(subText);
            }
            set(text, color);
        }

        void set(String text, int color) {
            label.setText(text);
            GradientDrawable d = new GradientDrawable();
            d.setShape(GradientDrawable.OVAL);
            d.setColor(color);
            dot.setBackground(d);
            pill.setBackground(roundedBackground(tint(color, 0.16f), tint(color, 0.55f), 12, 1));
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        prefs = getSharedPreferences("master_responde", MODE_PRIVATE);

        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 100);
        }

        buildScreen();

        // Inicia motores integrados automaticamente
        if (prefs.getBoolean("auto_start_engines", true)) {
            content.postDelayed(() -> {
                AutomationCloudEngine.start(this);
                MasterIBOEngine.start(this);
            }, 1200L);
        }

        // Inicia o MasterFlix automaticamente ao abrir o aplicativo
        if (prefs.getBoolean("auto_start_masterflix", true)) {
            content.postDelayed(() -> {
                try {
                    Intent intent = new Intent(this, MasterflixActivity.class);
                    startActivity(intent);
                } catch (Exception ignored) {
                }
            }, 800L);
        }

        if (prefs.getBoolean("auto_reconnect_engine", true)) {
            BackgroundRuntime.requestListenerRebind(this);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (prefs.getBoolean("auto_reconnect_engine", true)) {
            BackgroundRuntime.requestListenerRebind(this);
        }

        if (content != null) {
            ui.removeCallbacks(ticker);
            ticker.run();

            boolean returnToMenu = prefs.getBoolean("return_to_menu_after_child", false);

            if (returnToMenu) {
                prefs.edit().putBoolean("return_to_menu_after_child", false).apply();

                if (prefs.getBoolean("return_to_menu_enabled", true)) {
                    content.postDelayed(this::openMenu, 180L);
                }
            }
        }
    }

    @Override
    protected void onPause() {
        ui.removeCallbacks(ticker);
        super.onPause();
    }

    @Override
    public void onBackPressed() {
        if (menuOverlay != null && menuOverlay.getVisibility() == View.VISIBLE) {
            closeMenu();
            return;
        }

        super.onBackPressed();
    }

    // ------------------------------------------------------------------
    // Estrutura da tela
    // ------------------------------------------------------------------

    private void buildScreen() {
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(0);

        FrameLayout shell = new FrameLayout(this);
        shell.setBackgroundResource(R.drawable.app_background);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setClipToPadding(false);

        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(12), dp(8), dp(12), dp(12));
        content.setClipChildren(false);
        scroll.addView(content);

        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));

        buildBottomNavigation(root);

        shell.addView(root, new FrameLayout.LayoutParams(-1, -1));
        buildDrawer(shell);

        // Edge-to-edge (targetSdk 35): respeita status bar e a navegação do
        // Android para a barra flutuante não ficar sob os botões do sistema.
        shell.setOnApplyWindowInsetsListener((v, insets) -> {
            int top = insets.getSystemWindowInsetTop();
            int bottom = insets.getSystemWindowInsetBottom();
            root.setPadding(0, top, 0, 0);
            if (navWrapper != null) {
                navWrapper.setPadding(dp(12), dp(4), dp(12), bottom + dp(10));
            }
            if (drawerPanel != null) {
                drawerPanel.setPadding(dp(12), top + dp(6), dp(12), bottom + dp(24));
            }
            return insets;
        });
        setContentView(shell);
        shell.requestApplyInsets();

        buildDashboard();
        refreshData();
    }

    private View buildHeader() {
        FrameLayout header = new FrameLayout(this);
        GradientDrawable bg = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{Color.BLACK, Color.rgb(2, 28, 14), Color.BLACK, Color.rgb(24, 17, 3)});
        header.setBackground(bg);
        header.addView(new NeonAccentView(this), new FrameLayout.LayoutParams(-1, -1));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(6), 0, dp(6), 0);

        FrameLayout menuBtn = new FrameLayout(this);
        menuBtn.setBackground(NeonUi.circle(this, Color.BLACK, NeonUi.NEON_DEEP));
        menuBtn.addView(icon("menu", NeonUi.NEON), new FrameLayout.LayoutParams(dp(26), dp(26), Gravity.CENTER));
        menuBtn.setContentDescription("Abrir menu");
        menuBtn.setOnClickListener(v -> openMenu());
        row.addView(menuBtn, new LinearLayout.LayoutParams(dp(46), dp(46)));

        LinearLayout center = new LinearLayout(this);
        center.setOrientation(LinearLayout.HORIZONTAL);
        center.setGravity(Gravity.CENTER);

        FrameLayout headRing = new FrameLayout(this);
        headRing.setBackground(NeonUi.circle(this, Color.BLACK, NeonUi.GOLD));
        ImageView head = new ImageView(this);
        head.setImageResource(R.drawable.ic_launcher_neon);
        head.setScaleType(ImageView.ScaleType.CENTER_CROP);
        headRing.addView(head, new FrameLayout.LayoutParams(dp(58), dp(58), Gravity.CENTER));
        center.addView(headRing, new LinearLayout.LayoutParams(dp(68), dp(68)));

        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        titles.setPadding(dp(6), 0, 0, 0);
        TextView title = brandTitle(21, true);
        title.setMaxLines(1);
        autoFit(title, 12, 21);
        titles.addView(title, new LinearLayout.LayoutParams(-1, -2));
        TextView sub = text("Central Inteligente de Atendimento", 11, CYAN, false);
        sub.setMaxLines(1);
        autoFit(sub, 8, 12);
        titles.addView(sub, new LinearLayout.LayoutParams(-1, -2));
        center.addView(titles, new LinearLayout.LayoutParams(0, -2, 1f));

        row.addView(center, new LinearLayout.LayoutParams(0, -1, 1f));

        FrameLayout bell = new FrameLayout(this);
        bell.setBackground(NeonUi.circle(this, Color.BLACK, NeonUi.NEON_DEEP));
        bell.addView(icon("bell", NeonUi.NEON), new FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER));
        bellDot = new View(this);
        GradientDrawable dotBg = new GradientDrawable();
        dotBg.setShape(GradientDrawable.OVAL);
        dotBg.setColor(Color.rgb(255, 60, 60));
        bellDot.setBackground(dotBg);
        bellDot.setVisibility(View.GONE);
        FrameLayout.LayoutParams dotLp = new FrameLayout.LayoutParams(dp(9), dp(9), Gravity.TOP | Gravity.END);
        dotLp.topMargin = dp(9);
        dotLp.rightMargin = dp(10);
        bell.addView(bellDot, dotLp);
        bell.setContentDescription("Histórico de eventos");
        bell.setOnClickListener(v -> startActivity(new Intent(this, EventHistoryActivity.class)));
        row.addView(bell, new LinearLayout.LayoutParams(dp(46), dp(46)));

        header.addView(row, new FrameLayout.LayoutParams(-1, -1));
        return header;
    }

    // ------------------------------------------------------------------
    // Menu lateral
    // ------------------------------------------------------------------

    private void buildDrawer(FrameLayout shell) {
        menuOverlay = new FrameLayout(this);
        menuOverlay.setBackgroundColor(Color.argb(205, 0, 0, 0));
        menuOverlay.setVisibility(View.GONE);
        menuOverlay.setOnClickListener(v -> closeMenu());

        int screenW = getResources().getDisplayMetrics().widthPixels;
        drawerWidth = Math.min(dp(360), Math.max(dp(290), Math.round(screenW * 0.72f)));

        drawerScroll = new ScrollView(this);
        drawerScroll.setVerticalScrollBarEnabled(false);
        drawerScroll.setBackground(gradientBorder(
                new int[]{CYAN, BLUE, ORANGE},
                GradientDrawable.Orientation.TL_BR,
                radii(0, 24, 24, 0), Color.rgb(2, 12, 6), Color.BLACK, 2));
        drawerScroll.setClickable(true);

        drawerPanel = new LinearLayout(this);
        drawerPanel.setOrientation(LinearLayout.VERTICAL);
        drawerPanel.setPadding(dp(12), dp(6), dp(12), dp(24));
        drawerScroll.addView(drawerPanel);

        // Cabeçalho com o robô
        FrameLayout banner = new FrameLayout(this);
        ImageView mascot = new ImageView(this);
        mascot.setImageResource(R.drawable.master_play_hero);
        mascot.setScaleType(ImageView.ScaleType.CENTER_CROP);
        banner.addView(mascot, new FrameLayout.LayoutParams(dp(126), dp(104), Gravity.START | Gravity.CENTER_VERTICAL));

        LinearLayout brand = new LinearLayout(this);
        brand.setOrientation(LinearLayout.VERTICAL);
        brand.setGravity(Gravity.CENTER_VERTICAL);
        TextView master = text("MASTER", 24, Color.WHITE, true);
        master.setTypeface(Typeface.create("sans-serif-black", Typeface.NORMAL));
        TextView responde = text("RESPONDE", 24, GREEN, true);
        responde.setTypeface(Typeface.create("sans-serif-black", Typeface.NORMAL));
        master.setMaxLines(1);
        responde.setMaxLines(1);
        autoFit(master, 14, 24);
        autoFit(responde, 14, 24);
        brand.addView(master, new LinearLayout.LayoutParams(-1, -2));
        brand.addView(responde, new LinearLayout.LayoutParams(-1, -2));
        brand.addView(text("Menu Principal", 14, Color.rgb(180, 215, 188), false));
        FrameLayout.LayoutParams brandLp = new FrameLayout.LayoutParams(-1, -1);
        brandLp.leftMargin = dp(124);
        brandLp.rightMargin = dp(34);
        banner.addView(brand, brandLp);

        NeonAccentView stripes = new NeonAccentView(this);
        stripes.setCompact(true);
        banner.addView(stripes, new FrameLayout.LayoutParams(dp(70), -1, Gravity.END));

        FrameLayout close = new FrameLayout(this);
        close.addView(icon("close", Color.WHITE), new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER));
        close.setContentDescription("Fechar menu");
        close.setOnClickListener(v -> closeMenu());
        banner.addView(close, new FrameLayout.LayoutParams(dp(40), dp(40), Gravity.END | Gravity.TOP));

        drawerPanel.addView(banner, new LinearLayout.LayoutParams(-1, dp(104)));

        // Atalhos rápidos
        LinearLayout shortcutsBox = drawerBox("rocket", ORANGE, "ATALHOS RÁPIDOS", CYAN);
        LinearLayout shortcuts = new LinearLayout(this);
        shortcuts.setOrientation(LinearLayout.HORIZONTAL);
        drawerLogoShortcut(shortcuts, R.drawable.logo_stv, PURPLE, "STV+", () ->
                launchFromMenu(new Intent(this, StvPlusActivity.class)));
        drawerLogoShortcut(shortcuts, R.drawable.logo_masterflix, ORANGE, "GERAR\nTESTE", () ->
                confirmGenerateTest("MasterFlix", MasterflixActivity.class, true));
        drawerShortcut(shortcuts, "person_add", GREEN, "NOVA\nREVENDA", false, () ->
                launchFromMenu(new Intent(this, ResellersActivity.class)));
        shortcutsBox.addView(shortcuts, new LinearLayout.LayoutParams(-1, dp(88)));

        // Módulos
        LinearLayout modules = drawerBox("layers", ORANGE, "MÓDULOS", CYAN);
        drawerLink(modules, "Regras", "book", CYAN, () -> launchFromMenu(new Intent(this, RulesActivity.class)));
        drawerLink(modules, "Revendas", "people", CYAN, () -> launchFromMenu(new Intent(this, ResellersActivity.class)));
        drawerLink(modules, "Mensagens e Tempos", "msgtext", CYAN, () -> launchFromMenu(new Intent(this, MessageSettingsActivity.class)));
        drawerLink(modules, "Grupos", "people", CYAN, () -> launchFromMenu(new Intent(this, GroupsActivity.class)));
        drawerLink(modules, "Categorias", "layers", CYAN, () -> launchFromMenu(new Intent(this, CategoriesActivity.class)));
        drawerLogoLink(modules, "Painel GerenciaApp", R.drawable.logo_gerencia_robot, () -> launchFromMenu(new Intent(this, GerenciaAppActivity.class)));

        // Controle e diagnóstico
        LinearLayout control = drawerBox("gear", ORANGE, "CONTROLE E DIAGNÓSTICO", ORANGE);
        drawerLink(control, "Monitoramento", "monitor", CYAN, () -> launchFromMenu(new Intent(this, MonitoringActivity.class)));
        drawerLink(control, "Histórico", "clock", CYAN, () -> launchFromMenu(new Intent(this, EventHistoryActivity.class)));
        drawerLink(control, "Simulador de Gatilhos", "bolt", ORANGE, () -> launchFromMenu(new Intent(this, TriggerSimulatorActivity.class)));
        drawerLink(control, "Backup / Restauração", "database", CYAN, () -> launchFromMenu(new Intent(this, BackupActivity.class)));
        drawerLink(control, "Central de Diagnóstico", "pulse", CYAN, () -> launchFromMenu(new Intent(this, DiagnosticsActivity.class)));

        // Configurações (destaque laranja)
        LinearLayout settings = new LinearLayout(this);
        settings.setOrientation(LinearLayout.HORIZONTAL);
        settings.setGravity(Gravity.CENTER_VERTICAL);
        settings.setPadding(dp(14), 0, dp(12), 0);
        settings.setBackground(gradientBorder(
                new int[]{ORANGE, Color.rgb(255, 196, 64), ORANGE},
                GradientDrawable.Orientation.LEFT_RIGHT,
                radii(16, 16, 16, 16), Color.rgb(18, 13, 2), Color.BLACK, 2));
        settings.addView(icon("gear", ORANGE), new LinearLayout.LayoutParams(dp(26), dp(26)));
        TextView settingsLabel = text("Configurações", 15, Color.WHITE, true);
        settingsLabel.setPadding(dp(14), 0, 0, 0);
        settings.addView(settingsLabel, new LinearLayout.LayoutParams(0, -2, 1f));
        settings.addView(icon("chevron", Color.WHITE), new LinearLayout.LayoutParams(dp(20), dp(20)));
        settings.setOnClickListener(v -> {
            closeMenu();
            launchFromMenu(new Intent(this, AppSettingsActivity.class));
        });
        LinearLayout.LayoutParams settingsLp = new LinearLayout.LayoutParams(-1, dp(54));
        settingsLp.topMargin = dp(14);
        drawerPanel.addView(settings, settingsLp);

        TextView version = text("MASTER RESPONDE  •  v" + appVersion(), 10.5f, Color.rgb(42, 162, 72), false);
        version.setGravity(Gravity.CENTER);
        drawerPanel.addView(version, lp(-1, -2, 0, dp(14), 0, 0));

        menuOverlay.addView(drawerScroll, new FrameLayout.LayoutParams(drawerWidth, -1, Gravity.START));
        shell.addView(menuOverlay, new FrameLayout.LayoutParams(-1, -1));
    }

    /** Caixa com título (ícone + nome + traços decorativos) onde entram os itens do menu. */
    private LinearLayout drawerBox(String iconName, int iconColor, String title, int slashColor) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(8), dp(4), dp(8), dp(8));
        box.setBackground(gradientBorder(
                new int[]{CYAN, BLUE, Color.rgb(0, 142, 45)},
                GradientDrawable.Orientation.TL_BR,
                radii(20, 20, 20, 20), Color.rgb(2, 12, 6), Color.BLACK, 1));

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(dp(4), dp(6), dp(4), dp(8));
        head.addView(icon(iconName, iconColor), new LinearLayout.LayoutParams(dp(24), dp(24)));
        TextView t = text(title, 14, Color.WHITE, true);
        t.setPadding(dp(10), 0, 0, 0);
        t.setMaxLines(1);
        autoFit(t, 10, 14);
        head.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        head.addView(icon("slashes", slashColor), new LinearLayout.LayoutParams(dp(26), dp(20)));
        box.addView(head, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(12);
        drawerPanel.addView(box, lp);
        return box;
    }

    private void drawerShortcut(LinearLayout parent, String iconName, int accent, String label, boolean stv, Runnable action) {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER);
        tile.setPadding(dp(3), dp(6), dp(3), dp(6));
        tile.setBackground(gradientBorder(
                new int[]{accent, accent},
                GradientDrawable.Orientation.TL_BR,
                radii(16, 16, 16, 16), tint(accent, 0.18f), Color.BLACK, 2));
        glow(tile, accent);

        tile.addView(icon(iconName, accent), new LinearLayout.LayoutParams(dp(34), dp(34)));

        TextView caption;
        if (stv) {
            SpannableString s = new SpannableString("STV+");
            s.setSpan(new ForegroundColorSpan(ORANGE), 3, 4, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            caption = text("", 15, Color.WHITE, true);
            caption.setText(s);
        } else {
            caption = text(label, 11, Color.WHITE, true);
        }
        caption.setGravity(Gravity.CENTER);
        caption.setPadding(0, dp(4), 0, 0);
        tile.addView(caption);

        tile.setOnClickListener(v -> {
            closeMenu();
            action.run();
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, 1f);
        lp.setMargins(dp(3), 0, dp(3), 0);
        parent.addView(tile, lp);
    }

    /** Atalho do menu lateral com a logo real da marca (STV+, MasterFlix). */
    private void drawerLogoShortcut(LinearLayout parent, int logoRes, int accent, String label, Runnable action) {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER);
        tile.setPadding(dp(3), dp(6), dp(3), dp(6));
        tile.setBackground(gradientBorder(
                new int[]{accent, accent},
                GradientDrawable.Orientation.TL_BR,
                radii(16, 16, 16, 16), tint(accent, 0.18f), Color.BLACK, 2));
        glow(tile, accent);
        tile.addView(logoImage(logoRes), new LinearLayout.LayoutParams(dp(80), dp(36)));
        TextView caption = text(label, 11, Color.WHITE, true);
        caption.setGravity(Gravity.CENTER);
        caption.setPadding(0, dp(4), 0, 0);
        tile.addView(caption);
        tile.setOnClickListener(v -> {
            closeMenu();
            action.run();
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, 1f);
        lp.setMargins(dp(3), 0, dp(3), 0);
        parent.addView(tile, lp);
    }

    /** Item do menu lateral com a logo/mascote da marca (GerenciaApp). */
    private void drawerLogoLink(LinearLayout parent, String label, int logoRes, Runnable action) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), 0, dp(10), 0);
        row.setBackground(gradientBorder(
                new int[]{Color.rgb(0, 223, 85), Color.rgb(0, 180, 55)},
                GradientDrawable.Orientation.LEFT_RIGHT,
                radii(13, 13, 13, 13), Color.rgb(2, 14, 7), Color.BLACK, 1));
        row.addView(logoImage(logoRes), new LinearLayout.LayoutParams(dp(26), dp(40)));
        TextView title = text(label, 14, Color.WHITE, true);
        title.setPadding(dp(10), 0, 0, 0);
        title.setMaxLines(1);
        title.setEllipsize(TextUtils.TruncateAt.END);
        row.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));
        row.addView(icon("chevron", Color.WHITE), new LinearLayout.LayoutParams(dp(18), dp(18)));
        row.setClickable(true);
        row.setFocusable(true);
        row.setOnClickListener(v -> {
            closeMenu();
            if (action != null) {
                action.run();
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(44));
        lp.setMargins(0, dp(2), 0, dp(4));
        parent.addView(row, lp);
    }

    private void drawerLink(LinearLayout parent, String label, String iconName, int iconColor, Runnable action) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), 0, dp(10), 0);
        row.setBackground(gradientBorder(
                new int[]{Color.rgb(0, 223, 85), Color.rgb(0, 180, 55)},
                GradientDrawable.Orientation.LEFT_RIGHT,
                radii(13, 13, 13, 13), Color.rgb(2, 14, 7), Color.BLACK, 1));
        row.addView(icon(iconName, iconColor), new LinearLayout.LayoutParams(dp(24), dp(24)));
        TextView title = text(label, 14, Color.WHITE, true);
        title.setPadding(dp(14), 0, 0, 0);
        title.setMaxLines(1);
        title.setEllipsize(TextUtils.TruncateAt.END);
        row.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));
        row.addView(icon("chevron", Color.WHITE), new LinearLayout.LayoutParams(dp(18), dp(18)));
        row.setClickable(true);
        row.setFocusable(true);
        row.setOnClickListener(v -> {
            closeMenu();
            if (action != null) {
                action.run();
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(44));
        lp.setMargins(0, dp(2), 0, dp(4));
        parent.addView(row, lp);
    }

    private String appVersion() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "";
        }
    }

    /** Pede confirmação antes de gerar um teste, para um toque acidental não disparar a automação. */
    private void confirmGenerateTest(String name, Class<?> target, boolean fromMenu) {
        new AlertDialog.Builder(this)
                .setTitle("Gerar teste " + name)
                .setMessage("Iniciar a geração automática de um teste agora?")
                .setPositiveButton("Gerar", (dialog, which) -> {
                    Intent intent = new Intent(this, target);
                    intent.putExtra("auto_generate_test", true);
                    if (fromMenu) {
                        launchFromMenu(intent);
                    } else {
                        startActivity(intent);
                    }
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void openMenu() {
        if (menuOverlay == null) {
            return;
        }

        menuOverlay.setVisibility(View.VISIBLE);
        menuOverlay.setAlpha(0f);
        drawerScroll.setTranslationX(-drawerWidth * 0.35f);
        menuOverlay.animate().alpha(1f).setDuration(170L).start();
        drawerScroll.animate().translationX(0f).setDuration(190L).start();
    }

    private void closeMenu() {
        if (menuOverlay == null || menuOverlay.getVisibility() != View.VISIBLE) {
            return;
        }

        drawerScroll.animate().translationX(-drawerWidth * 0.35f).setDuration(130L).start();
        menuOverlay.animate()
                .alpha(0f)
                .setDuration(130L)
                .withEndAction(() -> {
                    menuOverlay.setVisibility(View.GONE);
                    menuOverlay.setAlpha(1f);
                    drawerScroll.setTranslationX(0f);
                })
                .start();
    }

    // ------------------------------------------------------------------
    // Dashboard
    // ------------------------------------------------------------------

    private void buildDashboard() {
        content.removeAllViews();
        period = Math.max(0, Math.min(2, prefs.getInt("dash_period", PERIOD_TODAY)));

        // ---- Hero no modelo da prévia ----
        content.addView(buildHero(), lp(-1, dp(156), 0, 0, 0, dp(8)));

        // ---- Status do sistema (linhas da prévia) ----
        content.addView(sectionHeader("pulse", CYAN, "STATUS DO SISTEMA", ""),
                lp(-1, -2, dp(2), 0, dp(2), dp(2)));
        LinearLayout statusRow = new LinearLayout(this);
        statusRow.setOrientation(LinearLayout.VERTICAL);
        waChip = addStatusCard(statusRow, "whatsapp", GREEN, "WhatsApp Business", GREEN, this::openNotificationAccess);
        masterflixChip = addLogoStatusCard(statusRow, R.drawable.logo_masterflix, ORANGE, "MasterFlix",
                () -> startActivity(new Intent(this, MasterflixActivity.class)));
        stvChip = addLogoStatusCard(statusRow, R.drawable.logo_stv, GREEN, "STV+",
                () -> startActivity(new Intent(this, StvPlusActivity.class)));
        gerenciaChip = addLogoStatusCard(statusRow, R.drawable.logo_gerencia, Color.rgb(0, 170, 255), "GerenciaApp",
                () -> startActivity(new Intent(this, GerenciaAppActivity.class)));
        content.addView(statusRow, lp(-1, -2, 0, 0, 0, dp(8)));

        // ---- Atalhos rápidos 3x2 (prévia) ----
        content.addView(sectionHeader("rocket", CYAN, "ATALHOS RÁPIDOS", ""),
                lp(-1, -2, dp(2), 0, dp(2), dp(4)));
        LinearLayout quickRow = new LinearLayout(this);
        quickRow.setOrientation(LinearLayout.HORIZONTAL);
        addQuick(quickRow, "book", GREEN, "Regras",
                () -> startActivity(new Intent(this, RulesActivity.class)));
        addQuick(quickRow, "people", ORANGE, "Revendas",
                () -> startActivity(new Intent(this, ResellersActivity.class)));
        addQuick(quickRow, "msgtext", GREEN, "Mensagens",
                () -> startActivity(new Intent(this, MessageSettingsActivity.class)));
        content.addView(quickRow, lp(-1, dp(70), 0, 0, 0, dp(5)));
        LinearLayout quickRow2 = new LinearLayout(this);
        quickRow2.setOrientation(LinearLayout.HORIZONTAL);
        addQuick(quickRow2, "people", GREEN, "Grupos",
                () -> startActivity(new Intent(this, GroupsActivity.class)));
        addLogoQuick(quickRow2, R.drawable.logo_gerencia, GREEN, "GerenciaApp",
                () -> startActivity(new Intent(this, GerenciaAppActivity.class)));
        addQuick(quickRow2, "bars", ORANGE, "Relatórios",
                () -> startActivity(new Intent(this, AttendanceReportsActivity.class)));
        content.addView(quickRow2, lp(-1, dp(70), 0, 0, 0, dp(10)));

        // ---- Automação (BOT + 2º plano, preservados) ----
        content.addView(sectionHeader("robot", CYAN, "AUTOMAÇÃO", ""),
                lp(-1, -2, dp(2), 0, dp(2), dp(4)));
        LinearLayout autoRow = new LinearLayout(this);
        autoRow.setOrientation(LinearLayout.VERTICAL);
        botChip = addStatusCard(autoRow, "robot", CYAN, "BOT", GREEN, null);
        engineChip = addStatusCard(autoRow, "layers", YELLOW, "2º Plano", GREEN, this::openNotificationAccess);
        content.addView(autoRow, lp(-1, -2, 0, 0, 0, dp(12)));

        // ---- Atividade + desempenho ----
        LinearLayout activityRow = new LinearLayout(this);
        activityRow.setOrientation(LinearLayout.HORIZONTAL);

        LinearLayout activityBox = sectionBox();
        activityBox.addView(sectionHeader("bars", BLUE, "ATIVIDADE DO ATENDIMENTO", ""));
        activityBox.addView(buildPeriodTabs(), lp(-1, dp(24), 0, dp(6), 0, 0));
        LinearLayout metrics = new LinearLayout(this);
        metrics.setOrientation(LinearLayout.HORIZONTAL);
        tvReceived = addMetric(metrics, "chat", BLUE, "Recebidas", BLUE);
        tvSent = addMetric(metrics, "reply", GREEN, "Respondidas", GREEN);
        tvErrors = addMetric(metrics, "warning", RED, "Falhas", RED);
        activityBox.addView(metrics, lp(-1, dp(92), 0, dp(8), 0, 0));
        activityRow.addView(activityBox, new LinearLayout.LayoutParams(0, -1, 1.62f));

        LinearLayout perfBox = sectionBox();
        View perfHeader = sectionHeader("stopwatch", CYAN, "DESEMPENHO", "(HOJE)");
        tvRingSuffix = (TextView) ((LinearLayout) perfHeader).getChildAt(1);
        perfBox.addView(perfHeader);
        ring = new NeonRingView(this);
        perfBox.addView(ring, lp(-1, dp(128), 0, dp(6), 0, 0));
        LinearLayout.LayoutParams perfLp = new LinearLayout.LayoutParams(0, -1, 1f);
        perfLp.leftMargin = dp(8);
        activityRow.addView(perfBox, perfLp);

        content.addView(activityRow, lp(-1, -2, 0, 0, 0, dp(10)));

        // ---- Resumo + gráfico ----
        LinearLayout bottomRow = new LinearLayout(this);
        bottomRow.setOrientation(LinearLayout.HORIZONTAL);

        LinearLayout summaryBox = sectionBox();
        summaryBox.addView(sectionHeader("clipboard", CYAN, "RESUMO GERAL", ""));
        tvSumTotal = addSummaryRow(summaryBox, "chat", CYAN, "Total de atendimentos");
        tvSumToday = addSummaryRow(summaryBox, "person", GREEN, "Atendimentos hoje");
        tvSumTests = addSummaryRow(summaryBox, "key", GREEN, "Testes gerados");
        tvSumResellers = addSummaryRow(summaryBox, "people", GREEN, "Revendas cadastradas");
        bottomRow.addView(summaryBox, new LinearLayout.LayoutParams(0, -1, 1.1f));

        LinearLayout chartBox = sectionBox();
        chartBox.addView(sectionHeader("bars", CYAN, "USO DIÁRIO", "(ÚLTIMOS 7 DIAS)"));
        chart = new NeonBarChartView(this);
        chartBox.addView(chart, lp(-1, dp(150), 0, dp(8), 0, 0));
        LinearLayout.LayoutParams chartLp = new LinearLayout.LayoutParams(0, -1, 1f);
        chartLp.leftMargin = dp(8);
        bottomRow.addView(chartBox, chartLp);

        content.addView(bottomRow, lp(-1, -2, 0, 0, 0, 0));

        applyPeriodStyles();
    }

    /** Seletor Hoje / 7 dias / Total para o card de atividade. */
    private View buildPeriodTabs() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setBackground(roundedBackground(Color.rgb(1, 10, 5), Color.rgb(5, 91, 30), 12, 1));
        row.setPadding(dp(2), dp(2), dp(2), dp(2));
        String[] names = {"HOJE", "7 DIAS", "TOTAL"};
        for (int i = 0; i < 3; i++) {
            final int index = i;
            TextView tab = text(names[i], 10, Color.rgb(170, 205, 178), true);
            tab.setGravity(Gravity.CENTER);
            tab.setMaxLines(1);
            tab.setOnClickListener(v -> {
                period = index;
                prefs.edit().putInt("dash_period", index).apply();
                applyPeriodStyles();
                refreshData();
            });
            periodTabs[i] = tab;
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, -1, 1f);
            tlp.setMargins(dp(1), 0, dp(1), 0);
            row.addView(tab, tlp);
        }
        return row;
    }

    private void applyPeriodStyles() {
        for (int i = 0; i < 3; i++) {
            TextView tab = periodTabs[i];
            if (tab == null) {
                continue;
            }
            boolean on = i == period;
            tab.setTextColor(on ? Color.WHITE : Color.rgb(170, 205, 178));
            tab.setBackground(on ? roundedBackground(tint(BLUE, 0.55f), BLUE, 10, 1) : null);
        }
        if (tvRingSuffix != null) {
            String[] names = {"DESEMPENHO (HOJE)", "DESEMPENHO (7 DIAS)", "DESEMPENHO (TOTAL)"};
            SpannableString t = new SpannableString(names[period]);
            t.setSpan(new ForegroundColorSpan(Color.rgb(175, 205, 183)), 10, t.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            tvRingSuffix.setText(t);
        }
    }

    /** Lê os contadores permanentes e atualiza números, anel e gráfico no lugar. */
    private void refreshData() {
        if (tvReceived == null) {
            return;
        }

        EventLog.Stats stats = EventLog.stats(this);
        long now = System.currentTimeMillis();

        int[] today = stats.day(now);
        int[] week = new int[4];
        int[] daily = new int[7];
        for (int ago = 0; ago < 7; ago++) {
            int[] d = stats.day(daysAgo(now, ago));
            for (int k = 0; k < 4; k++) {
                week[k] += d[k];
            }
            daily[6 - ago] = d[0];
        }
        int[] shown = period == PERIOD_TODAY ? today : (period == PERIOD_WEEK ? week : stats.total);

        tvReceived.setText(String.valueOf(shown[0]));
        tvSent.setText(String.valueOf(shown[1]));
        tvErrors.setText(String.valueOf(shown[2]));

        int rate = shown[0] <= 0 ? 0 : Math.min(100, Math.round(shown[1] * 100f / shown[0]));
        ring.setPercent(rate);

        tvSumTotal.setText(String.valueOf(stats.total[0]));
        tvSumToday.setText(String.valueOf(today[0]));
        tvSumTests.setText(String.valueOf(stats.total[3]));
        tvSumResellers.setText(String.valueOf(countResellers()));

        chart.setData(daily, lastSevenDayLabels());

        if (bellDot != null) {
            bellDot.setVisibility(today[2] > 0 ? View.VISIBLE : View.GONE);
        }
    }

    private long daysAgo(long now, int ago) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(now);
        c.add(Calendar.DAY_OF_YEAR, -ago);
        return c.getTimeInMillis();
    }

    private View buildHero() {
        FrameLayout panel = new FrameLayout(this);
        panel.setBackground(gradientBorder(
                new int[]{GREEN, Color.rgb(0, 120, 45), ORANGE},
                GradientDrawable.Orientation.LEFT_RIGHT,
                radii(24, 24, 24, 24), Color.rgb(2, 14, 7), Color.BLACK, 1));
        panel.setClipChildren(true);

        // Robô Master Play correto: preto/prata, olhos verde neon, trono dourado
        ImageView mascot = new ImageView(this);
        mascot.setImageResource(R.drawable.master_play_hero);
        mascot.setScaleType(ImageView.ScaleType.FIT_CENTER);
        panel.addView(mascot, new FrameLayout.LayoutParams(dp(180), -1, Gravity.START | Gravity.CENTER_VERTICAL));

        // Menu (topo esquerdo) e sino (topo direito), como na prévia
        FrameLayout menuBtn = new FrameLayout(this);
        menuBtn.setBackground(NeonUi.circle(this, Color.argb(190, 0, 0, 0), NeonUi.NEON_DEEP));
        menuBtn.addView(icon("menu", NeonUi.NEON),
                new FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER));
        menuBtn.setContentDescription("Abrir menu");
        menuBtn.setOnClickListener(v -> openMenu());
        FrameLayout.LayoutParams menuLp = new FrameLayout.LayoutParams(dp(42), dp(42), Gravity.TOP | Gravity.START);
        menuLp.setMargins(dp(8), dp(8), 0, 0);
        panel.addView(menuBtn, menuLp);

        FrameLayout bell = new FrameLayout(this);
        bell.setBackground(NeonUi.circle(this, Color.argb(190, 0, 0, 0), NeonUi.NEON_DEEP));
        bell.addView(icon("bell", Color.WHITE),
                new FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER));
        bellDot = new View(this);
        GradientDrawable dotBg = new GradientDrawable();
        dotBg.setShape(GradientDrawable.OVAL);
        dotBg.setColor(GREEN);
        bellDot.setBackground(dotBg);
        bellDot.setVisibility(View.GONE);
        FrameLayout.LayoutParams dotLp = new FrameLayout.LayoutParams(dp(10), dp(10), Gravity.TOP | Gravity.END);
        dotLp.topMargin = dp(7);
        dotLp.rightMargin = dp(8);
        bell.addView(bellDot, dotLp);
        bell.setContentDescription("Histórico de eventos");
        bell.setOnClickListener(v -> startActivity(new Intent(this, EventHistoryActivity.class)));
        FrameLayout.LayoutParams bellLp = new FrameLayout.LayoutParams(dp(44), dp(44), Gravity.TOP | Gravity.END);
        bellLp.setMargins(0, dp(8), dp(8), 0);
        panel.addView(bell, bellLp);

        // Marca grande à direita: coroa + MASTER prata / RESPONDE verde neon
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setGravity(Gravity.CENTER_VERTICAL);
        texts.addView(icon("crown", NeonUi.GOLD), lp(dp(30), dp(20), dp(46), 0, 0, 0));
        TextView master = text("MASTER", 30, Color.WHITE, true);
        master.setTypeface(Typeface.create("sans-serif-black", Typeface.ITALIC));
        master.setMaxLines(1);
        autoFit(master, 18, 30);
        texts.addView(master, lp(-1, -2, 0, dp(1), 0, 0));
        TextView responde = text("RESPONDE", 27, GREEN, true);
        responde.setTypeface(Typeface.create("sans-serif-black", Typeface.ITALIC));
        responde.setMaxLines(1);
        autoFit(responde, 16, 27);
        texts.addView(responde, lp(-1, -2, 0, 0, 0, dp(4)));
        View underline = new View(this);
        underline.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{GREEN, Color.argb(0, 0, 230, 125)}));
        texts.addView(underline, lp(-1, dp(3), 0, 0, dp(8), dp(8)));

        boolean enabled = prefs.getBoolean("bot_enabled", false);
        LinearLayout botRow = new LinearLayout(this);
        botRow.setOrientation(LinearLayout.HORIZONTAL);
        botRow.setGravity(Gravity.CENTER_VERTICAL);
        dashboardBotBadge = text(enabled ? "● BOT ATIVO" : "● BOT PAUSADO", 11, enabled ? GREEN : ORANGE, true);
        dashboardBotBadge.setGravity(Gravity.CENTER);
        dashboardBotBadge.setMaxLines(1);
        autoFit(dashboardBotBadge, 8, 11);
        dashboardBotBadge.setPadding(dp(12), dp(6), dp(12), dp(6));
        dashboardBotBadge.setBackground(roundedBackground(Color.argb(120, 0, 40, 18), enabled ? GREEN : ORANGE, 16, 1));
        botRow.addView(dashboardBotBadge, new LinearLayout.LayoutParams(0, -2, 1f));

        botToggle = new NeonToggleView(this);
        botToggle.setCheckedSilently(enabled);
        botToggle.setOnChangeListener(checked -> {
            prefs.edit().putBoolean("bot_enabled", checked).apply();
            if (checked) {
                BackgroundRuntime.requestListenerRebind(this);
            }
            refreshStatus();
            Toast.makeText(this, checked ? "Bot ativado." : "Bot desativado.", Toast.LENGTH_SHORT).show();
        });
        LinearLayout.LayoutParams swLp = new LinearLayout.LayoutParams(dp(56), dp(30));
        swLp.leftMargin = dp(8);
        botRow.addView(botToggle, swLp);
        texts.addView(botRow, lp(-1, -2, 0, 0, dp(6), 0));

        FrameLayout.LayoutParams textsLp = new FrameLayout.LayoutParams(-1, -1);
        textsLp.leftMargin = dp(174);
        textsLp.rightMargin = dp(10);
        textsLp.topMargin = dp(24);
        textsLp.bottomMargin = dp(8);
        panel.addView(texts, textsLp);
        return panel;
    }

    private LinearLayout sectionBox() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(10), dp(10), dp(10), dp(10));
        box.setBackground(NeonUi.glass(this, 22, NeonUi.NEON_DEEP, NeonUi.NEON));
        return box;
    }

    private View sectionHeader(String iconName, int iconColor, String title, String suffix) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        View bar = new View(this);
        GradientDrawable barBg = new GradientDrawable();
        barBg.setColor(GREEN);
        barBg.setCornerRadius(dp(2));
        bar.setBackground(barBg);
        row.addView(bar, new LinearLayout.LayoutParams(dp(4), dp(16)));
        TextView t = text(title, 12.5f, Color.WHITE, true);
        t.setLetterSpacing(0.05f);
        if (!suffix.isEmpty()) {
            SpannableString sp = new SpannableString(title + " " + suffix);
            sp.setSpan(new ForegroundColorSpan(Color.rgb(150, 175, 160)), title.length(), sp.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            t.setText(sp);
        }
        t.setPadding(dp(8), 0, dp(8), 0);
        t.setMaxLines(1);
        autoFit(t, 8, 13);
        row.addView(t, new LinearLayout.LayoutParams(-2, -2));
        View line = new View(this);
        line.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{Color.rgb(0, 140, 60), Color.argb(0, 0, 140, 60)}));
        row.addView(line, new LinearLayout.LayoutParams(0, dp(1), 1f));
        return row;
    }

    /** Linha de status no modelo da prévia: ícone circular, nome e pílula de estado. */
    private Chip addStatusCard(LinearLayout parent, String iconName, int iconColor, String name, int border, Runnable click) {
        return addStatusCardCore(parent, NeonUi.iconTile(this, iconName, iconColor), 40, name, click);
    }

    /** Linha de status com a logo real da marca (MasterFlix, STV+, GerenciaApp). */
    private Chip addLogoStatusCard(LinearLayout parent, int logoRes, int accent, String name, Runnable click) {
        FrameLayout tile = new FrameLayout(this);
        tile.setBackground(roundedBackground(Color.rgb(2, 14, 7),
                Color.argb(190, Color.red(accent), Color.green(accent), Color.blue(accent)), 12, 1));
        ImageView logo = logoImage(logoRes);
        tile.addView(logo, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
        return addStatusCardCore(parent, tile, 68, name, click);
    }

    /** Logo da marca sem fundo, ajustada dentro da caixa sem cortar. */
    private ImageView logoImage(int logoRes) {
        ImageView logo = new ImageView(this);
        logo.setImageResource(logoRes);
        logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        logo.setPadding(dp(3), dp(3), dp(3), dp(3));
        logo.setAdjustViewBounds(true);
        return logo;
    }

    private Chip addStatusCardCore(LinearLayout parent, View tile, int tileWidthDp, String name, Runnable click) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(10), dp(5), dp(8), dp(5));
        card.setBackground(NeonUi.glass(this, 20, NeonUi.NEON_DEEP, NeonUi.NEON));
        glow(card, GREEN);

        card.addView(tile, new LinearLayout.LayoutParams(dp(tileWidthDp), dp(40)));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(10), 0, dp(6), 0);
        TextView label = text(name, 15f, Color.WHITE, true);
        label.setMaxLines(1);
        autoFit(label, 11, 16);
        col.addView(label, new LinearLayout.LayoutParams(-1, -2));
        TextView sub = text("● ...", 11f, Color.rgb(170, 200, 180), false);
        sub.setMaxLines(1);
        autoFit(sub, 8, 12);
        col.addView(sub, new LinearLayout.LayoutParams(-1, -2));
        card.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));

        LinearLayout pill = new LinearLayout(this);
        pill.setOrientation(LinearLayout.HORIZONTAL);
        pill.setGravity(Gravity.CENTER);
        pill.setPadding(dp(9), dp(5), dp(9), dp(5));
        pill.setBackground(roundedBackground(Color.rgb(2, 30, 15), NeonUi.NEON_DEEP, 14, 1));
        View dot = new View(this);
        pill.addView(icon("check", GREEN), new LinearLayout.LayoutParams(dp(15), dp(15)));
        TextView state = text("...", 11.5f, GREEN, true);
        state.setMaxLines(1);
        autoFit(state, 8, 12);
        state.setPadding(dp(3), 0, 0, 0);
        pill.addView(state, new LinearLayout.LayoutParams(-2, -2));
        pill.addView(dot, new LinearLayout.LayoutParams(dp(1), dp(1)));
        card.addView(pill, new LinearLayout.LayoutParams(-2, -2));

        card.addView(icon("chevron", NeonUi.NEON_DEEP),
                new LinearLayout.LayoutParams(dp(20), dp(20)));

        if (click != null) {
            card.setClickable(true);
            card.setFocusable(true);
            card.setOnClickListener(v -> click.run());
        }

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(52));
        lp.setMargins(0, dp(3), 0, dp(3));
        parent.addView(card, lp);
        return new Chip(state, sub, dot, pill);
    }

    private TextView addMetric(LinearLayout parent, String iconName, int iconColor, String label, int accent) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setPadding(dp(3), dp(6), dp(3), dp(6));
        box.setBackground(gradientBorder(
                new int[]{accent, tint(accent, 0.5f)},
                GradientDrawable.Orientation.TL_BR,
                radii(14, 14, 14, 14), tint(accent, 0.16f), Color.BLACK, 2));
        box.addView(icon(iconName, iconColor), new LinearLayout.LayoutParams(dp(24), dp(24)));
        TextView l = text(label, 10.5f, Color.WHITE, false);
        l.setGravity(Gravity.CENTER);
        l.setMaxLines(1);
        autoFit(l, 7, 11);
        box.addView(l, lp(-1, -2, 0, dp(2), 0, 0));
        TextView v = text("0", 24, accent, true);
        v.setTypeface(Typeface.create("sans-serif-black", Typeface.NORMAL));
        v.setGravity(Gravity.CENTER);
        v.setMaxLines(1);
        autoFit(v, 14, 26);
        box.addView(v, new LinearLayout.LayoutParams(-1, 0, 1f));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, 1f);
        lp.setMargins(dp(2), 0, dp(2), 0);
        parent.addView(box, lp);
        return v;
    }

    private void addQuick(LinearLayout parent, String iconName, int accent, String label, Runnable action) {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER);
        tile.setPadding(dp(2), dp(6), dp(2), dp(6));
        tile.setBackground(NeonUi.glass(this, 20, NeonUi.NEON_DEEP, NeonUi.NEON));
        glow(tile, GREEN);
        tile.addView(NeonUi.iconTile(this, iconName, accent),
                new LinearLayout.LayoutParams(dp(34), dp(34)));
        TextView caption = text(label, 11.5f, Color.WHITE, true);
        caption.setGravity(Gravity.CENTER);
        caption.setMaxLines(1);
        autoFit(caption, 8, 12);
        tile.addView(caption, lp(-1, -2, 0, dp(4), 0, 0));
        tile.setClickable(true);
        tile.setFocusable(true);
        tile.setOnClickListener(v -> action.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, 1f);
        lp.setMargins(dp(3), 0, dp(3), 0);
        parent.addView(tile, lp);
    }

    /** Atalho rápido com a logo real da marca no lugar do ícone genérico. */
    private void addLogoQuick(LinearLayout parent, int logoRes, int accent, String label, Runnable action) {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER);
        tile.setPadding(dp(2), dp(5), dp(2), dp(5));
        tile.setBackground(NeonUi.glass(this, 20, NeonUi.NEON_DEEP, NeonUi.NEON));
        glow(tile, GREEN);
        tile.addView(logoImage(logoRes), new LinearLayout.LayoutParams(dp(72), dp(34)));
        TextView caption = text(label, 11.5f, Color.WHITE, true);
        caption.setGravity(Gravity.CENTER);
        caption.setMaxLines(1);
        autoFit(caption, 8, 12);
        tile.addView(caption, lp(-1, -2, 0, dp(3), 0, 0));
        tile.setClickable(true);
        tile.setFocusable(true);
        tile.setOnClickListener(v -> action.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, 1f);
        lp.setMargins(dp(3), 0, dp(3), 0);
        parent.addView(tile, lp);
    }

    private TextView addSummaryRow(LinearLayout parent, String iconName, int iconColor, String label) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(8), 0, dp(8), 0);
        row.setBackground(roundedBackground(Color.rgb(2, 14, 7), Color.rgb(7, 100, 35), 10, 1));
        row.addView(icon(iconName, iconColor), new LinearLayout.LayoutParams(dp(16), dp(16)));
        TextView l = text(label, 11, Color.WHITE, false);
        l.setPadding(dp(8), 0, dp(4), 0);
        l.setMaxLines(1);
        autoFit(l, 7, 11);
        row.addView(l, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView v = text("0", 13, Color.WHITE, true);
        v.setMaxLines(1);
        row.addView(v);
        parent.addView(row, lp(-1, dp(35), 0, dp(6), 0, 0));
        return v;
    }

    private void buildBottomNavigation(LinearLayout root) {
        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setGravity(Gravity.CENTER);
        nav.setPadding(dp(4), dp(5), dp(4), dp(5));
        nav.setBackground(gradientBorder(
                new int[]{GREEN, Color.rgb(0, 120, 45), ORANGE},
                GradientDrawable.Orientation.LEFT_RIGHT,
                radii(36, 36, 36, 36), Color.rgb(2, 14, 7), Color.BLACK, 1));
        glow(nav, GREEN);
        addNavItem(nav, "home", "Dashboard", true, null);
        addNavItem(nav, "robot", "Atendimentos", false, () -> startActivity(new Intent(this, ConversationInboxActivity.class)));
        addNavItem(nav, "layers", "Módulos", false, this::openMenu);
        addNavItem(nav, "people", "Revendas", false, () -> startActivity(new Intent(this, ResellersActivity.class)));
        addNavItem(nav, "bars", "Relatórios", false, () -> startActivity(new Intent(this, MonitoringActivity.class)));
        addNavItem(nav, "gear", "Configurações", false, () -> startActivity(new Intent(this, AppSettingsActivity.class)));
        navWrapper = new FrameLayout(this);
        navWrapper.setPadding(dp(12), dp(4), dp(12), dp(10));
        navWrapper.addView(nav, new FrameLayout.LayoutParams(-1, dp(70)));
        root.addView(navWrapper, new LinearLayout.LayoutParams(-1, -2));
    }

    private void addNavItem(LinearLayout parent, String iconName, String label, boolean selected, Runnable action) {
        LinearLayout item = new LinearLayout(this);
        item.setOrientation(LinearLayout.VERTICAL);
        item.setGravity(Gravity.CENTER);
        item.setPadding(dp(1), dp(3), dp(1), dp(3));
        int color = selected ? Color.rgb(2, 26, 12) : NeonUi.TEXT_DIM;
        if (selected) {
            item.setBackground(NeonUi.pillPrimary(this));
            glow(item, GREEN);
        }
        item.addView(icon(iconName, color), new LinearLayout.LayoutParams(dp(24), dp(24)));
        TextView caption = text(label, 9.5f, selected ? Color.rgb(2, 26, 12) : NeonUi.TEXT_DIM, selected);
        caption.setGravity(Gravity.CENTER);
        caption.setMaxLines(1);
        autoFit(caption, 6, 10);
        item.addView(caption, lp(-1, -2, 0, dp(2), 0, 0));
        item.setClickable(true);
        item.setOnClickListener(v -> {
            if (action != null) {
                action.run();
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, 1f);
        lp.setMargins(dp(1), 0, dp(1), 0);
        parent.addView(item, lp);
    }

    // ------------------------------------------------------------------
    // Status
    // ------------------------------------------------------------------

    private void refreshStatus() {
        boolean enabled = prefs.getBoolean("bot_enabled", false);
        boolean access = hasNotificationAccess();
        boolean connected = prefs.getBoolean(BackgroundRuntime.KEY_LISTENER_CONNECTED, false);

        if (botChip != null) {
            botChip.set(enabled ? "Ativo" : "Pausado", enabled ? "● Respondendo" : "● Pausado", enabled ? GREEN : GREY);
        }

        if (botToggle != null && botToggle.isChecked() != enabled) {
            botToggle.setCheckedSilently(enabled);
        }

        if (dashboardBotBadge != null) {
            dashboardBotBadge.setText(enabled ? "● BOT ATIVO" : "● BOT PAUSADO");
            dashboardBotBadge.setTextColor(enabled ? GREEN : ORANGE);
            dashboardBotBadge.setBackground(roundedBackground(Color.argb(120, 0, 40, 18), enabled ? GREEN : ORANGE, 16, 1));
        }

        if (waChip != null) {
            boolean installed = isPackageInstalled("com.whatsapp.w4b");
            if (!installed) {
                waChip.set("Offline", "● Não instalado", ORANGE);
            } else if (!access) {
                waChip.set("Offline", "● Sem permissão", ORANGE);
            } else if (connected) {
                waChip.set("Online", "● Conectado", GREEN);
            } else {
                waChip.set("Offline", "● Reconectando", ORANGE);
                long nowMs = System.currentTimeMillis();
                if (nowMs - lastRebindAt > 30000L) {
                    lastRebindAt = nowMs;
                    BackgroundRuntime.requestListenerRebind(this);
                }
            }
        }

        if (stvChip != null) {
            SharedPreferences stvPrefs = getSharedPreferences("master_responde_stv", MODE_PRIVATE);
            boolean credentials = stvPrefs.getBoolean("stvplus_credentials_saved",
                    stvPrefs.getBoolean("credentials_saved", false));
            boolean activeSession = stvPrefs.getBoolean("stvplus_session_active", false);

            if (StvPlusBackgroundAutomation.isRunning()) {
                stvChip.set("Teste", "● Gerando teste", CYAN);
            } else if (activeSession) {
                stvChip.set("Ativa", "● Sessão ativa", GREEN);
            } else if (credentials) {
                stvChip.set("Salvo", "● Login salvo", ORANGE);
            } else {
                stvChip.set("Atenção", "● Login necessário", ORANGE);
            }
        }

        if (engineChip != null) {
            if (!enabled) {
                engineChip.set("Pausado", "● Desligado", GREY);
            } else if (!access) {
                engineChip.set("Offline", "● Sem permissão", ORANGE);
            } else if (connected) {
                engineChip.set("Ativo", "● Em segundo plano", GREEN);
            } else {
                engineChip.set("Offline", "● Reconectando", ORANGE);
            }
        }

        if (gerenciaChip != null) {
            boolean saved = getSharedPreferences("master_responde_gerencia", MODE_PRIVATE)
                    .getBoolean("credentials_saved", false);
            if (saved) {
                gerenciaChip.set("Salvo", "● Login salvo", ORANGE);
            } else {
                gerenciaChip.set("Painel", "● Toque para abrir", CYAN);
            }
        }

        if (masterflixChip != null) {
            boolean active = prefs.getBoolean("masterflix_session_active", false);
            boolean credentials = prefs.getBoolean("masterflix_credentials_saved", false);

            if (active) {
                masterflixChip.set("Ativa", "● Sessão ativa", GREEN);
            } else if (credentials) {
                masterflixChip.set("Salvo", "● Login salvo", ORANGE);
            } else {
                masterflixChip.set("Atenção", "● Login necessário", ORANGE);
            }
        }
    }

    private boolean hasNotificationAccess() {
        return BackgroundRuntime.hasNotificationAccess(this);
    }

    private boolean isPackageInstalled(String packageName) {
        try {
            getPackageManager().getPackageInfo(packageName, 0);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private void openNotificationAccess() {
        try {
            startActivity(new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"));
        } catch (Exception e) {
            Toast.makeText(this, "Abra Configurações > Acesso às notificações.", Toast.LENGTH_LONG).show();
        }
    }

    private void launchFromMenu(Intent intent) {
        if (intent == null) {
            return;
        }

        prefs.edit().putBoolean("return_to_menu_after_child", true).apply();
        startActivity(intent);
    }

    // ------------------------------------------------------------------
    // Dados auxiliares
    // ------------------------------------------------------------------

    private int countResellers() {
        Set<String> keys = new HashSet<>();
        try {
            for (String key : prefs.getAll().keySet()) {
                if (key.startsWith("reseller_submit_time_")) {
                    keys.add(key.substring("reseller_submit_time_".length()));
                }
            }
            SharedPreferences stvPrefs = getSharedPreferences("master_responde_stv", MODE_PRIVATE);
            for (String key : stvPrefs.getAll().keySet()) {
                if (key.startsWith("stv_reseller_submit_time_")) {
                    keys.add(key.substring("stv_reseller_submit_time_".length()));
                }
            }
        } catch (Exception ignored) {
        }
        return keys.size();
    }

    private long startOfDay(long time) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(time);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    private String[] lastSevenDayLabels() {
        String[] names = {"Dom", "Seg", "Ter", "Qua", "Qui", "Sex", "Sáb"};
        String[] out = new String[7];
        Calendar c = Calendar.getInstance();
        c.add(Calendar.DAY_OF_YEAR, -6);
        for (int i = 0; i < 7; i++) {
            out[i] = names[c.get(Calendar.DAY_OF_WEEK) - 1];
            c.add(Calendar.DAY_OF_YEAR, 1);
        }
        return out;
    }

    // ------------------------------------------------------------------
    // Helpers visuais
    // ------------------------------------------------------------------

    private NeonIconView icon(String name, int color) {
        return new NeonIconView(this, name, color);
    }

    private TextView text(String value, float size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setIncludeFontPadding(false);
        if (bold) {
            t.setTypeface(null, Typeface.BOLD);
        }
        return t;
    }

    /** "MASTER RESPONDE" com RESPONDE em verde neon, fonte pesada. */
    private TextView brandTitle(float size, boolean compact) {
        SpannableString s = new SpannableString("MASTER RESPONDE");
        s.setSpan(new ForegroundColorSpan(GREEN), 7, s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        TextView t = text("", size, Color.WHITE, true);
        t.setText(s);
        t.setTypeface(Typeface.create("sans-serif-black", Typeface.NORMAL));
        return t;
    }

    private void autoFit(TextView t, int minSp, int maxSp) {
        t.setAutoSizeTextTypeUniformWithConfiguration(minSp, maxSp, 1, TypedValue.COMPLEX_UNIT_SP);
    }

    private LinearLayout.LayoutParams lp(int w, int h, int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.setMargins(l, t, r, b);
        return p;
    }

    private float[] radii(int tl, int tr, int br, int bl) {
        return new float[]{dp(tl), dp(tl), dp(tr), dp(tr), dp(br), dp(br), dp(bl), dp(bl)};
    }

    /** Fundo com borda em degradê: camada externa colorida + miolo escuro inset. */
    private Drawable gradientBorder(int[] border, GradientDrawable.Orientation orientation,
                                    float[] radiiPx, int fillTop, int fillBottom, int widthDp) {
        int[] colors = border.length >= 2 ? border : new int[]{border[0], border[0]};
        GradientDrawable outer = new GradientDrawable(orientation, colors);
        outer.setCornerRadii(radiiPx);

        float[] innerRadii = new float[8];
        float w = dp(widthDp);
        for (int i = 0; i < 8; i++) {
            innerRadii[i] = Math.max(0f, radiiPx[i] - w);
        }
        GradientDrawable inner = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{fillTop, fillBottom});
        inner.setCornerRadii(innerRadii);

        LayerDrawable layers = new LayerDrawable(new Drawable[]{outer, inner});
        int inset = dp(widthDp);
        layers.setLayerInset(1, inset, inset, inset, inset);
        return layers;
    }

    private GradientDrawable roundedBackground(int fill, int stroke, int radiusDp, int strokeDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(dp(radiusDp));
        d.setStroke(dp(strokeDp), stroke);
        return d;
    }

    /** Mistura a cor com o fundo escuro (0 = fundo, 1 = cor pura). */
    private int tint(int color, float amount) {
        int r = Math.round(Color.red(color) * amount + 4 * (1f - amount));
        int g = Math.round(Color.green(color) * amount + 12 * (1f - amount));
        int b = Math.round(Color.blue(color) * amount + 28 * (1f - amount));
        return Color.rgb(r, g, b);
    }

    private void glow(View v, int color) {
        if (Build.VERSION.SDK_INT >= 28) {
            v.setElevation(dp(4));
            v.setOutlineSpotShadowColor(color);
            v.setOutlineAmbientShadowColor(color);
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
