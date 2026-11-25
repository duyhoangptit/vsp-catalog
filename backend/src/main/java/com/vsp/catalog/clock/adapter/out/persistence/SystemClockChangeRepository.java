package com.vsp.catalog.clock.adapter.out.persistence;

import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SystemClockChangeRepository extends JpaRepository<SystemClockChangeEntity, Long> {

    Optional<SystemClockChangeEntity> findFirstByOrderByIdDesc();

    Page<SystemClockChangeEntity> findAllByOrderByIdDesc(Pageable pageable);
}
