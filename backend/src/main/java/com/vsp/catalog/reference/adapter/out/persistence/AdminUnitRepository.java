package com.vsp.catalog.reference.adapter.out.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AdminUnitRepository extends JpaRepository<AdminUnitEntity, Long> {

    Optional<AdminUnitEntity> findByCode(String code);

    List<AdminUnitEntity> findAllByOrderBySortOrderAscCodeAsc();

    boolean existsByParentId(Long parentId);
}
