package io.github.bgizdov.firestore.mapper.util;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Calendar;
import java.util.Date;
import java.util.GregorianCalendar;

import static org.assertj.core.api.Assertions.assertThat;

class DateHelpersTest {

    private static final long MARCH_15_2020_UTC = 1_584_230_400_000L;

    @Test
    void dateHelperConvertsAtUtc() {
        assertThat(DateHelper.toDate(LocalDate.of(2020, 3, 15))).isEqualTo(new Date(MARCH_15_2020_UTC));
        assertThat(DateHelper.toDate(LocalDateTime.of(2020, 3, 15, 13, 45, 59)))
                .isEqualTo(new Date(MARCH_15_2020_UTC + (13 * 3600 + 45 * 60 + 59) * 1000L));
        assertThat(DateHelper.toLocalDate(new Date(MARCH_15_2020_UTC + 23 * 3600_000L))).isEqualTo(LocalDate.of(2020, 3, 15));
        assertThat(DateHelper.toLocalDateTime(new Date(0))).isEqualTo(LocalDateTime.of(1970, 1, 1, 0, 0));
        assertThat(DateHelper.toLocalDateTime(new Date(MARCH_15_2020_UTC + 1500)))
                .isEqualTo(LocalDateTime.of(2020, 3, 15, 0, 0, 1, 500_000_000));
    }

    @Test
    void dateUtilTruncatesToLocalMidnight() {
        final Date moment = new GregorianCalendar(2020, Calendar.MARCH, 15, 13, 45, 59).getTime();
        final Date withMillis = new Date(moment.getTime() + 123);

        final Date expected = new GregorianCalendar(2020, Calendar.MARCH, 15, 0, 0, 0).getTime();
        assertThat(DateUtil.getDateWithoutTime(withMillis)).isEqualTo(expected);
        assertThat(DateUtil.getCalWithoutTime(withMillis).getTime()).isEqualTo(expected);
        assertThat(DateUtil.getDateWithoutTime(null)).isNull();
        assertThat(DateUtil.getCalWithoutTime(null)).isNull();
    }

    @Test
    void dateUtilCalendarHelpers() {
        final Date moment = new GregorianCalendar(2020, Calendar.MARCH, 15, 13, 45, 59).getTime();

        assertThat(DateUtil.toCalendar(moment).getTime()).isEqualTo(moment);
        assertThat(DateUtil.toCalendar(null)).isNull();

        final Calendar calendar = new GregorianCalendar(2020, Calendar.MARCH, 15, 13, 45, 59);
        calendar.set(Calendar.MILLISECOND, 321);
        DateUtil.clipToStartOfHour(calendar);
        assertThat(calendar.getTime()).isEqualTo(new GregorianCalendar(2020, Calendar.MARCH, 15, 13, 0, 0).getTime());
        DateUtil.clipToStartOfHour(null);
    }
}
