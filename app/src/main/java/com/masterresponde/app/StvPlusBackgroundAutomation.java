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

/** Automação STV+ isolada; não utiliza estado nem classes de automação MasterFlix. */
public final class StvPlusBackgroundAutomation {
    private static final Object LOCK = new Object();
    private static StvPlusBackgroundAutomation active;
    private final Context context;
    private final Notification notification;
    private final SharedPreferences prefs;
    private final String mode;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private WebView web;
    private boolean finished;
    private boolean dashboard;
    private int attempts;

    private StvPlusBackgroundAutomation(Context c, Notification n, SharedPreferences p, String m) {
        context=c.getApplicationContext(); notification=n; prefs=p; mode="adult".equals(m)?"adult":"standard";
    }
    public static boolean isRunning(){ synchronized(LOCK){return active!=null&&!active.finished;} }
    public static boolean start(Context c, Notification n, SharedPreferences p, String m){
        synchronized(LOCK){if(isRunning())return false;active=new StvPlusBackgroundAutomation(c,n,p,m);active.handler.post(active::begin);return true;}
    }
    private void begin(){
        try{
            status("STV+: abrindo painel");
            web=new WebView(context);
            WebSettings s=web.getSettings();
            s.setJavaScriptEnabled(true);
            s.setDomStorageEnabled(true);
            s.setDatabaseEnabled(true);
            s.setLoadsImagesAutomatically(true);
            s.setUseWideViewPort(true);
            s.setLoadWithOverviewMode(true);
            CookieManager cookies=CookieManager.getInstance();
            cookies.setAcceptCookie(true);
            if(android.os.Build.VERSION.SDK_INT>=21) cookies.setAcceptThirdPartyCookies(web,true);
            PanelCapture.giveSize(context,web);
            web.setWebViewClient(new WebViewClient(){
                @Override public void onPageFinished(WebView v,String u){super.onPageFinished(v,u);inspectPage();}
                @Override public void doUpdateVisitedHistory(WebView v,String u,boolean reload){super.doUpdateVisitedHistory(v,u,reload);inspectPage();}
            });
            web.loadUrl(StvPanelConfig.dashboardUrl(context));
            handler.postDelayed(()->{if(!finished&&!dashboard)fail("Não foi possível confirmar o acesso ao painel STV+. Verifique a conexão, o login e a verificação de segurança.");},30000L);
        }catch(Throwable e){fail("Não foi possível abrir o painel STV+.");}
    }
    private void inspectPage(){
        if(finished||web==null)return;
        web.evaluateJavascript("(function(){return location.href||'';})();",v->{
            String u=decode(v);
            if(u.contains("#/dashboard")){dashboard=true;status("STV+: painel aberto; selecionando modalidade");if(attempts==0)handler.postDelayed(this::selectMode,900L);}
            else if(u.contains("#/sign-in"))fillLogin();
        });
    }
    private void fillLogin(){
        String user=JSONObject.quote(StvPanelConfig.getUser(context)),pass=JSONObject.quote(StvPanelConfig.getPass(context));
        String js="(function(){var p=document.querySelector('input[type=password]'),u=document.querySelector('input[type=email],input[autocomplete=username],input[type=text]');if(!p)return 'no-form';var s=Object.getOwnPropertyDescriptor(HTMLInputElement.prototype,'value').set;if(u&&!u.value){s.call(u,"+user+");u.dispatchEvent(new Event('input',{bubbles:true}));}if(!p.value){s.call(p,"+pass+");p.dispatchEvent(new Event('input',{bubbles:true}));}return 'filled';})();";
        web.evaluateJavascript(js,v->status("STV+: credenciais preenchidas quando o formulário foi identificado. Conclua manualmente qualquer desafio de segurança."));
    }
    private void selectMode(){
        if(finished||web==null)return;attempts++;
        PanelCapture.install(web);
        String wanted=mode.equals("adult")?"TESTE + ADULTO":"TESTE SEM ADULTO";
        String q=JSONObject.quote(wanted);
        String js="(function(){function n(s){return(s||'').normalize('NFD').replace(/[\\u0300-\\u036f]/g,'').toUpperCase().replace(/\\s+/g,' ').trim();}var t=n("+q+"),a=Array.from(document.querySelectorAll('body *')).filter(e=>e.offsetWidth||e.offsetHeight||e.getClientRects().length).map(e=>({e,t:n(e.innerText||e.textContent||'')})).filter(x=>x.t===t||x.t.startsWith(t)).sort((x,y)=>x.t.length-y.t.length);if(!a.length){window.scrollBy(0,550);return 'missing';}var e=a[0].e.closest('button,a,[role=button],label,[tabindex]')||a[0].e;e.scrollIntoView({block:'center'});e.click();return 'clicked';})();";
        web.evaluateJavascript(js,v->{if("clicked".equals(decode(v)))handler.postDelayed(this::capture,1200L);else if(attempts<22)handler.postDelayed(this::selectMode,650L);else fail("A modalidade "+wanted+" não foi encontrada no painel.");});
    }
    private void capture(){
        if(finished||web==null)return;
        status("STV+: aguardando o teste e o botão COPIAR");
        PanelCapture.start(web,handler,new PanelCapture.Callback(){
            @Override public void onCaptured(String text){sendResult(text);}
            @Override public void onFailed(String diagnostic){
                if(finished)return;
                EventLog.add(context,"FALHA","STV+","Diagnóstico do painel",diagnostic);
                fail("Não consegui capturar o teste gerado.");
            }
        });
    }
    private void sendResult(String result){
        if(finished)return;
        if(!isValidGeneratedTest(result)){
            fail("O painel não disponibilizou um teste completo.");
            return;
        }
        finished=true;
        boolean sent=MessageSettings.send(
                context, notification, prefs,
                MessageSettings.MSG_STV_TEST_SUCCESS,
                MessageSettings.DEFAULT_STV_TEST_SUCCESS,
                MessageSettings.variables("RESULTADO", result));
        if (sent) FollowUpReminder.schedule(context, notification);
        EventLog.add(context, sent ? "RESPOSTA ENVIADA" : "FALHA", "STV+",
                "Geração de teste concluída", sent ? "TESTE ENVIADO" : "FALHA NO ENVIO");
        status(sent?"Teste STV+ gerado e enviado.":"Teste STV+ gerado, mas o WhatsApp não confirmou o envio.");
        cleanup();
    }

