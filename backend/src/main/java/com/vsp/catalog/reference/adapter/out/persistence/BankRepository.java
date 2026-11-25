package com.vsp.catalog.reference.adapter.out.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BankRepository extends JpaRepository<BankEntity, Long> {

    Optional<BankEntity> findByCode(String code);

    List<BankEntity> findAllByOrderBySortOrderAscCodeAsc();

    Optional<BankEntity> findByNapasBin(String napasBin);

    Optional<BankEntity> findByCitadCode(String citadCode);
}
