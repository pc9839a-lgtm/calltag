package kr.pagero.calltag;

import android.Manifest;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.provider.CalendarContract.Calendars;
import android.provider.CalendarContract.Events;
import android.provider.CallLog.Calls;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/** Adds a follow-up to a user-selected Android calendar after a matching call. */
final class CallCalendarRule {
    private static final String PREFS = "calltag_call_calendar_v1";
    private static final String WRITABLE = Calendars.CALENDAR_ACCESS_LEVEL + ">=?";
    private static final String CONTRIBUTOR = Integer.toString(Calendars.CAL_ACCESS_CONTRIBUTOR);
    private static final long EVENT_LENGTH_MS = 15L * 60L * 1000L;

    enum Trigger {
        CONNECTED("연결된 수신·발신 통화"),
        MISSED("받지 못한 수신 전화");

        final String label;

        Trigger(String label) {
            this.label = label;
        }

        boolean matches(CallRecord call) {
            if (this == MISSED) return call.type == Calls.MISSED_TYPE;
            return call.durationSec > 0
                    && (call.type == Calls.INCOMING_TYPE || call.type == Calls.OUTGOING_TYPE);
        }
    }

    static final class Target {
        final long id;
        final String label;

        Target(long id, String label) {
            this.id = id;
            this.label = label;
        }
    }

    static final class Settings {
        final long calendarId;
        final Trigger trigger;
        final int days;
        final long activeSince;

        Settings(long calendarId, Trigger trigger, int days, long activeSince) {
            this.calendarId = calendarId;
            this.trigger = trigger;
            this.days = days;
            this.activeSince = activeSince;
        }

        boolean enabled() {
            return calendarId >= 0L;
        }

        boolean applies(CallRecord call) {
            return enabled() && call.id > 0L && call.endedAt() >= activeSince && trigger.matches(call);
        }
    }

    private CallCalendarRule() {}

    static boolean hasPermissions(Context context) {
        return context.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED
                && context.checkSelfPermission(Manifest.permission.WRITE_CALENDAR) == PackageManager.PERMISSION_GRANTED;
    }

    static List<Target> targets(Context context) {
        List<Target> result = new ArrayList<>();
        if (!hasPermissions(context)) return result;
        try (Cursor rows = context.getContentResolver().query(
                Calendars.CONTENT_URI,
                new String[]{Calendars._ID, Calendars.CALENDAR_DISPLAY_NAME, Calendars.ACCOUNT_NAME},
                WRITABLE, new String[]{CONTRIBUTOR}, Calendars.CALENDAR_DISPLAY_NAME + " ASC")) {
            while (rows != null && rows.moveToNext()) {
                String account = rows.getString(2);
                String label = rows.getString(1);
                if (label == null || label.isEmpty()) label = "캘린더 " + rows.getLong(0);
                if (account != null && !account.isEmpty() && !account.equals(label)) label += " · " + account;
                result.add(new Target(rows.getLong(0), label));
            }
        } catch (RuntimeException unavailable) {
            // Permission or calendar accounts may change while the user is on the settings page.
            result.clear();
        }
        return result;
    }

    static Settings load(Context context) {
        SharedPreferences prefs = prefs(context);
        Trigger trigger = "MISSED".equals(prefs.getString("trigger", "")) ? Trigger.MISSED : Trigger.CONNECTED;
        return new Settings(prefs.getLong("calendar", -1L), trigger,
                Math.max(1, Math.min(30, prefs.getInt("days", 1))),
                prefs.getLong("active_since", Long.MAX_VALUE));
    }

    static void save(Context context, long calendarId, Trigger trigger, int days) {
        Settings old = load(context);
        if (old.calendarId == calendarId && old.trigger == trigger && old.days == days) return;
        prefs(context).edit()
                .putLong("calendar", calendarId)
                .putString("trigger", trigger.name())
                .putInt("days", days)
                .putLong("active_since", System.currentTimeMillis())
                .remove("last_result")
                .apply();
    }

    static String lastResult(Context context) {
        return prefs(context).getString("last_result", "");
    }

    static synchronized void onCallResolved(Context context, CallRecord call) {
        Settings settings = load(context);
        if (!settings.applies(call)) return;
        if (!hasPermissions(context)) {
            setResult(context, "캘린더 권한이 꺼져 있습니다.");
            return;
        }

        // The live observer and the recovery worker can both resolve the same call.
        // Store its identity with the event so reprocessing after a crash also finds it.
        String key = "calltag://calendar-follow-up/" +
                AccountDataScope.fingerprint(call.id + ":" + call.endedAt());
        try {
            if (!calendarWritable(context, settings.calendarId)) {
                setResult(context, "저장할 캘린더를 다시 선택해주세요.");
                return;
            }
            try (Cursor existing = context.getContentResolver().query(
                    Events.CONTENT_URI, new String[]{Events._ID},
                    Events.CUSTOM_APP_PACKAGE + "=? AND " + Events.CUSTOM_APP_URI + "=? AND " + Events.DELETED + "=0",
                    new String[]{context.getPackageName(), key}, null)) {
                if (existing == null || existing.moveToFirst()) return;
            }

            Calendar due = Calendar.getInstance();
            due.setTimeInMillis(call.endedAt());
            due.add(Calendar.DAY_OF_YEAR, settings.days);
            if (due.getTimeInMillis() <= System.currentTimeMillis()) return;
            ContentValues values = new ContentValues();
            values.put(Events.CALENDAR_ID, settings.calendarId);
            values.put(Events.TITLE, "콜태그 후속 연락");
            values.put(Events.DTSTART, due.getTimeInMillis());
            values.put(Events.DTEND, due.getTimeInMillis() + EVENT_LENGTH_MS);
            values.put(Events.EVENT_TIMEZONE, due.getTimeZone().getID());
            values.put(Events.CUSTOM_APP_PACKAGE, context.getPackageName());
            values.put(Events.CUSTOM_APP_URI, key);
            Uri inserted = context.getContentResolver().insert(Events.CONTENT_URI, values);
            setResult(context, inserted == null ? "캘린더에 저장하지 못했습니다."
                    : "최근 실행 · 캘린더 일정 등록 완료");
        } catch (RuntimeException unavailable) {
            setResult(context, "캘린더에 저장하지 못했습니다. 앱 권한과 캘린더를 확인해주세요.");
        }
    }

    private static boolean calendarWritable(Context context, long calendarId) {
        try (Cursor calendar = context.getContentResolver().query(
                Calendars.CONTENT_URI, new String[]{Calendars._ID},
                Calendars._ID + "=? AND " + WRITABLE,
                new String[]{Long.toString(calendarId), CONTRIBUTOR}, null)) {
            return calendar != null && calendar.moveToFirst();
        }
    }

    private static void setResult(Context context, String message) {
        prefs(context).edit().putString("last_result", message).apply();
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(AccountDataScope.preferenceName(context, PREFS), Context.MODE_PRIVATE);
    }
}
