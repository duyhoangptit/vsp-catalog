package com.vsp.catalog.setting.adapter.out.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AppSettingRepository extends JpaRepository<AppSettingEntity, Long> {

    Optional<AppSettingEntity> findByKey(String key);

    List<AppSettingEntity> findAllByOrderByKeyAsc();
}
