package com.masterresponde.app;

import android.app.Notification;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.webkit.CookieManager;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import org.json.JSONObject;

import java.text.Normalizer;
import java.util.Locale;

public class MasterflixBackgroundAutomation {

    private static final String TEST_PRODUCT =
            "MASTERFLIX TESTE COMPLETO 1H";

    private static final Object LOCK =
            new Object();

    private static MasterflixBackgroundAutomation current;

    private final Context context;
    private final Notification whatsappNotification;
    private final SharedPreferences prefs;
    private final Handler handler =
            new Handler(Looper.getMainLooper());

    private WebView webView;

    private boolean finished = false;
    private boolean dashboardSeen = false;
    private int productAttempts = 0;

    private MasterflixBackgroundAutomation(
            Context context,
            Notification notification,
            SharedPreferences prefs
    ) {
        this.context =
                context.getApplicationContext();

        this.whatsappNotification =
                notification;

        this.prefs =
                prefs;
    }

    public static boolean isRunning() {
        synchronized (LOCK) {
            return current != null && !current.finished;
        }
    }

    public static boolean start(
            Context context,
            Notification notification,
            SharedPreferences prefs
    ) {
        synchronized (LOCK) {
            if (current != null
                    && !current.finished) {
                return false;
            }

            current =
                    new MasterflixBackgroundAutomation(
                            context,
                            notification,
                            prefs
                    );

            current.handler.post(
                    current::createAndStart
            );

            return true;
        }
    }

    private void createAndStart() {
        try {
            updateStatus(
                    "Teste: iniciando MASTERFLIX em segundo plano"
            );

            webView =
                    new WebView(context);

            WebSettings settings =
                    webView.getSettings();

            settings.setJavaScriptEnabled(true);
            settings.setDomStorageEnabled(true);
            settings.setDatabaseEnabled(true);
            settings.setLoadsImagesAutomatically(true);
            settings.setUseWideViewPort(true);
            settings.setLoadWithOverviewMode(true);

            CookieManager cookieManager =
                    CookieManager.getInstance();

            cookieManager.setAcceptCookie(true);

            if (android.os.Build.VERSION.SDK_INT >= 21) {
                cookieManager.setAcceptThirdPartyCookies(
                        webView,
                        true
                );
            }

            PanelCapture.giveSize(context, webView);

            webView.setWebViewClient(
                    new WebViewClient() {

                        @Override
                        public void onPageFinished(
                                WebView view,
                                String url
                        ) {
                            super.onPageFinished(
                                    view,
                                    url
                            );

                            handleLocation();
                        }

                        @Override
                        public void doUpdateVisitedHistory(
                                WebView view,
                                String url,
                                boolean isReload
                        ) {
                            super.doUpdateVisitedHistory(
                                    view,
                                    url,
                                    isReload
                            );

                            handleLocation();
                        }
                    }
            );

            webView.loadUrl(
                    SigmaPanelConfig.dashboardUrl(context)
            );

            // Segurança contra fluxo preso para sempre.
            handler.postDelayed(
                    () -> {
                        if (!finished
                                && !dashboardSeen) {
                            inspectForSessionTimeout();
                        }
                    },
                    12000L
            );

        } catch (Throwable e) {
            fail(
                    "Não foi possível iniciar o MASTERFLIX em segundo plano."
            );
        }
    }

    private void handleLocation() {
        if (finished
                || webView == null) {
            return;
        }

        webView.evaluateJavascript(
                "(function(){try{return location.href||'';}catch(e){return '';}})();",
                value -> {
                    String url =
                            decodeJavascriptString(
                                    value
                            );

                    if (finished) return;

                    if (url.contains("#/dashboard")) {
                        dashboardSeen =
                                true;

                        prefs.edit()
                                .putBoolean(
                                        "masterflix_session_active",
                                        true
                                )
                                .apply();

                        updateStatus(
                                "Teste: sessão MASTERFLIX ativa"
                        );

                        if (productAttempts == 0) {
                            handler.postDelayed(
                                    this::findAndClickProduct,
                                    1200L
                            );
                        }

                    } else if (url.contains("#/sign-in")) {

                        prefs.edit()
                                .putBoolean(
                                        "masterflix_session_active",
                                        false
                                )
                                .apply();

                        // Dá tempo para eventual redirecionamento automático.
                        handler.postDelayed(
                                () -> confirmStillOnLogin(),
                                1800L
                        );
                    }
                }
        );
    }

