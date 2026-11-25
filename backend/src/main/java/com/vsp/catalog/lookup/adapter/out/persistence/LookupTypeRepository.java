package com.vsp.catalog.lookup.adapter.out.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LookupTypeRepository extends JpaRepository<LookupTypeEntity, Long> {

    Optional<LookupTypeEntity> findByCode(String code);

    boolean existsByCode(String code);

    List<LookupTypeEntity> findAllByOrderByCodeAsc();
}
