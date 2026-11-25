package com.vsp.catalog.reference.adapter.out.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CountryRepository extends JpaRepository<CountryEntity, Long> {

    Optional<CountryEntity> findByCode(String code);

    List<CountryEntity> findAllByOrderBySortOrderAscCodeAsc();
}
