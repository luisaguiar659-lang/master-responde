package com.masterresponde.app;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.PendingIntent;
import android.app.RemoteInput;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Envia automaticamente uma mensagem ao cliente 1 hora depois do teste. */
public final class FollowUpReminder extends BroadcastReceiver {

    private static final long TEST_DURATION_MS = 60L * 60L * 1000L;

    /** Texto enviado ao cliente: pode ser alterado aqui. */
    private static final String MESSAGE =
            "Olá{nome}! 😊 Seu teste terminou. O que você achou?\n"
                    + "Quer conhecer nossos planos? É só responder por aqui.";

    static void schedule(Context context, Notification original) {
        try {
            Notification.Action reply = replyAction(original);
            AlarmManager alarms = context.getSystemService(AlarmManager.class);
            if (reply == null || alarms == null) return;

            // cópia enxuta: só o necessário para responder na mesma conversa
            Notification.Builder builder = new Notification.Builder(context, "pos_teste")
                    .setSmallIcon(android.R.drawable.ic_popup_reminder)
                    .addAction(reply);
            if (original.getShortcutId() != null) {
                builder.setShortcutId(original.getShortcutId());
            }
            Notification slim = builder.build();
            copy(original, slim, Notification.EXTRA_TITLE);
            copy(original, slim, Notification.EXTRA_CONVERSATION_TITLE);

            // um envio pendente por conversa: um teste novo substitui o anterior
            String conversation = original.getShortcutId() != null
                    ? original.getShortcutId()
                    : String.valueOf(slim.extras.getCharSequence(Notification.EXTRA_TITLE));

            Intent intent = new Intent(context, FollowUpReminder.class);
            intent.putExtra("reply", slim);
            PendingIntent pending = PendingIntent.getBroadcast(context,
                    conversation.hashCode(), intent,
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,
                    System.currentTimeMillis() + TEST_DURATION_MS, pending);
        } catch (Exception e) {
            // nunca interfere na geração do teste
            EventLog.add(context, "FALHA", "Pós-teste",
                    "Não foi possível agendar a mensagem", e.getClass().getSimpleName());
        }
    }

    private static void copy(Notification from, Notification to, String key) {
        if (from.extras == null) return;
        CharSequence value = from.extras.getCharSequence(key);
        if (value != null) to.extras.putCharSequence(key, value);
    }

    private static Notification.Action replyAction(Notification n) {
        if (n == null || n.actions == null) return null;
        for (Notification.Action action : n.actions) {
            if (action == null || action.actionIntent == null) continue;
            RemoteInput[] inputs = action.getRemoteInputs();
            if (inputs == null) continue;
            for (RemoteInput input : inputs) {
                if (input != null && input.getAllowFreeFormInput()) return action;
            }
        }
        return null;
    }

    /** ", Maria" para contato salvo; vazio se a notificação só trouxer o número. */
    private static String firstName(Notification n) {
        CharSequence title = n.extras == null
                ? null : n.extras.getCharSequence(Notification.EXTRA_TITLE);
        if (title == null) return "";
        String first = title.toString().trim().split("\\s+")[0];
        return first.isEmpty() || !Character.isLetter(first.charAt(0)) ? "" : ", " + first;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onReceive(Context context, Intent intent) {
        // com o robô desligado, nada é enviado
        if (!context.getSharedPreferences("master_responde", Context.MODE_PRIVATE)
                .getBoolean("bot_enabled", false)) return;

        Notification reply = intent.getParcelableExtra("reply");
        boolean sent = reply != null && WhatsAppReply.send(context, reply,
                MESSAGE.replace("{nome}", firstName(reply)));
        EventLog.add(context, sent ? "RESPOSTA ENVIADA" : "FALHA", "Pós-teste",
                "Mensagem após o teste", sent ? "ENVIO AGENDADO" : "FALHA NO ENVIO");
    }
}