    private void confirmStillOnLogin() {
        if (finished
                || dashboardSeen
                || webView == null) {
            return;
        }

        webView.evaluateJavascript(
                "(function(){try{return location.href||'';}catch(e){return '';}})();",
                value -> {
                    String url =
                            decodeJavascriptString(
                                    value
                            );

                    if (!finished
                            && !dashboardSeen
                            && url.contains("#/sign-in")) {

                        fail(
                                "Sessão MASTERFLIX expirada. Abra o MASTER RESPONDE e faça o login/verificação."
                        );
                    }
                }
        );
    }

    private void inspectForSessionTimeout() {
        if (finished
                || dashboardSeen) {
            return;
        }

        if (webView == null) {
            fail(
                    "MASTERFLIX não iniciou em segundo plano."
            );
            return;
        }

        webView.evaluateJavascript(
                "(function(){try{return location.href||'';}catch(e){return '';}})();",
                value -> {
                    String url =
                            decodeJavascriptString(
                                    value
                            );

                    if (url.contains("#/sign-in")) {
                        fail(
                                "Sessão MASTERFLIX expirada. Abra o MASTER RESPONDE e faça o login/verificação."
                        );
                    } else if (!dashboardSeen) {
                        fail(
                                "MASTERFLIX não carregou o dashboard em segundo plano."
                        );
                    }
                }
        );
    }

    private void findAndClickProduct() {
        if (finished
                || webView == null) {
            return;
        }

        productAttempts++;
        PanelCapture.install(webView);

        String wanted =
                JSONObject.quote(
                        TEST_PRODUCT
                );

        String script =
                "(function(){" +
                        "function n(v){" +
                        "return (v||'').replace(/\\s+/g,' ').trim().toUpperCase();" +
                        "}" +
                        "var target=n(" + wanted + ");" +
                        "function compact(v){return n(v).replace(/[^A-Z0-9]/g,'');}" +
                        "function wantedProduct(v){" +
                        "var t=n(v),c=compact(v);" +
                        "if(t.indexOf(target)!==-1)return true;" +
                        "var hasTest=t.indexOf('TESTE')!==-1;" +
                        "var hasComplete=t.indexOf('COMPLETO')!==-1;" +
                        "var hasOneHour=c.indexOf('1H')!==-1||c.indexOf('1HORA')!==-1||c.indexOf('60MIN')!==-1;" +
                        "return hasTest&&hasComplete&&hasOneHour;" +
                        "}" +
                        "var all=document.querySelectorAll('body *');" +
                        "var best=null;" +
                        "var bestLen=999999;" +

                        "for(var i=0;i<all.length;i++){" +
                        "var el=all[i];" +
                        "var text=n(el.innerText||el.textContent);" +

                        "if(wantedProduct(text)&&text.length<bestLen){" +
                        "best=el;" +
                        "bestLen=text.length;" +
                        "}" +
                        "}" +

                        "if(!best){" +
                        "scrollAll();" +
                        "return 'not_found';" +
                        "}" +

                        "try{" +
                        "best.scrollIntoView({behavior:'auto',block:'center'});" +
                        "}catch(e){}" +

                        "var clickable=best.closest(" +
                        "'button,a,[role=button],[tabindex],li'" +
                        ")||best;" +

                        "try{" +
                        "clickable.click();" +
                        "return 'clicked';" +
                        "}catch(e){" +
                        "try{" +
                        "best.dispatchEvent(new MouseEvent(" +
                        "'click',{bubbles:true,cancelable:true,view:window}" +
                        "));" +
                        "return 'clicked';" +
                        "}catch(e2){" +
                        "return 'error';" +
                        "}" +
                        "}" +

                        "function scrollAll(){" +
                        "try{window.scrollBy(0,700);}catch(e){}" +
                        "var nodes=document.querySelectorAll('body *');" +
                        "for(var j=0;j<nodes.length;j++){" +
                        "var x=nodes[j];" +
                        "try{" +
                        "if(x.scrollHeight>x.clientHeight+40){" +
                        "x.scrollTop=Math.min(" +
                        "x.scrollHeight," +
                        "x.scrollTop+Math.max(400,x.clientHeight*0.8)" +
                        ");" +
                        "}" +
                        "}catch(e){}" +
                        "}" +
                        "}" +
                        "})();";

        webView.evaluateJavascript(
                script,
                value -> {
                    String result =
                            decodeJavascriptString(
                                    value
                            );

                    if ("clicked".equals(result)) {
                        updateStatus(
                                "Teste: produto localizado e acionado"
                        );

                        handler.postDelayed(
                                this::capture,
                                900L
                        );

                        return;
                    }

                    if (productAttempts < 35) {
                        updateStatus(
                                "Teste: procurando produto no MASTERFLIX"
                        );

                        handler.postDelayed(
                                this::findAndClickProduct,
                                550L
                        );

                    } else {
                        fail(
                                "Não encontrei MASTERFLIX TESTE COMPLETO 1H no painel."
                        );
                    }
                }
        );
    }

