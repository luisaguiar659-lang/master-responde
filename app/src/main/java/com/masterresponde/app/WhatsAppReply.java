package com.masterresponde.app;

import android.app.Notification;
import android.app.PendingIntent;
import android.app.RemoteInput;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.Normalizer;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class WhatsAppReply {

    public static final String KEY_LAST_SEND_DIAGNOSTIC = "last_send_diagnostic";
    public static final String KEY_LAST_SEND_DIAGNOSTIC_TIME = "last_send_diagnostic_time";

    public static boolean send(
            Context context,
            Notification notification,
            String message
    ) {
        if (context == null) return false;
        if (notification == null) {
            recordDiagnostic(context, "FALHA: notificação original ausente");
            return false;
        }
        if (message == null || message.trim().isEmpty()) {
            recordDiagnostic(context, "FALHA: texto da resposta vazio");
            return false;
        }

        ReplyActionInfo actionInfo = inspectReplyActions(notification);
        if (actionInfo.freeFormInputs == 0) {
            recordDiagnostic(context, "FALHA: notificação sem campo de resposta; ações="
                    + actionInfo.actions + ", ações com Intent=" + actionInfo.actionsWithIntent
                    + ", RemoteInputs=" + actionInfo.remoteInputs);
            return false;
        }

        // Envio imediato: não criar fila nem marcar como enviada antes do
        // PendingIntent do WhatsApp ser realmente executado.
        return sendNow(context.getApplicationContext(), notification, message.trim());
    }

    private static final class ReplyActionInfo {
        int actions;
        int actionsWithIntent;
        int remoteInputs;
        int freeFormInputs;
    }

    private static ReplyActionInfo inspectReplyActions(Notification notification) {
        ReplyActionInfo info = new ReplyActionInfo();
        Notification.Action[] actions = notification == null ? null : notification.actions;
        if (actions == null) return info;
        info.actions = actions.length;
        for (Notification.Action action : actions) {
            if (action == null || action.actionIntent == null) continue;
            info.actionsWithIntent++;
            RemoteInput[] inputs = action.getRemoteInputs();
            if (inputs == null) continue;
            for (RemoteInput input : inputs) {
                if (input == null) continue;
                info.remoteInputs++;
                if (input.getAllowFreeFormInput()) info.freeFormInputs++;
            }
        }
        return info;
    }

    private static void recordDiagnostic(Context context, String value) {
        if (context == null) return;
        try {
            context.getApplicationContext().getSharedPreferences(
                    "master_responde", Context.MODE_PRIVATE).edit()
                    .putString(KEY_LAST_SEND_DIAGNOSTIC, value)
                    .putLong(KEY_LAST_SEND_DIAGNOSTIC_TIME, System.currentTimeMillis())
                    .apply();
        } catch (Exception ignored) { }
    }

    private static boolean sendNow(
            Context context,
            Notification notification,
            String message
    ) {
        Notification.Action[] actions = notification == null ? null : notification.actions;

        if (actions == null) {
            recordDiagnostic(context, "FALHA NO ENVIO: ações da notificação indisponíveis no momento do envio");
            return false;
        }

        Notification.Action bestAction = null;
        RemoteInput bestInput = null;
        int bestScore = Integer.MIN_VALUE;
        int actionIndex = 0;

        for (Notification.Action action : actions) {
            int currentIndex = actionIndex++;
            if (action == null || action.actionIntent == null) continue;
            RemoteInput[] inputs = action.getRemoteInputs();
            if (inputs == null) continue;

            for (RemoteInput input : inputs) {
                if (input == null || !input.getAllowFreeFormInput()) continue;
                int score = 0;
                CharSequence title = action.title;
                String label = title == null ? "" : title.toString().toLowerCase(Locale.ROOT);
                if (label.contains("reply") || label.contains("responder")
                        || label.contains("responder")) score += 100;
                if (android.os.Build.VERSION.SDK_INT >= 28
                        && action.getSemanticAction() == Notification.Action.SEMANTIC_ACTION_REPLY) {
                    score += 200;
                }
                // Em empate, preservar a ordem original apresentada pelo WhatsApp.
                score -= currentIndex;
                if (score > bestScore) {
                    bestScore = score;
                    bestAction = action;
                    bestInput = input;
                }
            }
        }

        if (bestAction == null || bestInput == null) {
            ReplyActionInfo info = inspectReplyActions(notification);
            recordDiagnostic(context, "FALHA NO ENVIO: nenhuma ação com texto livre; ações="
                    + info.actions + ", ações com Intent=" + info.actionsWithIntent
                    + ", RemoteInputs=" + info.remoteInputs + ", texto livre=" + info.freeFormInputs);
            return false;
        }

        try {
            Intent intent = new Intent();
            Bundle results = new Bundle();
            results.putCharSequence(bestInput.getResultKey(), message);
            RemoteInput.addResultsToIntent(new RemoteInput[]{bestInput}, intent, results);

            rememberSent(context, notification, message);
            try {
                bestAction.actionIntent.send(context, 0, intent);
                ConversationStore.recordOutgoing(context, notification, message);
                recordDiagnostic(context, "ENVIO ACEITO pelo Android: ação de resposta selecionada e PendingIntent executado");
                return true;
            } catch (PendingIntent.CanceledException e) {
                forgetSent(context, notification);
                recordDiagnostic(context, "FALHA NO ENVIO: PendingIntent cancelado antes da execução");
                return false;
            } catch (SecurityException e) {
                forgetSent(context, notification);
                recordDiagnostic(context, "FALHA NO ENVIO: bloqueio de segurança ao executar PendingIntent");
                return false;
            }
        } catch (Exception e) {
            forgetSent(context, notification);
            recordDiagnostic(context, "FALHA NO ENVIO: exceção " + e.getClass().getSimpleName());
            return false;
        }
    }

    public static boolean hasRecentOutgoing(
            Context context,
            Notification notification
    ) {
        if (context == null
                || notification == null) {
            return false;
        }

        SharedPreferences prefs =
                context.getApplicationContext()
                        .getSharedPreferences(
                                "master_responde",
                                Context.MODE_PRIVATE
                        );

        String key =
                sentEchoKey(
                        notification
                );

        long sentAt =
                prefs.getLong(
                        key + "_at",
                        0L
                );

        return sentAt > 0L
                && System.currentTimeMillis() - sentAt
                <= AutomationTiming.getMilliseconds(prefs, AutomationTiming.KEY_ECHO_WINDOW_MS, AutomationTiming.DEFAULT_ECHO_WINDOW_MS);
    }

    public static boolean isRecentlySent(
            Context context,
            Notification notification,
            String message
    ) {
        if (context == null
                || notification == null
                || message == null
                || message.trim().isEmpty()) {
            return false;
        }

        SharedPreferences prefs =
                context.getApplicationContext()
                        .getSharedPreferences(
                                "master_responde",
                                Context.MODE_PRIVATE
                        );

        String key =
                sentEchoKey(
                        notification
                );

        long sentAt =
                prefs.getLong(
                        key + "_at",
                        0L
                );

        if (sentAt <= 0L
                || System.currentTimeMillis() - sentAt
                > AutomationTiming.getMilliseconds(prefs, AutomationTiming.KEY_ECHO_WINDOW_MS, AutomationTiming.DEFAULT_ECHO_WINDOW_MS)) {
            return false;
        }

        String expected =
                prefs.getString(
                        key + "_hash",
                        ""
                );

        return !expected.isEmpty()
                && expected.equals(
                hashMessage(
                        message
                )
        );
    }

    private static void rememberSent(
            Context context,
            Notification notification,
            String message
    ) {
        if (context == null
                || notification == null
                || message == null
                || message.trim().isEmpty()) {
            return;
        }

        String key =
                sentEchoKey(
                        notification
                );

        context.getApplicationContext()
                .getSharedPreferences(
                        "master_responde",
                        Context.MODE_PRIVATE
                )
                .edit()
                .putString(
                        key + "_hash",
                        hashMessage(
                                message
                        )
                )
                .putLong(
                        key + "_at",
                        System.currentTimeMillis()
                )
                .apply();
    }

    private static void forgetSent(
            Context context,
            Notification notification
    ) {
        if (context == null
                || notification == null) {
            return;
        }

        String key =
                sentEchoKey(
                        notification
                );

        context.getApplicationContext()
                .getSharedPreferences(
                        "master_responde",
                        Context.MODE_PRIVATE
                )
                .edit()
                .remove(
                        key + "_hash"
                )
                .remove(
                        key + "_at"
                )
                .apply();
    }

    private static String sentEchoKey(
            Notification notification
    ) {
        return "sent_echo_"
                + hashKey(
                conversationKey(
                        notification
                )
        );
    }

    private static String hashKey(
            String value
    ) {
        String safe =
                value == null
                        ? ""
                        : value.trim();

        try {
            MessageDigest digest =
                    MessageDigest.getInstance(
                            "SHA-256"
                    );

            byte[] bytes =
                    digest.digest(
                            safe.getBytes(
                                    StandardCharsets.UTF_8
                            )
                    );

            StringBuilder out =
                    new StringBuilder(24);

            // 96 bits são suficientes para chave local e evitam colisões
            // práticas entre conversas, sem persistir nome/telefone.
            for (int i = 0;
                 i < 12 && i < bytes.length;
                 i++) {
                out.append(
                        String.format(
                                Locale.ROOT,
                                "%02x",
                                bytes[i] & 0xff
                        )
                );
            }

            return out.toString();

        } catch (Exception ignored) {
            return Integer.toHexString(
                    safe.hashCode()
            );
        }
    }

    private static String hashMessage(
            String value
    ) {
        String normalized =
                normalizeMessage(
                        value
                );

        try {
            MessageDigest digest =
                    MessageDigest.getInstance(
                            "SHA-256"
                    );

            byte[] bytes =
                    digest.digest(
                            normalized.getBytes(
                                    StandardCharsets.UTF_8
                            )
                    );

            StringBuilder out =
                    new StringBuilder(
                            bytes.length * 2
                    );

            for (byte item : bytes) {
                out.append(
                        String.format(
                                Locale.ROOT,
                                "%02x",
                                item & 0xff
                        )
                );
            }

            return out.toString();

        } catch (Exception ignored) {
            // Fallback determinístico. Não persiste o conteúdo da mensagem.
            return Integer.toHexString(
                    normalized.hashCode()
            );
        }
    }

    private static String normalizeMessage(
            String value
    ) {
        if (value == null) {
            return "";
        }

        return Normalizer
                .normalize(
                        value,
                        Normalizer.Form.NFD
                )
                .replaceAll(
                        "\\p{M}",
                        ""
                )
                .replaceAll(
                        "\\s+",
                        " "
                )
                .toLowerCase(
                        Locale.ROOT
                )
                .trim();
    }

    private static String conversationKey(
            Notification notification
    ) {
        if (notification == null) {
            return "unknown";
        }

        String shortcut =
                notification.getShortcutId();

        if (shortcut != null
                && !shortcut.trim().isEmpty()) {
            return "shortcut|"
                    + shortcut.trim();
        }

        if (notification.extras != null) {
            CharSequence conversation =
                    notification.extras
                            .getCharSequence(
                                    Notification.EXTRA_CONVERSATION_TITLE
                            );

            if (conversation != null
                    && conversation.length() > 0) {
                return "conversation|"
                        + conversation.toString();
            }

            CharSequence title =
                    notification.extras
                            .getCharSequence(
                                    Notification.EXTRA_TITLE
                            );

            if (title != null
                    && title.length() > 0) {
                return "title|"
                        + title.toString();
            }
        }

        return "unknown";
    }
}
