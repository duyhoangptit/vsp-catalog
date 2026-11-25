package com.vsp.catalog.lookup.adapter.out.persistence;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** {@code search}: pass {@code q} lower-cased, "" = no filter. */
public interface LookupValueRepository extends JpaRepository<LookupValueEntity, Long> {

    List<LookupValueEntity> findByTypeIdOrderBySortOrderAscCodeAsc(Long typeId);

    Optional<LookupValueEntity> findByTypeIdAndCode(Long typeId, String code);

    List<LookupValueEntity> findByIdIn(Collection<Long> ids);

    boolean existsByTypeId(Long typeId);

    boolean existsByParentId(Long parentId);

    @Query("""
            select v from LookupValueEntity v
            where v.typeId = :typeId
              and (lower(v.code) like concat('%', :q, '%') or lower(v.labelVi) like concat('%', :q, '%'))
            """)
    Page<LookupValueEntity> search(@Param("typeId") Long typeId, @Param("q") String q, Pageable pageable);
}
