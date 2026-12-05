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

public class WhatsAppReply {

    public static final String KEY_LAST_SEND_DIAGNOSTIC = "last_send_diagnostic";
    public static final String KEY_LAST_SEND_DIAGNOSTIC_TIME = "last_send_diagnostic_time";

    private static final Handler HANDLER =
            new Handler(
                    Looper.getMainLooper()
            );

    public static boolean send(
            Context context,
            Notification notification,
            String message
    ) {
        // Fluxos de geração de teste (STV+ e MasterFlix) usam a notificação
        // capturada no início da solicitação. Preservamos esse RemoteInput
        // original, como na versão estável 0c1a6f9, mas executamos sem espera.
        if (context == null
                || notification == null
                || message == null
                || message.trim().isEmpty()) {
            return false;
        }

        ReplyActionInfo actionInfo = inspectReplyActions(notification);
        if (actionInfo.freeFormInputs == 0) {
            return false;
        }

        // Preserve o NotificationAccessService até sendNow. O serviço é
        // necessário para localizar a notificação ativa mais recente da conversa
        // e recuperar um RemoteInput válido se o original tiver sido atualizado.
        final Context replyContext = context;
        final Notification originalNotification = notification;
        HANDLER.post(() -> sendNow(
                replyContext,
                originalNotification,
                null,
                message
        ));
        return true;
    }

