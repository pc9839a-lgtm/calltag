package kr.pagero.calltag;

import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.CalendarContract;
import android.provider.CalendarContract.Calendars;
import android.provider.CalendarContract.Events;
import android.provider.CallLog.Calls;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

@RunWith(AndroidJUnit4.class)
public class CallCalendarRuleTest {
    @Test
    public void matchingCallAddsOnePrivacyPreservingEventToSelectedCalendar() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        assertTrue(CallCalendarRule.hasPermissions(context));
        String account = "calltag-test-" + System.nanoTime();
        ContentValues values = new ContentValues();
        values.put(Calendars.ACCOUNT_NAME, account);
        values.put(Calendars.ACCOUNT_TYPE, CalendarContract.ACCOUNT_TYPE_LOCAL);
        values.put(Calendars.NAME, account);
        values.put(Calendars.CALENDAR_DISPLAY_NAME, "CallTag test calendar");
        values.put(Calendars.OWNER_ACCOUNT, account);
        values.put(Calendars.CALENDAR_ACCESS_LEVEL, Calendars.CAL_ACCESS_OWNER);
        values.put(Calendars.VISIBLE, 1);
        Uri insertUri = syncCalendarUri(Calendars.CONTENT_URI, account);
        Uri calendar = context.getContentResolver().insert(insertUri, values);
        assertNotNull(calendar);
        long calendarId = ContentUris.parseId(calendar);

        try {
            assertTrue(CallCalendarRule.targets(context).stream().anyMatch(target -> target.id == calendarId));
            CallCalendarRule.save(context, calendarId, CallCalendarRule.Trigger.CONNECTED, 1);
            long now = System.currentTimeMillis();
            CallCalendarRule.onCallResolved(context,
                    new CallRecord(101, "01000000001", "테스트 이름", Calls.MISSED_TYPE, now, 0));
            CallCalendarRule.onCallResolved(context,
                    new CallRecord(102, "01000000002", "테스트 이름", Calls.OUTGOING_TYPE, now - 86_400_000L, 20));
            CallRecord matching = new CallRecord(
                    103, "01000000003", "테스트 이름", Calls.OUTGOING_TYPE, now, 20);
            CallCalendarRule.onCallResolved(context, matching);
            CallCalendarRule.onCallResolved(context, matching);
            CallCalendarRule.save(context, -1, CallCalendarRule.Trigger.CONNECTED, 1);
            CallCalendarRule.onCallResolved(context,
                    new CallRecord(104, "01000000004", "테스트 이름", Calls.INCOMING_TYPE, now, 20));
            try (Cursor events = context.getContentResolver().query(
                    Events.CONTENT_URI, new String[]{Events.TITLE, Events.DESCRIPTION, Events.DTSTART},
                    Events.CALENDAR_ID + "=?", new String[]{Long.toString(calendarId)}, null)) {
                assertNotNull(events);
                assertEquals(1, events.getCount());
                assertTrue(events.moveToFirst());
                assertEquals("콜태그 후속 연락", events.getString(0));
                assertTrue(events.isNull(1));
                assertTrue(events.getLong(2) > matching.endedAt());
            }
        } finally {
            CallCalendarRule.save(context, -1, CallCalendarRule.Trigger.CONNECTED, 1);
            context.getContentResolver().delete(syncCalendarUri(calendar, account), null, null);
        }
    }

    private Uri syncCalendarUri(Uri uri, String account) {
        return uri.buildUpon()
                .appendQueryParameter(CalendarContract.CALLER_IS_SYNCADAPTER, "true")
                .appendQueryParameter(Calendars.ACCOUNT_NAME, account)
                .appendQueryParameter(Calendars.ACCOUNT_TYPE, CalendarContract.ACCOUNT_TYPE_LOCAL)
                .build();
    }
}
