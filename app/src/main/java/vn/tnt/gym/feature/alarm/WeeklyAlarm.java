package vn.tnt.gym.feature.alarm;

import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.util.Set;

final class WeeklyAlarm {
    private WeeklyAlarm() {}

    static ZonedDateTime next(ZonedDateTime now, int minute, Set<Integer> weekdays) {
        LocalTime time = LocalTime.of(minute / 60, minute % 60);
        for (int offset = 0; offset <= 7; offset++) {
            ZonedDateTime candidate = now.toLocalDate().plusDays(offset).atTime(time).atZone(now.getZone());
            if (weekdays.contains(candidate.getDayOfWeek().getValue()) && candidate.isAfter(now)) {
                return candidate;
            }
        }
        throw new IllegalArgumentException("Chọn ít nhất một thứ trong tuần.");
    }
}
