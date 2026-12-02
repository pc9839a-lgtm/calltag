package kr.pagero.calltag;

import android.Manifest;
import android.app.role.RoleManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;

public final class SetupRequirements {
    private static final String PREFS = "calltag_required_setup";
    private static final String KEY_INITIAL_FLOW_COMPLETED = "initial_permission_flow_completed";
    private static final String KEY_OVERLAY_TEST_PASSED = "overlay_test_passed";

    private SetupRequirements() {}

    public static boolean hasContacts(Context context) {
        return context.checkSelfPermission(Manifest.permission.READ_CONTACTS)
                == PackageManager.PERMISSION_GRANTED;
    }

    /** Legacy migration permission only. It is no longer required for normal CallTag use. */
    public static boolean hasContactWrite(Context context) {
        return context.checkSelfPermission(Manifest.permission.WRITE_CONTACTS)
                == PackageManager.PERMISSION_GRANTED;
    }

    public static boolean hasNotifications(Context context) {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
                || context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED;
    }

    public static boolean popupNotificationReady(Context context) {
        return hasNotifications(context);
    }

    public static boolean isScreeningRoleAvailable(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false;
        RoleManager manager = (RoleManager) context.getSystemService(Context.ROLE_SERVICE);
        return manager != null && manager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING);
    }

    public static boolean hasScreeningRole(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false;
        RoleManager manager = (RoleManager) context.getSystemService(Context.ROLE_SERVICE);
        return manager != null
                && manager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)
                && manager.isRoleHeld(RoleManager.ROLE_CALL_SCREENING);
    }

    /**
     * Re-checks the user-selected caller-ID role every time the app returns to foreground.
     * OEM settings can revoke this role without changing CallTag runtime permissions.
     */
    public static void refreshScreeningRoleState(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return;
        boolean available = isScreeningRoleAvailable(context);
        boolean held = available && hasScreeningRole(context);
        boolean changed = SettingsStore.updateScreeningRoleState(context, held);

        if (!available) {
            SettingsStore.setCallerScreeningStatus(context,
                    "이 기기에서는 발신자 정보 역할을 제공하지 않습니다. 통화 후 고객관리는 계속 사용할 수 있습니다.");
            return;
        }
        if (!held && initialFlowCompleted(context)) {
            SettingsStore.setCallerScreeningStatus(context,
                    "발신자 정보 역할이 꺼져 있습니다. 설정에서 다시 켜면 수신 시 고객명·최근 메모를 표시합니다.");
            if (changed) {
                CrashTelemetryStore.record(context, "caller_screening_role", "role_lost", "");
            }
            return;
        }
        if (held && changed) {
            SettingsStore.setCallerScreeningStatus(context,
                    "발신자 정보 역할이 다시 켜졌습니다. 수신 고객정보 표시가 준비되었습니다.");
            CrashTelemetryStore.record(context, "caller_screening_role", "role_restored", "");
        }
    }

    public static boolean screeningRoleNeedsAttention(Context context) {
        return isScreeningRoleAvailable(context) && !hasScreeningRole(context);
    }

    public static boolean hasOverlay(Context context) {
        return CallerOverlayManager.canShow(context);
    }

    /** Compact overlay is preferred; a ready high-priority notification is the fallback. */
    public static boolean hasPostCallPopup(Context context) {
        return hasOverlay(context)
                || CallPopupNotificationManager.isPopupReady(
                        context, CallPopupNotificationManager.POST_CALL_CHANNEL_ID);
    }

    public static boolean initialFlowCompleted(Context context) {
        return preferences(context).getBoolean(KEY_INITIAL_FLOW_COMPLETED, false);
    }

    public static void markInitialFlowCompleted(Context context) {
        preferences(context).edit().putBoolean(KEY_INITIAL_FLOW_COMPLETED, true).apply();
    }

    public static void clearInitialFlow(Context context) {
        preferences(context).edit().putBoolean(KEY_INITIAL_FLOW_COMPLETED, false).apply();
    }

    public static boolean overlayTestPassed(Context context) {
        return preferences(context).getBoolean(KEY_OVERLAY_TEST_PASSED, false);
    }

    public static void markOverlayTestPassed(Context context) {
        preferences(context).edit().putBoolean(KEY_OVERLAY_TEST_PASSED, true).apply();
    }

    public static void clearOverlayTest(Context context) {
        preferences(context).edit().putBoolean(KEY_OVERLAY_TEST_PASSED, false).apply();
    }

    public static void invalidateTestWhenPrerequisitesMissing(Context context) {
        if (!hasOverlay(context) || !hasScreeningRole(context)) clearOverlayTest(context);
    }

    private static SharedPreferences preferences(Context context) {
        return context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
}