    public static boolean send(
            Context context,
            Notification notification,
            String message,
            String notificationKey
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

        // Atualiza a notificação ANTES de validar RemoteInput. O objeto recebido
        // no callback pode já estar sem ações, enquanto a notificação ativa da
        // mesma conversa contém uma ação de resposta mais recente.
        if (context instanceof NotificationAccessService) {
            NotificationAccessService service = (NotificationAccessService) context;
            Notification latest = null;
            if (notificationKey != null && !notificationKey.trim().isEmpty()) {
                latest = service.getActiveWhatsAppNotificationForReply(notificationKey);
            }
            if (latest == null) {
                latest = service.getActiveWhatsAppNotificationForReply(notification);
            }
            if (latest != null) {
                ReplyActionInfo latestInfo = inspectReplyActions(latest);
                if (latestInfo.freeFormInputs > 0) {
                    notification = latest;
                    recordDiagnostic(context, "NOTIFICAÇÃO ATUALIZADA: RemoteInput ativo recuperado antes da validação");
                }
            }
        }

        ReplyActionInfo actionInfo = inspectReplyActions(notification);
        if (actionInfo.freeFormInputs == 0) {
            recordDiagnostic(context, "FALHA: nenhuma notificação ativa com RemoteInput de texto livre; ações="
                    + actionInfo.actions + ", RemoteInputs=" + actionInfo.remoteInputs
                    + ". O WhatsApp pode estar sem notificação de resposta ativa.");
            recordFinalEvent(context, "FALHA NO ENVIO",
                    "Nenhuma notificação ativa com ação de resposta (RemoteInput)", "FALHA");
            return false;
        }
        recordDiagnostic(context, "RESPOSTA PRONTA PARA ENVIO IMEDIATO: ação=" + actionInfo.actions
                + ", RemoteInputs=" + actionInfo.remoteInputs
                + ", texto livre=" + actionInfo.freeFormInputs);

        // Não existe fila, horário persistido ou intervalo entre respostas.
        recordDiagnostic(context, "RESPOSTA EM EXECUÇÃO: envio imediato, sem agendamento");

        // Captura uma referência final para uso seguro dentro da lambda.
        final Notification notificationToSend = notification;
        HANDLER.post(
                () -> sendNow(
                        context,
                        notificationToSend,
                        notificationKey,
                        message
                )
        );

        return true;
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

    private static void recordFinalEvent(
            Context context,
            String type,
            String description,
            String result
    ) {
        if (!(context instanceof NotificationAccessService)) return;
        try {
            EventLog.add(context, type, "WhatsApp Business", description, result);
        } catch (Exception ignored) {
        }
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
            String notificationKey,
            String message
    ) {
        // O WhatsApp pode atualizar ou remover a notificação durante o atraso.
        // Preferimos sempre uma ação ativa e recente, mas tentamos a ação original
        // como fallback: o Android confirmará se o PendingIntent ainda é utilizável.
        if (context instanceof NotificationAccessService) {
            NotificationAccessService service = (NotificationAccessService) context;
            Notification latest = null;

            if (notificationKey != null && !notificationKey.trim().isEmpty()) {
                latest = service.getActiveWhatsAppNotificationForReply(notificationKey);
            }

            if (latest == null) {
                latest = service.getActiveWhatsAppNotificationForReply(notification);
            }

            // Só substitui a notificação original quando a versão ativa
            // realmente contém uma ação de resposta por texto livre.
            // Algumas atualizações do WhatsApp removem temporariamente as ações;
            // nesse caso, preservamos o PendingIntent original como fallback.
            if (latest != null && inspectReplyActions(latest).freeFormInputs > 0) {
                notification = latest;
                recordDiagnostic(context, "ENVIO: ação de resposta ativa atualizada antes da execução");
            } else {
                recordDiagnostic(context, latest == null
                        ? "AVISO NO ENVIO: notificação ativa não localizada; tentando ação original"
                        : "AVISO NO ENVIO: atualização ativa sem RemoteInput; preservando ação original");
            }
        }
        Notification.Action[] actions = notification == null ? null : notification.actions;

        if (actions == null) {
            recordDiagnostic(context, "FALHA NO ENVIO: ações da notificação indisponíveis no momento do envio");
            recordFinalEvent(context, "FALHA NO ENVIO",
                    "Ações da notificação indisponíveis", "FALHA");
            return false;
        }

        boolean foundFreeFormInput = false;
        for (Notification.Action action : actions) {
            if (action == null || action.actionIntent == null) continue;

            RemoteInput[] inputs = action.getRemoteInputs();
            if (inputs == null || inputs.length == 0) continue;

            for (RemoteInput input : inputs) {
                if (input == null || !input.getAllowFreeFormInput()) continue;
                foundFreeFormInput = true;

                try {
                    Intent intent =
                            new Intent();

                    Bundle results =
                            new Bundle();

                    results.putCharSequence(
                            input.getResultKey(),
                            message
                    );

                    RemoteInput.addResultsToIntent(
                            new RemoteInput[]{input},
                            intent,
                            results
                    );

                    // Registre ANTES de disparar o PendingIntent. Em alguns
                    // aparelhos o callback da nova notificação pode chegar quase
                    // imediatamente e, se o registro vier depois, a própria
                    // resposta do bot pode ser tratada como entrada.
                    rememberSent(
                            context,
                            notification,
                            message
                    );

                    try {
                        action.actionIntent.send(context, 0, intent);
                        ConversationStore.recordOutgoing(context, notification, message);
                        recordDiagnostic(context, "ENVIO ACEITO pelo Android: PendingIntent executado");
                        recordFinalEvent(context, "RESPOSTA ENVIADA",
                                "PendingIntent executado pelo Android",
                                "ACEITO PELO ANDROID; entrega ao destinatário ainda depende do WhatsApp");
                    } catch (PendingIntent.CanceledException e) {
                        forgetSent(context, notification);
                        recordDiagnostic(context, "FALHA NO ENVIO: PendingIntent cancelado antes da execução");
                        recordFinalEvent(context, "FALHA NO ENVIO",
                                "PendingIntent cancelado antes da execução", "FALHA");
                        return false;
                    } catch (SecurityException e) {
                        forgetSent(context, notification);
                        recordDiagnostic(context, "FALHA NO ENVIO: bloqueio de segurança ao executar PendingIntent");
                        recordFinalEvent(context, "FALHA NO ENVIO",
                                "Bloqueio de segurança ao executar PendingIntent", "FALHA");
                        return false;
                    }
                    return true;
                } catch (Exception e) {
                    forgetSent(context, notification);
                    recordDiagnostic(context, "FALHA NO ENVIO: exceção " + e.getClass().getSimpleName());
                    recordFinalEvent(context, "FALHA NO ENVIO",
                            "Exceção " + e.getClass().getSimpleName(), "FALHA");
                    return false;
                }
            }
        }

        String failure = foundFreeFormInput
                ? "Ação de resposta sem PendingIntent utilizável"
                : "RemoteInput de texto livre desapareceu antes do envio";
        recordDiagnostic(context, "FALHA NO ENVIO: " + failure);
        recordFinalEvent(context, "FALHA NO ENVIO", failure, "FALHA");
        return false;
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
