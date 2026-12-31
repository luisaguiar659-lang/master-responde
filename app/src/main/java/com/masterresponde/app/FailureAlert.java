package com.masterresponde.app;

import android.Manifest;
import android.app.Activity;
import android.app.Application;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Avisa no celular quando o histórico registra uma FALHA.
 * É um ContentProvider só para o Android iniciá-lo junto com o app,
 * sem alterar nenhuma outra classe. Apenas lê o histórico.
 */
public final class FailureAlert extends ContentProvider {

    private static final String CHANNEL = "falhas";

    // referência forte: o Android descarta ouvintes sem referência
    private SharedPreferences.OnSharedPreferenceChangeListener listener;
    private long lastSeen;
    private boolean asked;

    @Override
    public boolean onCreate() {
        Context context = getContext();
        if (context == null) return false;
        lastSeen = System.currentTimeMillis();
        SharedPreferences audit = context.getSharedPreferences(
                "master_responde_audit", Context.MODE_PRIVATE);
        listener = (prefs, key) -> {
            if ("events".equals(key)) check(context);
        };
        audit.registerOnSharedPreferenceChangeListener(listener);
        askPermission(context);
        return true;
    }

    private void check(Context context) {
        try {
            JSONArray events = EventLog.read(context);
            long newest = lastSeen;
            for (int i = 0; i < events.length(); i++) {
                JSONObject e = events.optJSONObject(i);
                if (e == null || e.optLong("time") <= lastSeen) continue;
                newest = Math.max(newest, e.optLong("time"));
                if (!"FALHA".equals(e.optString("type"))) continue;
                if (e.optString("detail").startsWith("Diagnóstico")) continue;
                show(context, e.optString("module"),
                        e.optString("detail") + ": " + e.optString("result"));
            }
            lastSeen = newest;
        } catch (Exception ignored) {
        }
    }

    private void show(Context context, String module, String text) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager == null) return;
        manager.createNotificationChannel(new NotificationChannel(
                CHANNEL, "Alertas de falha", NotificationManager.IMPORTANCE_HIGH));
        PendingIntent open = PendingIntent.getActivity(context, 0,
                new Intent(context, EventHistoryActivity.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        // um aviso por módulo: falhas repetidas atualizam o mesmo
        manager.notify(module.hashCode(), new Notification.Builder(context, CHANNEL)
                .setSmallIcon(android.R.drawable.stat_notify_error)
                .setContentTitle("Falha: " + module)
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setContentIntent(open)
                .setAutoCancel(true)
                .build());
    }

    /** Android 13+ exige permissão; pede quando a primeira tela abrir. */
    private void askPermission(Context context) {
        if (Build.VERSION.SDK_INT < 33) return;
        Context app = context.getApplicationContext();
        if (!(app instanceof Application)) return;
        ((Application) app).registerActivityLifecycleCallbacks(
                new Application.ActivityLifecycleCallbacks() {
                    @Override
                    public void onActivityResumed(Activity activity) {
                        if (asked) return;
                        asked = true;
                        if (activity.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                                != PackageManager.PERMISSION_GRANTED) {
                            activity.requestPermissions(
                                    new String[]{Manifest.permission.POST_NOTIFICATIONS}, 901);
                        }
                    }
                    @Override public void onActivityCreated(Activity a, Bundle b) {}
                    @Override public void onActivityStarted(Activity a) {}
                    @Override public void onActivityPaused(Activity a) {}
                    @Override public void onActivityStopped(Activity a) {}
                    @Override public void onActivitySaveInstanceState(Activity a, Bundle b) {}
                    @Override public void onActivityDestroyed(Activity a) {}
                });
    }

    @Override public Cursor query(Uri u, String[] p, String s, String[] a, String o) { return null; }
    @Override public String getType(Uri u) { return null; }
    @Override public Uri insert(Uri u, ContentValues v) { return null; }
    @Override public int delete(Uri u, String s, String[] a) { return 0; }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
}
