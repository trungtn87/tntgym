package vn.tnt.gym.feature.alarm;

import java.time.ZonedDateTime;
import java.util.Collections;
import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class WeeklyAlarmTest {
    @Test public void includesSundayAndRollsForwardAfterTheAlarm() {
        ZonedDateTime sunday = ZonedDateTime.parse("2026-12-13T06:00:00+07:00[Asia/Ho_Chi_Minh]");
        assertEquals(sunday, WeeklyAlarm.next(sunday.minusMinutes(1), 360, Collections.singleton(7)));
        assertEquals(sunday.plusWeeks(1), WeeklyAlarm.next(sunday, 360, Collections.singleton(7)));
        assertEquals(sunday.plusDays(1), WeeklyAlarm.next(sunday, 360, Collections.singleton(1)));
    }

    @Test(expected = IllegalArgumentException.class)
    public void requiresASelectedWeekday() {
        WeeklyAlarm.next(ZonedDateTime.now(), 360, Collections.emptySet());
    }
}
