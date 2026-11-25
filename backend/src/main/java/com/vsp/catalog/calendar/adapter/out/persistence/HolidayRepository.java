package com.vsp.catalog.calendar.adapter.out.persistence;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HolidayRepository extends JpaRepository<HolidayEntity, Long> {

    List<HolidayEntity> findByCalendarId(Long calendarId);

    List<HolidayEntity> findByCalendarIdAndHolidayDateBetweenOrderByHolidayDateAsc(
            Long calendarId, LocalDate from, LocalDate to);

    Optional<HolidayEntity> findByCalendarIdAndHolidayDate(Long calendarId, LocalDate date);

    boolean existsByCalendarId(Long calendarId);
}
