package kr.pagero.calltag;

import android.content.Context;

/** Used when an account is deleted to remove recent-call data saved by earlier versions. */
final class RecentCustomerCallStore {
    private RecentCustomerCallStore() {}

    static void clear(Context context) {
        context.getApplicationContext().getSharedPreferences(
                "calltag_recent_customer_calls", Context.MODE_PRIVATE).edit().clear().apply();
    }
}
