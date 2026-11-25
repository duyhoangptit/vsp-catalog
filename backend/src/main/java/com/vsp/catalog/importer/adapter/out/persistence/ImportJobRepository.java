package com.vsp.catalog.importer.adapter.out.persistence;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ImportJobRepository extends JpaRepository<ImportJobEntity, Long> {

    Page<ImportJobEntity> findAllByOrderByCreatedAtDesc(Pageable pageable);
}
