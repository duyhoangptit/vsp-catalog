package com.vsp.catalog.calendar.adapter.out.persistence;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WorkingDayOverrideRepository extends JpaRepository<WorkingDayOverrideEntity, Long> {

    List<WorkingDayOverrideEntity> findByCalendarId(Long calendarId);

    List<WorkingDayOverrideEntity> findByCalendarIdAndOverrideDateBetweenOrderByOverrideDateAsc(
            Long calendarId, LocalDate from, LocalDate to);

    Optional<WorkingDayOverrideEntity> findByCalendarIdAndOverrideDate(Long calendarId, LocalDate date);

    boolean existsByCalendarId(Long calendarId);
}