    private boolean isValidGeneratedTest(String value){
        if(value==null||value.trim().isEmpty())return false;
        String text=java.text.Normalizer.normalize(value,java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}","").toLowerCase(java.util.Locale.ROOT);
        boolean hasUrl=text.contains("http://")||text.contains("https://");
        boolean hasUser=text.contains("usuário")||text.contains("usuario")||text.contains("username")||text.contains("user:")||text.contains("login:");
        boolean hasPass=text.contains("senha")||text.contains("password")||text.contains("pass:");
        return hasUrl&&hasUser&&hasPass;
    }
    private void fail(String reason){
        if(finished)return;
        finished=true;
        EventLog.add(context,"FALHA","STV+","Geração de teste interrompida",reason);
        status(reason);
        MessageSettings.send(context, notification, prefs,
                MessageSettings.MSG_STV_TEST_FAIL,
                MessageSettings.DEFAULT_STV_TEST_FAIL,
                MessageSettings.variables("MOTIVO", reason));
        cleanup();
    }
    private void status(String s){StvPanelConfig.prefs(context).edit().putString("last_stv_status",s).apply();}
    private String decode(String v){if(v==null||"null".equals(v))return"";try{Object o=new org.json.JSONTokener(v).nextValue();return o==null?"":o.toString();}catch(Exception e){return v;}}
    private void cleanup(){handler.post(()->{try{if(web!=null){web.stopLoading();web.loadUrl("about:blank");web.destroy();web=null;}}catch(Throwable ignored){}synchronized(LOCK){if(active==this)active=null;}TestAutomationQueue.onStvFinished();});}
}
