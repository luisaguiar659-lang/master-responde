package com.masterresponde.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.net.Uri;
import android.net.http.SslError;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.webkit.CookieManager;
import android.webkit.SslErrorHandler;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Painel GerenciaApp (IBO New) dentro do aplicativo.
 *
 * Abre https://gerenciaapp.top/login em WebView com sessão persistente
 * (cookies) e login salvo criptografado pelo SecureStore já usado no app.
 * Nenhuma credencial fica em texto puro nem sai do aparelho.
 */
public class GerenciaAppActivity extends Activity {

    static final String LOGIN_URL = "https://gerenciaapp.top/login";
    private static final String HOST = "gerenciaapp.top";
    private static final String PREFS = "master_responde_gerencia";
    private static final String KEY_USER = "gerencia_user";
    private static final String KEY_PASS = "gerencia_pass";
    private static final int FILE_CHOOSER_REQUEST = 7411;
    private static final int MAX_LOGIN_ATTEMPTS = 3;

    private WebView webView;
    private ProgressBar progress;
    private TextView status;
    private SharedPreferences prefs;
    private ValueCallback<Uri[]> fileCallback;
    private String lastLoginUrl = "";
    private int loginAttempts = 0;
    private final Handler ui = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        buildScreen();
        webView.loadUrl(LOGIN_URL);
    }

    private void buildScreen() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundResource(R.drawable.app_background);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(10), dp(14), dp(10), dp(14));
        header.setBackgroundResource(R.drawable.header_bg);

        Button back = headerButton("←");
        back.setTextSize(24);
        back.setOnClickListener(v -> finish());
        header.addView(back, new LinearLayout.LayoutParams(dp(52), dp(52)));

        FrameLayout robotRing = new FrameLayout(this);
        robotRing.setBackground(NeonUi.circle(this, Color.rgb(8, 26, 14), NeonUi.GOLD));
        ImageView robot = new ImageView(this);
        robot.setImageResource(R.drawable.mascot_head);
        robot.setScaleType(ImageView.ScaleType.FIT_CENTER);
        robotRing.addView(robot, new FrameLayout.LayoutParams(dp(50), dp(50), Gravity.CENTER));
        LinearLayout.LayoutParams ringLp = new LinearLayout.LayoutParams(dp(60), dp(60));
        ringLp.leftMargin = dp(4);
        ringLp.rightMargin = dp(10);
        header.addView(robotRing, ringLp);

        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        titles.addView(NeonUi.brandTitle(this, 12));
        titles.addView(text("GERENCIAAPP", 20, Color.WHITE, true));
        titles.addView(text("Painel IBO New • ativação e M3U",
                12, Color.rgb(150, 170, 158), false));
        header.addView(titles, new LinearLayout.LayoutParams(0, -2, 1f));

        Button savedLogin = headerButton("LOGIN\nSALVO");
        savedLogin.setTextSize(10);
        savedLogin.setOnClickListener(v -> showSavedLoginDialog());
        header.addView(savedLogin, new LinearLayout.LayoutParams(dp(76), dp(52)));

        Button reload = headerButton("↻");
        reload.setTextSize(22);
        reload.setContentDescription("Recarregar painel");
        reload.setOnClickListener(v -> {
            loginAttempts = 0;
            webView.reload();
        });
        header.addView(reload, new LinearLayout.LayoutParams(dp(52), dp(52)));

        root.addView(header);

        status = text("", 12, NeonUi.TEXT_SOFT, false);
        status.setPadding(dp(16), dp(10), dp(16), dp(10));
        status.setBackground(NeonUi.glass(this, 18));
        LinearLayout.LayoutParams statusLp = new LinearLayout.LayoutParams(-1, -2);
        statusLp.setMargins(dp(12), dp(10), dp(12), dp(4));
        root.addView(status, statusLp);

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setVisibility(View.GONE);
        root.addView(progress, new LinearLayout.LayoutParams(-1, dp(4)));

        webView = new WebView(this);
        configureWebView();
        FrameLayout webFrame = new FrameLayout(this);
        webFrame.setBackground(NeonUi.glass(this, 20));
        webFrame.setPadding(dp(3), dp(3), dp(3), dp(3));
        webFrame.addView(webView, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout.LayoutParams webLp = new LinearLayout.LayoutParams(-1, 0, 1f);
        webLp.setMargins(dp(10), dp(8), dp(10), dp(12));
        root.addView(webFrame, webLp);

        setContentView(root);
        NeonUi.watch(root);
        updateStatus(hasSavedLogin()
                ? "Login salvo. Abrindo o painel…"
                : "Toque em LOGIN SALVO para guardar seu acesso com segurança.");
    }

    private void configureWebView() {
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(true);
        settings.setBuiltInZoomControls(true);
        settings.setDisplayZoomControls(false);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setSafeBrowsingEnabled(true);

        CookieManager cookies = CookieManager.getInstance();
        cookies.setAcceptCookie(true);
        cookies.setAcceptThirdPartyCookies(webView, true);

        webView.setDownloadListener((url, userAgent, contentDisposition, mimeType, length) -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
            } catch (Exception ignored) {
                Toast.makeText(this, "Não consegui abrir o download.",
                        Toast.LENGTH_SHORT).show();
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                progress.setProgress(newProgress);
                progress.setVisibility(newProgress >= 100 ? View.GONE : View.VISIBLE);
            }

            @Override
            public boolean onShowFileChooser(WebView view,
                                             ValueCallback<Uri[]> callback,
                                             FileChooserParams params) {
                if (fileCallback != null) fileCallback.onReceiveValue(null);
                fileCallback = callback;
                try {
                    startActivityForResult(params.createIntent(), FILE_CHOOSER_REQUEST);
                    return true;
                } catch (Exception e) {
                    fileCallback = null;
                    return false;
                }
            }
        });

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view,
                                                    WebResourceRequest request) {
                Uri uri = request.getUrl();
                if (isPanelUrl(uri)) return false;
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, uri));
                } catch (Exception ignored) {
                }
                return true;
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                CookieManager.getInstance().flush();
                if (isLoginUrl(url)) {
                    if (!url.equals(lastLoginUrl)) {
                        lastLoginUrl = url;
                        loginAttempts = 0;
                    }
                    trySavedLogin();
                } else {
                    lastLoginUrl = "";
                    loginAttempts = 0;
                    if (isPanelUrl(Uri.parse(url))) {
                        updateStatus("Painel aberto. Sessão mantida neste aparelho.");
                    }
                }
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request,
                                        WebResourceError error) {
                super.onReceivedError(view, request, error);
                if (request.isForMainFrame()) {
                    updateStatus("Não consegui carregar o painel. "
                            + "Confira a internet e toque em recarregar.");
                }
            }

            @Override
            public void onReceivedSslError(WebView view, SslErrorHandler handler,
                                           SslError error) {
                handler.cancel();
                updateStatus("Conexão segura recusada pelo painel. "
                        + "Nenhum dado foi enviado.");
                Toast.makeText(GerenciaAppActivity.this,
                        "Erro de certificado no painel.", Toast.LENGTH_LONG).show();
            }
        });
    }

    private boolean isPanelUrl(Uri uri) {
        if (uri == null || !"https".equalsIgnoreCase(uri.getScheme())) return false;
        String host = uri.getHost();
        return host != null && (HOST.equals(host) || host.endsWith("." + HOST));
    }

    private boolean isLoginUrl(String url) {
        if (url == null) return false;
        Uri uri = Uri.parse(url);
        String path = uri.getPath();
        return isPanelUrl(uri) && path != null && path.contains("login");
    }

    private boolean hasSavedLogin() {
        SecureStore store = new SecureStore(this);
        return !store.get(KEY_USER).isEmpty() && !store.get(KEY_PASS).isEmpty();
    }

    private void trySavedLogin() {
        if (!prefs.getBoolean("auto_login", true)) {
            updateStatus(hasSavedLogin()
                    ? "Login salvo. Entrada automática desligada."
                    : "Toque em LOGIN SALVO para guardar seu acesso com segurança.");
            return;
        }
        if (loginAttempts >= MAX_LOGIN_ATTEMPTS) return;

        SecureStore store = new SecureStore(this);
        String user = store.get(KEY_USER);
        String pass = store.get(KEY_PASS);
        if (user.isEmpty() || pass.isEmpty()) {
            updateStatus("Faça login no painel ou toque em LOGIN SALVO "
                    + "para guardar seu acesso.");
            return;
        }

        loginAttempts++;
        ui.postDelayed(() -> {
            if (webView == null || !isLoginUrl(webView.getUrl())) return;
            GerenciaAppLoginAssist.fillAndSubmitIfSafe(webView, user, pass, result -> {
                if ("submitted".equals(result)) {
                    updateStatus("Login salvo enviado. Abrindo o painel…");
                } else if ("verification_required".equals(result)) {
                    updateStatus("Login preenchido. Resolva a verificação na tela "
                            + "para continuar.");
                } else if ("filled".equals(result)) {
                    updateStatus("Login preenchido. Toque em entrar para continuar.");
                } else if ("fields_missing".equals(result)
                        && loginAttempts < MAX_LOGIN_ATTEMPTS) {
                    ui.postDelayed(this::trySavedLogin, 1000L);
                } else if ("error".equals(result)) {
                    updateStatus("Não consegui preencher o login salvo. "
                            + "Entre manualmente nesta vez.");
                }
            });
        }, 700L);
    }

    private void showSavedLoginDialog() {
        SecureStore store = new SecureStore(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(8), dp(20), dp(4));

        TextView note = text("O acesso fica criptografado neste aparelho "
                        + "e só é usado para preencher o login do GerenciaApp.",
                13, Color.rgb(90, 110, 98), false);
        box.addView(note);

        EditText userField = new EditText(this);
        userField.setHint("Usuário ou e-mail");
        userField.setSingleLine(true);
        userField.setText(store.get(KEY_USER));
        box.addView(userField);

        EditText passField = new EditText(this);
        passField.setHint("Senha");
        passField.setSingleLine(true);
        passField.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        passField.setText(store.get(KEY_PASS));
        box.addView(passField);

        CheckBox autoLogin = new CheckBox(this);
        autoLogin.setText("Entrar automaticamente ao abrir o painel");
        autoLogin.setChecked(prefs.getBoolean("auto_login", true));
        box.addView(autoLogin);

        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle("Login salvo — GerenciaApp")
                .setView(box)
                .setNegativeButton("CANCELAR", null)
                .setPositiveButton("SALVAR", (dialog, which) -> {
                    String user = userField.getText().toString().trim();
                    String pass = passField.getText().toString();
                    if (user.isEmpty() || pass.isEmpty()) {
                        Toast.makeText(this, "Informe usuário e senha.",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }
                    try {
                        store.put(KEY_USER, user);
                        store.put(KEY_PASS, pass);
                        prefs.edit()
                                .putBoolean("credentials_saved", true)
                                .putBoolean("auto_login", autoLogin.isChecked())
                                .apply();
                        Toast.makeText(this, "Login do GerenciaApp salvo.",
                                Toast.LENGTH_SHORT).show();
                        loginAttempts = 0;
                        webView.loadUrl(LOGIN_URL);
                    } catch (Exception e) {
                        Toast.makeText(this, "Não consegui salvar o login.",
                                Toast.LENGTH_LONG).show();
                    }
                });

        if (hasSavedLogin()) {
            builder.setNeutralButton("APAGAR LOGIN", (dialog, which) -> {
                store.remove(KEY_USER);
                store.remove(KEY_PASS);
                prefs.edit().putBoolean("credentials_saved", false).apply();
                CookieManager.getInstance().removeAllCookies(null);
                CookieManager.getInstance().flush();
                Toast.makeText(this, "Login salvo apagado.", Toast.LENGTH_SHORT).show();
                updateStatus("Login salvo apagado.");
                webView.loadUrl(LOGIN_URL);
            });
        }

        builder.show();
    }

    private void updateStatus(String message) {
        if (status != null) status.setText(message);
    }

    private Button headerButton(String label) {
        Button button = new Button(this);
        button.setText(label);
        button.setTextColor(Color.WHITE);
        button.setBackgroundColor(Color.TRANSPARENT);
        return button;
    }

    private TextView text(String value, float size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(view.getTypeface(), android.graphics.Typeface.BOLD);
        return view;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == FILE_CHOOSER_REQUEST && fileCallback != null) {
            Uri[] result = WebChromeClient.FileChooserParams.parseResult(resultCode, data);
            fileCallback.onReceiveValue(result);
            fileCallback = null;
        }
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onPause() {
        CookieManager.getInstance().flush();
        if (webView != null) webView.onPause();
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (webView != null) webView.onResume();
    }

    @Override
    protected void onDestroy() {
        ui.removeCallbacksAndMessages(null);
        if (webView != null) {
            webView.stopLoading();
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }
}