    private void capture() {
        if (finished || webView == null) return;
        updateStatus("Teste: aguardando o teste e o botão COPIAR");
        PanelCapture.start(webView, handler, new PanelCapture.Callback() {
            @Override
            public void onCaptured(String text) {
                success(text);
            }

            @Override
            public void onFailed(String diagnostic) {
                if (finished) return;
                EventLog.add(context, "FALHA", "MasterFlix", "Diagnóstico do painel", diagnostic);
                fail("Não consegui capturar o conteúdo completo do teste.");
            }
        });
    }

    private boolean isValidGeneratedTest(
            String value
    ) {
        if (value == null
                || value.trim().isEmpty()) {
            return false;
        }

        String normalized =
                normalizeText(value);

        boolean hasUrl =
                normalized.contains("http://")
                        || normalized.contains("https://");

        boolean hasUser =
                normalized.contains("usuario")
                        || normalized.contains("username=")
                        || normalized.contains("user:");

        boolean hasPass =
                normalized.contains("senha")
                        || normalized.contains("password=")
                        || normalized.contains("pass:");

        boolean hasLogin =
                hasUser || normalized.contains("username") || normalized.contains("login:");

        boolean hasSecret =
                hasPass || normalized.contains("password");

        return hasUrl && hasLogin && hasSecret;
    }

    private void success(
            String fullContent
    ) {
        if (finished) return;

        finished =
                true;

        boolean sent =
                WhatsAppReply.send(
                        context,
                        whatsappNotification,
                        fullContent
                );

        if (sent) FollowUpReminder.schedule(context, whatsappNotification);

        EventLog.add(
                context,
                sent ? "RESPOSTA ENVIADA" : "FALHA",
                "MasterFlix",
                "Geração de teste concluída",
                sent ? "TESTE ENVIADO" : "FALHA NO ENVIO"
        );

        prefs.edit()
                .putString(
                        "last_test_status",
                        sent
                                ? "Teste gerado em segundo plano e enviado"
                                : "Teste gerado em segundo plano, mas envio falhou"
                )
                .putLong(
                        "last_test_success_time",
                        System.currentTimeMillis()
                )
                .apply();

        TestTaskBridge.complete();

        // Finaliza também o pending persistido. Sem isso, o
        // NotificationAccessService entende que o teste ainda está pendente
        // e reinicia o motor após o cleanup, gerando testes em sequência.
        BackgroundRuntime.clearTestPending(prefs);

        cleanup();
    }

    private void fail(
            String reason
    ) {
        if (finished) return;

        finished =
                true;

        EventLog.add(
                context,
                "FALHA",
                "MasterFlix",
                "Geração de teste interrompida",
                reason
        );

        prefs.edit()
                .putString(
                        "last_test_status",
                        "Teste: " + reason
                )
                .apply();

        MessageSettings.send(
                context,
                whatsappNotification,
                prefs,
                MessageSettings.MSG_MASTERFLIX_BACKGROUND_FAIL,
                MessageSettings.DEFAULT_MASTERFLIX_BACKGROUND_FAIL
        );

        TestTaskBridge.complete();

        // Finaliza também o pending persistido. Sem isso, o
        // NotificationAccessService entende que o teste ainda está pendente
        // e reinicia o motor após o cleanup, gerando testes em sequência.
        BackgroundRuntime.clearTestPending(prefs);

        cleanup();
    }

    private void cleanup() {
        handler.post(
                () -> {
                    try {
                        if (webView != null) {
                            webView.stopLoading();
                            webView.loadUrl(
                                    "about:blank"
                            );

                            webView.destroy();
                            webView =
                                    null;
                        }

                    } catch (Throwable ignored) {
                    }

                    synchronized (LOCK) {
                        if (current == this) {
                            current = null;
                        }
                    }
                    TestAutomationQueue.onMasterflixFinished();
                }
        );
    }

    private void updateStatus(
            String value
    ) {
        prefs.edit()
                .putString(
                        "last_test_status",
                        value
                )
                .apply();
    }

    private String decodeJavascriptString(
            String value
    ) {
        if (value == null
                || "null".equals(value)) {
            return "";
        }

        try {
            Object decoded =
                    new org.json.JSONTokener(
                            value
                    ).nextValue();

            return decoded == null
                    ? ""
                    : decoded.toString();

        } catch (Exception e) {
            return "";
        }
    }

    private String normalizeText(
            String value
    ) {
        if (value == null) return "";

        return Normalizer
                .normalize(
                        value,
                        Normalizer.Form.NFD
                )
                .replaceAll("\\p{M}", "")
                .toLowerCase(
                        Locale.ROOT
                );
    }
}
