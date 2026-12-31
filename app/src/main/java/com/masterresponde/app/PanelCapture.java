package com.masterresponde.app;

import android.content.Context;
import android.os.Handler;
import android.util.DisplayMetrics;
import android.view.View;
import android.webkit.WebView;

import org.json.JSONObject;
import org.json.JSONTokener;

/** Captura o teste gerado no painel (botão COPIAR ou conteúdo da janela). */
final class PanelCapture {

    interface Callback {
        void onCaptured(String text);
        void onFailed(String diagnostic);
    }

    private static final int MAX_TICKS = 100;
    private static final long INTERVAL_MS = 500L;

    private static final String SCRIPT =
            "(function (allowClick, allowDom, clickIndex) {\n" +
            "var out = { result: '', clicked: false, diag: '' };\n" +
            "function norm(v) { return String(v || '').normalize('NFD').replace(/[\\u0300-\\u036f]/g, '').replace(/\\s+/g, ' ').trim().toUpperCase(); }\n" +
            "function valid(t) {\n" +
            "var n = norm(t);\n" +
            "var rest = n.replace(/HTTPS?:\\/\\/\\S+/g, ' ');\n" +
            "return /HTTPS?:\\/\\//.test(n) && /USUARIO|USERNAME|USER ?:|LOGIN ?:/.test(rest) && /SENHA|PASSWORD|PASS ?:/.test(rest);\n" +
            "}\n" +
            "function linkOnly(t) { var n = norm(t); return /^HTTPS?:\\/\\/\\S+$/.test(n) && /USERNAME=/.test(n) && /PASSWORD=/.test(n); }\n" +
            "function shown(e) { return e.getClientRects().length > 0 && getComputedStyle(e).visibility !== 'hidden'; }\n" +
            "function all(s, root) { return Array.prototype.slice.call((root || document).querySelectorAll(s)); }\n" +
            "if (!window.__mr) {\n" +
            "var st = window.__mr = { copied: '', link: '' };\n" +
            "var keep = function (t) { if (!t) return; if (linkOnly(t)) st.link = String(t); else if (valid(t) || !valid(st.copied)) st.copied = String(t); };\n" +
            "try {\n" +
            "if (navigator.clipboard) {\n" +
            "navigator.clipboard.writeText = function (t) { keep(t); return Promise.resolve(); };\n" +
            "navigator.clipboard.write = function (items) {\n" +
            "Array.prototype.forEach.call(items || [], function (i) {\n" +
            "if (i.types.indexOf('text/plain') >= 0) i.getType('text/plain').then(function (b) { return b.text(); }).then(keep);\n" +
            "});\n" +
            "return Promise.resolve();\n" +
            "};\n" +
            "}\n" +
            "} catch (e) {}\n" +
            "try {\n" +
            "var exec = document.execCommand.bind(document);\n" +
            "document.execCommand = function (cmd) {\n" +
            "if (String(cmd).toLowerCase() === 'copy') {\n" +
            "var a = document.activeElement;\n" +
            "if (a && typeof a.value === 'string' && a.selectionEnd > a.selectionStart) keep(a.value.substring(a.selectionStart, a.selectionEnd));\n" +
            "else keep(String(window.getSelection() || ''));\n" +
            "}\n" +
            "return exec.apply(document, arguments);\n" +
            "};\n" +
            "} catch (e) {}\n" +
            "try {\n" +
            "var set = DataTransfer.prototype.setData;\n" +
            "DataTransfer.prototype.setData = function (type, value) {\n" +
            "if (/^text/i.test(type)) keep(value);\n" +
            "return set.apply(this, arguments);\n" +
            "};\n" +
            "} catch (e) {}\n" +
            "}\n" +
            "var dialogs = all('[role=dialog],[role=alertdialog],dialog[open],.modal,.el-dialog,.el-message-box,.ant-modal,.n-modal,.v-dialog,.swal2-popup').filter(shown);\n" +
            "if (valid(window.__mr.copied)) { out.result = window.__mr.copied; return JSON.stringify(out); }\n" +
            "if (allowDom) {\n" +
            "var found = all('textarea,input,pre,code,[contenteditable=true]').filter(shown)\n" +
            ".map(function (e) { return String(e.value || e.innerText || '').trim(); }).filter(valid)\n" +
            ".sort(function (a, b) { return b.length - a.length; })[0];\n" +
            "if (!found) {\n" +
            "found = dialogs.map(function (d) {\n" +
            "return d.innerText.split('\\n').filter(function (l) { return !/^(COPIAR|COPY|FECHAR|CLOSE|OK|CANCELAR|\u00d7)$/.test(norm(l)); }).join('\\n').trim();\n" +
            "}).filter(valid).sort(function (a, b) { return a.length - b.length; })[0];\n" +
            "}\n" +
            "if (!found) {\n" +
            "found = all('body *').map(function (e) { return String(e.innerText || '').trim(); })\n" +
            ".filter(function (t) { return valid(t) && /M3U|GET\\.PHP/i.test(t); })\n" +
            ".sort(function (a, b) { return a.length - b.length; })[0];\n" +
            "}\n" +
            "if (found) { out.result = found; return JSON.stringify(out); }\n" +
            "}\n" +
            "function label(e) { return norm(e.innerText || e.textContent || e.getAttribute('aria-label') || e.getAttribute('title')); }\n" +
            "var buttons = all('button,a,[role=button]').filter(shown);\n" +
            "if (allowClick) {\n" +
            "var picks = all('button,a,[role=button],span,div').filter(shown)\n" +
            ".filter(function (e) { var l = label(e); return l.length <= 40 && /(^| )(COPIAR|COPY)( |$)/.test(l) && !e.querySelector('button,a,[role=button]'); })\n" +
            ".map(function (e) {\n" +
            "var target = e.closest('button,a,[role=button]') || e, l = label(target);\n" +
            "var score = (dialogs.some(function (d) { return d.contains(target); }) ? 10 : 0)\n" +
            "+ (/^(COPIAR|COPY)$/.test(l) ? 5 : 0) + (target.matches('button,a,[role=button]') ? 4 : 0) - (/LINK|URL|M3U|HLS/.test(l) ? 3 : 0);\n" +
            "return { e: target, s: score };\n" +
            "})\n" +
            ".filter(function (x, i, a) { return a.findIndex(function (y) { return y.e === x.e; }) === i; })\n" +
            ".reverse().sort(function (a, b) { return b.s - a.s; });\n" +
            "out.buttons = picks.length;\n" +
            "if (picks.length) {\n" +
            "var el = picks[clickIndex % picks.length].e;\n" +
            "el.scrollIntoView({ block: 'center' });\n" +
            "el.click();\n" +
            "out.clicked = true;\n" +
            "if (valid(window.__mr.copied)) out.result = window.__mr.copied;\n" +
            "} else {\n" +
            "window.scrollBy(0, 600);\n" +
            "all('body *').forEach(function (x) { if (x.scrollHeight > x.clientHeight + 40) x.scrollTop += Math.max(400, x.clientHeight * 0.8); });\n" +
            "}\n" +
            "}\n" +
            "out.link = window.__mr.link;\n" +
            "out.diag = 'janelas=' + dialogs.length + '; botoes=' + buttons.map(label).filter(function (l) { return l && l.length <= 30 && !/@|HTTP|\\d{4}/.test(l); }).slice(-12).join(' | ');\n" +
            "return JSON.stringify(out);\n" +
            "})\n";

