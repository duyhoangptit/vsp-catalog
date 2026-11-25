package com.vsp.catalog.reference.adapter.out.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CurrencyRepository extends JpaRepository<CurrencyEntity, Long> {

    Optional<CurrencyEntity> findByCode(String code);

    List<CurrencyEntity> findAllByOrderBySortOrderAscCodeAsc();
}
