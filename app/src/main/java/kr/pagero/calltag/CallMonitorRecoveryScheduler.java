package kr.pagero.calltag;

import android.content.Context;

import androidx.work.WorkManager;


/** Cancels call recovery work persisted by previous versions. */
public final class CallMonitorRecoveryScheduler {
    private static final String PERIODIC_NAME = "calltag_call_monitor_recovery";
    private static final String IMMEDIATE_NAME = "calltag_call_monitor_recovery_now";

    private CallMonitorRecoveryScheduler() {}

    public static void cancel(Context context) {
        if (context == null) return;
        WorkManager manager = WorkManager.getInstance(context.getApplicationContext());
        manager.cancelUniqueWork(PERIODIC_NAME);
        manager.cancelUniqueWork(IMMEDIATE_NAME);
    }
}