    private PanelCapture() {}

    /** WebView em segundo plano nasce com tamanho 0x0: define um tamanho de tela. */
    static void giveSize(Context context, WebView web) {
        DisplayMetrics m = context.getResources().getDisplayMetrics();
        web.measure(
                View.MeasureSpec.makeMeasureSpec(m.widthPixels, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(m.heightPixels, View.MeasureSpec.EXACTLY));
        web.layout(0, 0, m.widthPixels, m.heightPixels);
    }

    /** Instala a escuta da área de transferência antes de gerar o teste. */
    static void install(WebView web) {
        web.evaluateJavascript(SCRIPT + "(false,false,0)", null);
    }

    static void start(WebView web, Handler handler, Callback callback) {
        tick(web, handler, callback, 0, -1, 0, 1, "", "");
    }

    private static void tick(WebView web, Handler handler, Callback callback,
                             int ticks, int lastClick, int clicks, int buttons,
                             String link, String diagnostic) {
        if (ticks >= MAX_TICKS) {
            if (!link.isEmpty()) {
                // o painel só ofereceu o link: melhor enviar do que perder o teste
                callback.onCaptured(link);
                return;
            }
            callback.onFailed((clicks == 0 ? "COPIAR não localizado; " : "COPIAR clicado; ") + diagnostic);
            return;
        }
        int limit = Math.max(1, Math.min(buttons, 8));
        boolean click = lastClick < 0 || (clicks < limit && ticks - lastClick >= 3);
        // primeiro tenta todos os botões COPIAR, depois lê o texto da janela
        boolean dom = ticks >= 40 || (clicks >= limit && ticks - lastClick >= 2);
        try {
            web.evaluateJavascript(SCRIPT + "(" + click + "," + dom + "," + clicks + ")", value -> {
                String result = "";
                String diag = diagnostic;
                boolean clicked = false;
                String found = link;
                int count = buttons;
                try {
                    JSONObject o = new JSONObject(String.valueOf(new JSONTokener(value).nextValue()));
                    result = o.optString("result").trim();
                    clicked = o.optBoolean("clicked");
                    if (!o.optString("link").isEmpty()) found = o.optString("link");
                    if (o.optInt("buttons") > 0) count = o.optInt("buttons");
                    if (!o.optString("diag").isEmpty()) diag = o.optString("diag");
                } catch (Exception ignored) {
                }
                if (!result.isEmpty()) {
                    callback.onCaptured(result);
                    return;
                }
                final String d = diag;
                final int at = clicked ? ticks : lastClick;
                final int n = clicked ? clicks + 1 : clicks;
                final int total = count;
                final String onlyLink = found;
                handler.postDelayed(() -> tick(web, handler, callback, ticks + 1, at, n,
                        total, onlyLink, d), INTERVAL_MS);
            });
        } catch (Throwable e) {
            callback.onFailed("painel indisponível");
        }
    }
}
