package com.vsp.catalog.calendar.adapter.out.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WorkingCalendarRepository extends JpaRepository<WorkingCalendarEntity, Long> {

    Optional<WorkingCalendarEntity> findByCode(String code);

    boolean existsByCode(String code);

    List<WorkingCalendarEntity> findAllByOrderByCodeAsc();
}
