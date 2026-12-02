package kr.pagero.calltag;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public final class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (context == null || intent == null) return;
        String action = intent.getAction();
        if (!Intent.ACTION_BOOT_COMPLETED.equals(action)
                && !Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) return;
        Context app = context.getApplicationContext();
        boolean packageReplaced = Intent.ACTION_MY_PACKAGE_REPLACED.equals(action);
        String recoveryTrigger = packageReplaced
                ? MessageRecoveryManager.TRIGGER_PACKAGE_REPLACED
                : MessageRecoveryManager.TRIGGER_BOOT;
        String integrityTrigger = packageReplaced
                ? DataIntegrityManager.TRIGGER_PACKAGE_REPLACED
                : DataIntegrityManager.TRIGGER_BOOT;

        PendingResult pendingResult = goAsync();
        new Thread(() -> {
            try {
                MessageAutomationStore.ensureDefaults(app);
                MessageRecoveryManager.recoverNow(app, recoveryTrigger);
                DataIntegrityManager.recoverNow(app, integrityTrigger);
                CallTagSyncWorkScheduler.reconcile(app);
                CallTagSyncWorkScheduler.enqueueImmediate(
                        app,
                        packageReplaced ? "package_replaced" : "boot");

            } finally {
                pendingResult.finish();
            }
        }, "calltag-boot-recovery").start();
    }
}
