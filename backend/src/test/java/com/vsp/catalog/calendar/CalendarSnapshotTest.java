package com.vsp.catalog.calendar;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.vsp.catalog.calendar.domain.CalendarSnapshot;
import com.vsp.catalog.calendar.domain.CalendarSnapshot.HolidayEntry;
import com.vsp.catalog.calendar.domain.CalendarSnapshot.OverrideEntry;
import com.vsp.catalog.calendar.domain.DayKind;
import com.vsp.catalog.calendar.domain.HolidayType;
import com.vsp.catalog.calendar.domain.WorkDays;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CalendarSnapshotTest {

    // 2027-02-05 Fri .. 2027-02-09 Tue = Tết; 2027-02-13 Sat = make-up working day; 2027-02-12 Fri = extra day off
    private final CalendarSnapshot cal = new CalendarSnapshot(
            "VN",
            "test",
            "Asia/Ho_Chi_Minh",
            Set.of(1, 2, 3, 4, 5),
            Map.of(
                    LocalDate.of(2027, 2, 5), new HolidayEntry("Tết", HolidayType.FULL_DAY, null),
                    LocalDate.of(2027, 2, 8), new HolidayEntry("Tết", HolidayType.FULL_DAY, null),
                    LocalDate.of(2027, 2, 9), new HolidayEntry("Tết", HolidayType.FULL_DAY, null),
                    LocalDate.of(2027, 2, 10), new HolidayEntry("Half", HolidayType.HALF_DAY, LocalTime.of(12, 0)),
                    LocalDate.of(2027, 2, 12), new HolidayEntry("Overridden", HolidayType.FULL_DAY, null)),
            Map.of(
                    LocalDate.of(2027, 2, 13), new OverrideEntry(true, "Làm bù"),
                    LocalDate.of(2027, 2, 12), new OverrideEntry(false, "Nghỉ thêm")));

    @Test
    void resolutionOrderIsOverrideThenHolidayThenWorkDays() {
        assertThat(cal.resolve(LocalDate.of(2027, 2, 13)).kind()).isEqualTo(DayKind.MAKEUP_WORKING_DAY);
        assertThat(cal.resolve(LocalDate.of(2027, 2, 12)).kind()).isEqualTo(DayKind.EXTRA_DAY_OFF);
        assertThat(cal.resolve(LocalDate.of(2027, 2, 8)).kind()).isEqualTo(DayKind.HOLIDAY);
        assertThat(cal.resolve(LocalDate.of(2027, 2, 14)).kind()).isEqualTo(DayKind.WEEKLY_DAY_OFF);
        assertThat(cal.resolve(LocalDate.of(2027, 2, 11)).kind()).isEqualTo(DayKind.WORKING_DAY);
    }

    @Test
    void halfDayIsWorkingWithCutoff() {
        var day = cal.resolve(LocalDate.of(2027, 2, 10));
        assertThat(day.working()).isTrue();
        assertThat(day.kind()).isEqualTo(DayKind.HALF_DAY);
        assertThat(day.cutoffTime()).isEqualTo(LocalTime.of(12, 0));
    }

    @Test
    void nthWorkingDayForwardAndBackward() {
        LocalDate thu = LocalDate.of(2027, 2, 4);
        assertThat(cal.nthWorkingDay(thu, 1, true, false)).isEqualTo(LocalDate.of(2027, 2, 10));
        assertThat(cal.nthWorkingDay(thu, 3, true, false)).isEqualTo(LocalDate.of(2027, 2, 13));
        assertThat(cal.nthWorkingDay(thu, 1, true, true)).isEqualTo(thu);
        assertThat(cal.nthWorkingDay(LocalDate.of(2027, 2, 10), 1, false, false))
                .isEqualTo(thu);
    }

    @Test
    void countsWorkingDaysInclusive() {
        // Feb 4..14: working = 4, 10, 11, 13
        assertThat(cal.countWorkingDays(LocalDate.of(2027, 2, 4), LocalDate.of(2027, 2, 14)))
                .isEqualTo(4);
        assertThatThrownBy(() -> cal.countWorkingDays(LocalDate.of(2027, 2, 4), LocalDate.of(2027, 2, 1)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void noWorkDaysNeverLoopsForever() {
        CalendarSnapshot empty = new CalendarSnapshot("X", null, "UTC", Set.of(), Map.of(), Map.of());
        assertThatThrownBy(() -> empty.nthWorkingDay(LocalDate.of(2027, 1, 1), 1, true, false))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void workDaysParsing() {
        assertThat(WorkDays.format(WorkDays.parse("5,1,2"))).isEqualTo("1,2,5");
        assertThatThrownBy(() -> WorkDays.parse("1,1")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> WorkDays.parse("0,8")).isInstanceOf(IllegalArgumentException.class);
    }
}
