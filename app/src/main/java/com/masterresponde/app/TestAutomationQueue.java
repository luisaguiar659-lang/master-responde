package com.masterresponde.app;

import android.app.Notification;
import android.content.Context;
import android.content.SharedPreferences;

/** Compatibilidade sem fila: cada solicitação inicia seu próprio fluxo imediatamente. */
public final class TestAutomationQueue {
    private TestAutomationQueue() {}
    public static boolean enqueueMasterflix(Context c, Notification n, SharedPreferences p, String key) {
        return MasterflixBackgroundAutomation.start(c, n, p);
    }
    public static boolean enqueueStv(Context c, Notification n, SharedPreferences p, String key) {
        return StvPlusBackgroundAutomation.start(c, n, p, StvPanelConfig.getMode(c));
    }
    public static void onMasterflixFinished() {}
    public static void onStvFinished() {}
    public static int masterflixWaiting() { return 0; }
    public static int stvWaiting() { return 0; }
}
