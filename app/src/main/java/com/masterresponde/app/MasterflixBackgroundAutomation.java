package com.masterresponde.app;

import android.app.Notification;
import android.content.Context;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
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
    private int copyAttempts = 0;
    private int captureAttempts = 0;

    private volatile String capturedCopyText = "";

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

            webView.addJavascriptInterface(
                    new Bridge(),
                    "MasterRespondeBridge"
            );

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
        if (finished || webView == null) return;

        productAttempts++;
        updateStatus("Teste: procurando a modalidade configurada no MASTERFLIX");

        // Reutiliza o mesmo seletor do fluxo manual do MasterflixActivity.
        // Assim, o teste escolhido respeita a configuração "Teste preferido".
        String script = SigmaTestSelector.buildClickScript(context);
        webView.evaluateJavascript(script, value -> {
            String result = decodeJavascriptString(value);
            if ("clicked".equals(result)) {
                updateStatus("Teste: modalidade localizada; aguardando geração");
                capturedCopyText = "";
                installCopyHook();
                handler.postDelayed(this::findAndClickCopy, 900L);
                return;
            }

            if (productAttempts < 35) {
                handler.postDelayed(this::findAndClickProduct, 650L);
            } else {
                fail("Não consegui acionar a modalidade de teste configurada no painel MASTERFLIX.");
            }
        });
    }

    private void installCopyHook() {
        if (finished
                || webView == null) {
            return;
        }

        String script =
                "(function(){" +
                        "try{" +
                        "if(window.__mrCopyHook){return 'ok';}" +
                        "window.__mrCopyHook=true;" +

                        "if(navigator.clipboard" +
                        "&&navigator.clipboard.writeText){" +

                        "var original=" +
                        "navigator.clipboard.writeText.bind(navigator.clipboard);" +

                        "navigator.clipboard.writeText=function(text){" +
                        "try{" +
                        "window.MasterRespondeBridge.copiedText(" +
                        "String(text||'')" +
                        ");" +
                        "}catch(e){}" +

                        "try{" +
                        "return original(text);" +
                        "}catch(e){" +
                        "return Promise.resolve();" +
                        "}" +
                        "};" +
                        "}" +

                        "document.addEventListener(" +
                        "'copy'," +
                        "function(ev){" +
                        "try{" +
                        "var txt='';" +

                        "if(ev.clipboardData){" +
                        "txt=ev.clipboardData.getData('text/plain')||'';" +
                        "}" +

                        "if(!txt&&window.getSelection){" +
                        "txt=String(window.getSelection()||'');" +
                        "}" +

                        "if(txt){" +
                        "window.MasterRespondeBridge.copiedText(txt);" +
                        "}" +
                        "}catch(e){}" +
                        "}," +
                        "true" +
                        ");" +

                        "return 'ok';" +
                        "}catch(e){" +
                        "return 'error';" +
                        "}" +
                        "})();";

        webView.evaluateJavascript(
                script,
                null
        );
    }

    private void findAndClickCopy() {
        if (finished || webView == null) return;

        copyAttempts++;
        installCopyHook();

        String script =
                "(function(){" +
                "function n(v){return (v||'').replace(/\\s+/g,' ').trim().toUpperCase();}" +
                "var all=document.querySelectorAll('body *');var best=null;var bestLen=999999;" +
                "for(var i=0;i<all.length;i++){" +
                "var el=all[i];var text=n(el.innerText||el.textContent);" +
                "if((el.offsetWidth||el.offsetHeight||el.getClientRects().length)" +
                "&&(text==='COPIAR'||text==='COPIAR E FECHAR')&&text.length<bestLen){" +
                "best=el;bestLen=text.length;}" +
                "}" +
                "if(best){" +
                "try{best.scrollIntoView({behavior:'auto',block:'center',inline:'nearest'});}catch(e){}" +
                "var clickable=best.closest('button,a,[role=button],[tabindex]')||best;" +
                "return 'found';" +
                "}" +
                "var nodes=document.querySelectorAll('body *');" +
                "for(var j=0;j<nodes.length;j++){var x=nodes[j];try{" +
                "var st=getComputedStyle(x);var oy=st.overflowY;" +
                "if(x.scrollHeight>x.clientHeight+40&&(oy==='auto'||oy==='scroll'||oy==='overlay')){" +
                "x.scrollTop=Math.min(x.scrollHeight,x.scrollTop+Math.max(350,Math.floor(x.clientHeight*0.8)));}" +
                "}catch(e){}}" +
                "try{window.scrollBy(0,Math.max(500,window.innerHeight*0.8));}catch(e){}" +
                "return 'scrolled';})();";

        webView.evaluateJavascript(script, value -> {
            String result = decodeJavascriptString(value);
            if ("found".equals(result)) {
                String clickScript =
                        "(function(){" +
                        "function n(v){return (v||'').replace(/\\s+/g,' ').trim().toUpperCase();}" +
                        "var all=document.querySelectorAll('body *');var best=null;var bestLen=999999;" +
                        "for(var i=0;i<all.length;i++){var el=all[i];var t=n(el.innerText||el.textContent);" +
                        "if((el.offsetWidth||el.offsetHeight||el.getClientRects().length)" +
                        "&&(t==='COPIAR'||t==='COPIAR E FECHAR')&&t.length<bestLen){best=el;bestLen=t.length;}}" +
                        "if(!best)return 'not_found';" +
                        "try{best.scrollIntoView({behavior:'auto',block:'center'});}catch(e){}" +
                        "var target=best.closest('button,a,[role=button],[tabindex]')||best;" +
                        "try{target.click();return 'clicked';}catch(e){" +
                        "try{best.dispatchEvent(new MouseEvent('click',{bubbles:true,cancelable:true,view:window}));return 'clicked';}" +
                        "catch(e2){return 'error';}}" +
                        "})();";
                capturedCopyText = "";
                webView.evaluateJavascript(clickScript, clickValue -> {
                    String clickResult = decodeJavascriptString(clickValue);
                    if ("clicked".equals(clickResult)) {
                        updateStatus("Teste: COPIAR acionado; capturando dados do teste");
                        captureAttempts = 0;
                        handler.postDelayed(this::waitForCapturedText, 450L);
                    } else if (copyAttempts < 70) {
                        handler.postDelayed(this::findAndClickCopy, 450L);
                    } else {
                        extractDetailsFromDom();
                    }
                });
                return;
            }

            if (copyAttempts < 70) {
                updateStatus("Teste: procurando o botão COPIAR no resultado");
                handler.postDelayed(this::findAndClickCopy, 450L);
            } else {
                extractDetailsFromDom();
            }
        });
    }

    private void waitForCapturedText() {
        if (finished) return;

        captureAttempts++;
        String value = capturedCopyText == null ? "" : capturedCopyText.trim();

        // Alguns painéis escrevem no clipboard nativo sem chamar
        // navigator.clipboard.writeText dentro do WebView.
        if (value.isEmpty()) value = readClipboardText();

        if (isValidGeneratedTest(value)) {
            success(value);
            return;
        }

        // Não aborta ao capturar um toast/texto intermediário.
        // Aguarda o conteúdo final, como faz o fluxo manual do Masterflix.
        if (captureAttempts < 18) {
            handler.postDelayed(this::waitForCapturedText, 350L);
        } else {
            extractDetailsFromDom();
        }
    }

    private String readClipboardText() {
        try {
            ClipboardManager manager = (ClipboardManager)
                    context.getSystemService(Context.CLIPBOARD_SERVICE);
            if (manager == null || !manager.hasPrimaryClip()) return "";

            ClipData clip = manager.getPrimaryClip();
            if (clip == null || clip.getItemCount() == 0) return "";

            CharSequence text = clip.getItemAt(0).coerceToText(context);
            return text == null ? "" : text.toString().trim();
        } catch (Exception ignored) {
            return "";
        }
    }

    private void extractDetailsFromDom() {
        if (finished
                || webView == null) {
            return;
        }

        updateStatus(
                "Teste: lendo Detalhes do Cliente"
        );

        String script =
                "(function(){" +
                        "var all=document.querySelectorAll('body *');" +
                        "var best='';" +

                        "for(var i=0;i<all.length;i++){" +
                        "var text=(all[i].innerText||all[i].textContent||'').trim();" +
                        "if(!text)continue;" +

                        "var low=text.toLowerCase();" +

                        "var hasM3u=" +
                        "low.indexOf('m3u')!==-1" +
                        "||low.indexOf('get.php')!==-1;" +

                        "var hasUser=" +
                        "low.indexOf('usuario')!==-1" +
                        "||low.indexOf('usuário')!==-1" +
                        "||low.indexOf('username=')!==-1;" +

                        "var hasPass=" +
                        "low.indexOf('senha')!==-1" +
                        "||low.indexOf('password=')!==-1;" +

                        "if(hasM3u&&hasUser&&hasPass){" +
                        "if(!best||text.length<best.length){" +
                        "best=text;" +
                        "}" +
                        "}" +
                        "}" +

                        "return best;" +
                        "})();";

        webView.evaluateJavascript(
                script,
                value -> {
                    String text =
                            decodeJavascriptString(
                                    value
                            ).trim();

                    if (!text.isEmpty()
                            && isValidGeneratedTest(text)) {

                        success(text);

                    } else {
                        fail(
                                "Não consegui capturar o conteúdo completo do teste."
                        );
                    }
                }
        );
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

        boolean hasM3u =
                normalized.contains("m3u")
                        || normalized.contains("get.php");

        return hasUrl
                && hasUser
                && hasPass
                && hasM3u;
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
                            webView.removeJavascriptInterface(
                                    "MasterRespondeBridge"
                            );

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

    public class Bridge {

        @JavascriptInterface
        public void copiedText(
                String value
        ) {
            if (value == null) return;

            String text =
                    value.trim();

            if (!text.isEmpty()) {
                capturedCopyText =
                        text;
            }
        }
    }
}
