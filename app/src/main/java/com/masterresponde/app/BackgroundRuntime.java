package com.masterresponde.app;

import android.app.Notification;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.provider.Settings;
import android.service.notification.NotificationListenerService;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.Normalizer;
import java.util.Locale;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class BackgroundRuntime {

    public static final String KEY_LISTENER_CONNECTED =
            "background_listener_connected";

    public static final String KEY_LISTENER_LAST_CONNECTED =
            "background_listener_last_connected";

    public static final String KEY_LAST_EVENT_TIME =
            "background_last_event_time";

    public static final String KEY_LAST_CALLBACK_TIME =
            "background_last_callback_time";

    public static final String KEY_LAST_CALLBACK_PACKAGE =
            "background_last_callback_package";

    public static final String KEY_CALLBACK_COUNT =
            "background_callback_count";

    public static final String KEY_WHATSAPP_CALLBACK_COUNT =
            "background_whatsapp_callback_count";

    public static final String KEY_TEST_PENDING =
            "background_test_pending";

    public static final String KEY_TEST_PENDING_AT =
            "background_test_pending_at";

    public static final String KEY_TEST_LOCATOR =
            "background_test_locator";

    public static final String KEY_TEST_REQUEST_KEY =
            "background_test_request_key";

    public static final String KEY_RESELLER_PENDING =
            "background_reseller_pending";

    public static final String KEY_RESELLER_PENDING_AT =
            "background_reseller_pending_at";

    public static final String KEY_RESELLER_LOCATOR =
            "background_reseller_locator";

    public static final String KEY_RESELLER_CONTACT =
            "background_reseller_contact";

    private BackgroundRuntime() {
    }

    public static SharedPreferences prefs(
            Context context
    ) {
        return context.getSharedPreferences(
                "master_responde",
                Context.MODE_PRIVATE
        );
    }

    public static boolean hasNotificationAccess(
            Context context
    ) {
        if (context == null) {
            return false;
        }

        String enabled =
                Settings.Secure.getString(
                        context.getContentResolver(),
                        "enabled_notification_listeners"
                );

        if (enabled == null
                || enabled.trim().isEmpty()) {
            return false;
        }

        ComponentName component =
                new ComponentName(
                        context,
                        NotificationAccessService.class
                );

        String full =
                component.flattenToString();

        String shortName =
                component.flattenToShortString();

        for (String item
                : enabled.split(":")) {

            if (full.equalsIgnoreCase(item)
                    || shortName.equalsIgnoreCase(item)) {
                return true;
            }
        }

        return enabled.contains(
                context.getPackageName()
        );
    }

    public static void requestListenerRebind(
            Context context
    ) {
        if (context == null
                || !hasNotificationAccess(context)) {
            return;
        }

        try {
            NotificationListenerService.requestRebind(
                    new ComponentName(
                            context,
                            NotificationAccessService.class
                    )
            );
        } catch (Throwable ignored) {
        }
    }

    public static void markListenerConnected(
            Context context,
            boolean connected
    ) {
        SharedPreferences prefs =
                prefs(context);

        SharedPreferences.Editor editor =
                prefs.edit()
                        .putBoolean(
                                KEY_LISTENER_CONNECTED,
                                connected
                        );

        if (connected) {
            editor.putLong(
                    KEY_LISTENER_LAST_CONNECTED,
                    System.currentTimeMillis()
            );
        }

        editor.apply();
    }

    /** Registra somente metadados do callback, inclusive eventos filtrados. */
    public static void markNotificationCallback(
            Context context,
            String packageName,
            boolean whatsappBusiness
    ) {
        SharedPreferences prefs = prefs(context);
        SharedPreferences.Editor editor = prefs.edit()
                .putLong(KEY_LAST_CALLBACK_TIME, System.currentTimeMillis())
                .putString(KEY_LAST_CALLBACK_PACKAGE,
                        packageName == null ? "(pacote desconhecido)" : packageName)
                .putLong(KEY_CALLBACK_COUNT,
                        prefs.getLong(KEY_CALLBACK_COUNT, 0L) + 1L);

        if (whatsappBusiness) {
            editor.putLong(KEY_WHATSAPP_CALLBACK_COUNT,
                    prefs.getLong(KEY_WHATSAPP_CALLBACK_COUNT, 0L) + 1L);
        }
        editor.apply();
    }

    public static void markEvent(
            Context context
    ) {
        prefs(context)
                .edit()
                .putLong(
                        KEY_LAST_EVENT_TIME,
                        System.currentTimeMillis()
                )
                .apply();
    }

    public static void markTestPending(
            SharedPreferences prefs,
            Notification notification,
            String requestKey
    ) {
        if (prefs == null) {
            return;
        }

        prefs.edit()
                .putBoolean(
                        KEY_TEST_PENDING,
                        true
                )
                .putLong(
                        KEY_TEST_PENDING_AT,
                        System.currentTimeMillis()
                )
                .putString(
                        KEY_TEST_LOCATOR,
                        notificationLocator(
                                notification
                        )
                )
                .putString(
                        KEY_TEST_REQUEST_KEY,
                        requestKey == null
                                ? ""
                                : requestKey
                )
                .apply();
    }

    public static void clearTestPending(
            SharedPreferences prefs
    ) {
        if (prefs == null) {
            return;
        }

        prefs.edit()
                .remove(KEY_TEST_PENDING)
                .remove(KEY_TEST_PENDING_AT)
                .remove(KEY_TEST_LOCATOR)
                .remove(KEY_TEST_REQUEST_KEY)
                .apply();
    }

    public static boolean hasFreshTestPending(
            SharedPreferences prefs
    ) {
        return isFresh(
                prefs,
                KEY_TEST_PENDING,
                KEY_TEST_PENDING_AT
        );
    }

    private static final String KEY_RESELLER_RECORD_PREFIX = "background_reseller_record_";

    private static String resellerRecordPrefix(String contactKey) {
        return KEY_RESELLER_RECORD_PREFIX + digest(contactKey) + "_";
    }

    /** Grava uma pendência independente por contato, sem sobrescrever as demais. */
    public static synchronized void markResellerPending(
            SharedPreferences prefs,
            Notification notification,
            String contactKey
    ) {
        if (prefs == null || contactKey == null || contactKey.trim().isEmpty()) return;
        String prefix = resellerRecordPrefix(contactKey);
        long now = System.currentTimeMillis();
        prefs.edit()
                .putString(prefix + "contact", contactKey)
                .putString(prefix + "locator", notificationLocator(notification))
                .putLong(prefix + "at", now)
                .putBoolean(prefix + "pending", true)
                .apply();
    }

    /** Lista contatos com registros independentes, migrando a pendência legada quando necessário. */
    public static synchronized List<String> getResellerPendingContacts(SharedPreferences prefs) {
        List<String> contacts = new ArrayList<>();
        if (prefs == null) return contacts;

        Map<String, ?> all = prefs.getAll();
        for (Map.Entry<String, ?> entry : all.entrySet()) {
            String key = entry.getKey();
            if (!key.startsWith(KEY_RESELLER_RECORD_PREFIX) || !key.endsWith("_contact")) continue;
            String contact = prefs.getString(key, "");
            String prefix = key.substring(0, key.length() - "contact".length());
            if (!contact.isEmpty() && prefs.getBoolean(prefix + "pending", false)) contacts.add(contact);
        }

        // Migração compatível: transforma a única pendência antiga em registro individual.
        if (prefs.getBoolean(KEY_RESELLER_PENDING, false)) {
            String legacyContact = prefs.getString(KEY_RESELLER_CONTACT, "");
            if (!legacyContact.isEmpty() && !contacts.contains(legacyContact)) {
                String prefix = resellerRecordPrefix(legacyContact);
                prefs.edit()
                        .putString(prefix + "contact", legacyContact)
                        .putString(prefix + "locator", prefs.getString(KEY_RESELLER_LOCATOR, ""))
                        .putLong(prefix + "at", prefs.getLong(KEY_RESELLER_PENDING_AT, 0L))
                        .putBoolean(prefix + "pending", true)
                        .apply();
                contacts.add(legacyContact);
            }
        }
        return contacts;
    }

    public static String getResellerPendingLocator(SharedPreferences prefs, String contactKey) {
        if (prefs == null || contactKey == null || contactKey.isEmpty()) return "";
        String value = prefs.getString(resellerRecordPrefix(contactKey) + "locator", null);
        if (value == null && contactKey.equals(prefs.getString(KEY_RESELLER_CONTACT, ""))) {
            return prefs.getString(KEY_RESELLER_LOCATOR, "");
        }
        return value == null ? "" : value;
    }

    public static long getResellerPendingAt(SharedPreferences prefs, String contactKey) {
        if (prefs == null || contactKey == null || contactKey.isEmpty()) return 0L;
        String prefix = resellerRecordPrefix(contactKey);
        long value = prefs.getLong(prefix + "at", 0L);
        if (value == 0L && contactKey.equals(prefs.getString(KEY_RESELLER_CONTACT, ""))) {
            return prefs.getLong(KEY_RESELLER_PENDING_AT, 0L);
        }
        return value;
    }

    public static boolean hasFreshResellerPending(SharedPreferences prefs, String contactKey) {
        if (prefs == null || contactKey == null || contactKey.isEmpty()) return false;
        String prefix = resellerRecordPrefix(contactKey);
        boolean pending = prefs.getBoolean(prefix + "pending", false);
        long at = getResellerPendingAt(prefs, contactKey);
        if (!pending && contactKey.equals(prefs.getString(KEY_RESELLER_CONTACT, ""))) {
            pending = prefs.getBoolean(KEY_RESELLER_PENDING, false);
        }
        return pending && at > 0L && System.currentTimeMillis() - at <
                AutomationTiming.getMilliseconds(prefs, AutomationTiming.KEY_PENDING_TIMEOUT_MS,
                        AutomationTiming.DEFAULT_PENDING_TIMEOUT_MS);
    }

    public static synchronized void clearResellerPending(SharedPreferences prefs) {
        if (prefs == null) return;
        SharedPreferences.Editor editor = prefs.edit()
                .remove(KEY_RESELLER_PENDING)
                .remove(KEY_RESELLER_PENDING_AT)
                .remove(KEY_RESELLER_LOCATOR)
                .remove(KEY_RESELLER_CONTACT);
        for (String contact : getResellerPendingContacts(prefs)) {
            String prefix = resellerRecordPrefix(contact);
            editor.remove(prefix + "contact").remove(prefix + "locator")
                    .remove(prefix + "at").remove(prefix + "pending");
        }
        editor.apply();
    }

    /** Remove somente o registro do contato indicado; preserva todos os demais. */
    public static synchronized void clearResellerPending(
            SharedPreferences prefs,
            String expectedContactKey
    ) {
        if (prefs == null || expectedContactKey == null || expectedContactKey.trim().isEmpty()) return;
        String prefix = resellerRecordPrefix(expectedContactKey);
        SharedPreferences.Editor editor = prefs.edit()
                .remove(prefix + "contact")
                .remove(prefix + "locator")
                .remove(prefix + "at")
                .remove(prefix + "pending");
        if (expectedContactKey.equals(prefs.getString(KEY_RESELLER_CONTACT, ""))) {
            editor.remove(KEY_RESELLER_PENDING)
                    .remove(KEY_RESELLER_PENDING_AT)
                    .remove(KEY_RESELLER_LOCATOR)
                    .remove(KEY_RESELLER_CONTACT);
        }
        editor.apply();
    }

    /** Compatibilidade para chamadas antigas: verdadeiro se existir qualquer pendência válida. */
    public static boolean hasFreshResellerPending(SharedPreferences prefs) {
        if (prefs == null) return false;
        for (String contact : getResellerPendingContacts(prefs)) {
            if (hasFreshResellerPending(prefs, contact)) return true;
        }
        return false;
    }

    public static boolean notificationMatchesLocator(
            Notification notification,
            String locator
    ) {
        if (locator == null
                || locator.isEmpty()) {
            return false;
        }

        return locator.equals(
                notificationLocator(
                        notification
                )
        );
    }

    public static String notificationLocator(
            Notification notification
    ) {
        if (notification == null) {
            return "";
        }

        String shortcut =
                notification.getShortcutId();

        if (shortcut != null
                && !shortcut.trim().isEmpty()) {
            return "s|"
                    + digest(
                    shortcut.trim()
            );
        }

        if (notification.extras != null) {
            CharSequence conversation =
                    notification.extras.getCharSequence(
                            Notification.EXTRA_CONVERSATION_TITLE
                    );

            if (conversation != null
                    && conversation.length() > 0) {
                return "c|"
                        + digest(
                        normalize(
                                conversation.toString()
                        )
                );
            }

            CharSequence title =
                    notification.extras.getCharSequence(
                            Notification.EXTRA_TITLE
                    );

            if (title != null
                    && title.length() > 0) {
                return "t|"
                        + digest(
                        normalize(
                                title.toString()
                        )
                );
            }
        }

        return "";
    }

    private static boolean isFresh(
            SharedPreferences prefs,
            String activeKey,
            String timeKey
    ) {
        if (prefs == null
                || !prefs.getBoolean(
                activeKey,
                false
        )) {
            return false;
        }

        long time =
                prefs.getLong(
                        timeKey,
                        0L
                );

        return time > 0L
                && System.currentTimeMillis() - time < AutomationTiming.getMilliseconds(prefs,
                        AutomationTiming.KEY_PENDING_TIMEOUT_MS,
                        AutomationTiming.DEFAULT_PENDING_TIMEOUT_MS);
    }

    private static String normalize(
            String value
    ) {
        if (value == null) {
            return "";
        }

        return Normalizer.normalize(
                        value,
                        Normalizer.Form.NFD
                )
                .replaceAll(
                        "\\p{M}",
                        ""
                )
                .toLowerCase(
                        Locale.ROOT
                )
                .trim();
    }

    private static String digest(
            String value
    ) {
        try {
            MessageDigest digest =
                    MessageDigest.getInstance(
                            "SHA-256"
                    );

            byte[] bytes =
                    digest.digest(
                            value.getBytes(
                                    StandardCharsets.UTF_8
                            )
                    );

            StringBuilder builder =
                    new StringBuilder();

            for (int i = 0;
                 i < 12 && i < bytes.length;
                 i++) {
                builder.append(
                        String.format(
                                Locale.US,
                                "%02x",
                                bytes[i] & 0xff
                        )
                );
            }

            return builder.toString();

        } catch (Exception e) {
            return Integer.toHexString(
                    value.hashCode()
            );
        }
    }
}
