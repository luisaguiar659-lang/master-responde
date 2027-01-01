package com.masterresponde.app;

import android.accessibilityservice.AccessibilityService;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import java.util.List;
import java.util.Locale;

/**
 * PROTÓTIPO DE TESTE (branch feature/teste-banner-gatilho).
 *
 * Serviço de acessibilidade isolado: fora da janela armada pelo
 * BannerTriggerTest ele não faz absolutamente nada. Dentro da janela
 * (poucos segundos após o gatilho "banner" abrir o WhatsApp com as
 * imagens anexadas), ele procura o botão "enviar" da tela de
 * confirmação do WhatsApp e toca nele uma única vez.
 */
public class BannerSendAccessibilityService extends AccessibilityService {

    private static final long WINDOW_MS = 25_000L;

    private static volatile long armedUntilMs = 0L;
    private static volatile String armedPackage = null;
    private static volatile boolean clicked = false;

    /** Arma a janela de envio. Chamado antes de abrir o WhatsApp. */
    public static void arm(String targetPackage) {
        armedPackage = targetPackage;
        clicked = false;
        armedUntilMs = System.currentTimeMillis() + WINDOW_MS;
    }

    private static void disarm() {
        armedUntilMs = 0L;
        armedPackage = null;
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null) return;
        long now = System.currentTimeMillis();
        if (now > armedUntilMs || clicked) return;

        CharSequence pkg = event.getPackageName();
        if (pkg == null || armedPackage == null
                || !armedPackage.equals(pkg.toString())) {
            return;
        }

        AccessibilityNodeInfo root = null;
        try {
            root = getRootInActiveWindow();
            if (root == null) return;

            AccessibilityNodeInfo send = findSendButton(root);
            if (send == null) return;

            boolean ok = send.performAction(AccessibilityNodeInfo.ACTION_CLICK);
            if (ok) {
                clicked = true;
                disarm();
                BannerTriggerTest.recordDiagnostic(
                        this, "ENVIADO: toque automático no botão enviar do WhatsApp");
            }
            send.recycle();
        } catch (Throwable ignored) {
            // Nunca derrubar o serviço por causa do teste.
        } finally {
            if (root != null) {
                try {
                    root.recycle();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    /**
     * Botão enviar da tela de confirmação de mídia do WhatsApp:
     * contentDescription "Enviar"/"Send" ou id terminando em "send".
     * Só aceita nó clicável (ou com pai clicável).
     */
    private AccessibilityNodeInfo findSendButton(AccessibilityNodeInfo root) {
        // 1) Por id conhecido da tela de envio de mídia.
        String[] ids = {
                armedPackage + ":id/send",
                armedPackage + ":id/send_button",
                armedPackage + ":id/fab"
        };
        for (String id : ids) {
            List<AccessibilityNodeInfo> nodes =
                    root.findAccessibilityNodeInfosByViewId(id);
            if (nodes != null) {
                for (AccessibilityNodeInfo node : nodes) {
                    AccessibilityNodeInfo clickable = clickableSelfOrParent(node);
                    if (clickable != null && looksLikeSend(clickable)) {
                        return clickable;
                    }
                }
            }
        }

        // 2) Por descrição/texto "Enviar" / "Send".
        AccessibilityNodeInfo byText = searchByText(root, 0);
        if (byText != null) return byText;

        // 3) Último recurso: id "send" mesmo sem descrição conhecida,
        //    desde que estejamos na janela armada do WhatsApp.
        for (String id : ids) {
            List<AccessibilityNodeInfo> nodes =
                    root.findAccessibilityNodeInfosByViewId(id);
            if (nodes != null) {
                for (AccessibilityNodeInfo node : nodes) {
                    AccessibilityNodeInfo clickable = clickableSelfOrParent(node);
                    if (clickable != null) return clickable;
                }
            }
        }
        return null;
    }

    private AccessibilityNodeInfo searchByText(AccessibilityNodeInfo node, int depth) {
        if (node == null || depth > 40) return null;
        if (looksLikeSend(node)) {
            AccessibilityNodeInfo clickable = clickableSelfOrParent(node);
            if (clickable != null) return clickable;
        }
        int count = node.getChildCount();
        for (int i = 0; i < count; i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child == null) continue;
            AccessibilityNodeInfo found = searchByText(child, depth + 1);
            if (found != null) return found;
            child.recycle();
        }
        return null;
    }

    private boolean looksLikeSend(AccessibilityNodeInfo node) {
        CharSequence desc = node.getContentDescription();
        if (desc != null) {
            String d = desc.toString().trim().toLowerCase(Locale.ROOT);
            if (d.equals("enviar") || d.equals("send")
                    || d.startsWith("enviar ") || d.startsWith("send ")) {
                return true;
            }
        }
        CharSequence text = node.getText();
        if (text != null) {
            String t = text.toString().trim().toLowerCase(Locale.ROOT);
            if (t.equals("enviar") || t.equals("send")) return true;
        }
        return false;
    }

    private AccessibilityNodeInfo clickableSelfOrParent(AccessibilityNodeInfo node) {
        AccessibilityNodeInfo current = node;
        for (int i = 0; i < 4 && current != null; i++) {
            if (current.isClickable() && current.isEnabled() && current.isVisibleToUser()) {
                return current;
            }
            current = current.getParent();
        }
        return null;
    }

    @Override
    public void onInterrupt() {
        // Nada a fazer: o serviço só age dentro da janela armada.
    }
}
