package com.vsp.catalog.setting.application;

import com.vsp.catalog.setting.adapter.out.persistence.AppSettingEntity;
import com.vsp.catalog.setting.adapter.out.persistence.AppSettingRepository;
import com.vsp.catalog.setting.domain.Setting;
import com.vsp.catalog.setting.domain.ValueType;
import com.vsp.catalog.shared.infra.CacheNames;
import com.vsp.catalog.shared.infra.SnapshotCache;
import com.vsp.catalog.shared.web.CatalogException;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Service
public class SettingService {

    private static final TypeReference<List<Setting>> LIST = new TypeReference<>() {};

    private final AppSettingRepository repo;
    private final SnapshotCache cache;
    private final JsonMapper json;

    public SettingService(AppSettingRepository repo, SnapshotCache cache, JsonMapper json) {
        this.repo = repo;
        this.cache = cache;
        this.json = json;
    }

    public List<Setting> all() {
        return cache.get(
                CacheNames.SETTINGS,
                CacheNames.ALL_KEY,
                LIST,
                () -> repo.findAllByOrderByKeyAsc().stream()
                        .map(SettingService::view)
                        .toList());
    }

    public Optional<Setting> find(String key) {
        return all().stream().filter(s -> s.key().equals(key)).findFirst();
    }

    @Transactional
    public Setting create(String key, String value, ValueType type, String description, boolean isPublic) {
        if (repo.findByKey(key).isPresent()) {
            throw CatalogException.duplicate("Setting", key);
        }
        AppSettingEntity e = new AppSettingEntity(key);
        apply(e, value, type, description, isPublic);
        cache.invalidate(CacheNames.SETTINGS, CacheNames.ALL_KEY);
        return view(repo.saveAndFlush(e));
    }

    @Transactional
    public Setting update(long id, long version, String value, ValueType type, String description, boolean isPublic) {
        AppSettingEntity e = repo.findById(id).orElseThrow(() -> CatalogException.notFound("Setting", id));
        e.checkVersion(version);
        apply(e, value, type, description, isPublic);
        cache.invalidate(CacheNames.SETTINGS, CacheNames.ALL_KEY);
        return view(repo.saveAndFlush(e));
    }

    @Transactional
    public void delete(long id, long version) {
        AppSettingEntity e = repo.findById(id).orElseThrow(() -> CatalogException.notFound("Setting", id));
        e.checkVersion(version);
        e.markDeleted();
        repo.saveAndFlush(e);
        cache.invalidate(CacheNames.SETTINGS, CacheNames.ALL_KEY);
    }

    private void apply(AppSettingEntity e, String value, ValueType type, String description, boolean isPublic) {
        ValueType t = type == null ? ValueType.STRING : type;
        String problem = t.validate(value, json);
        if (problem != null) {
            throw CatalogException.field("value", problem);
        }
        e.update(value, t, description, isPublic);
    }

    static Setting view(AppSettingEntity e) {
        return new Setting(
                e.getId(),
                e.getKey(),
                e.getValue(),
                e.getValueType(),
                e.getDescription(),
                e.isPublicSetting(),
                e.getVersion(),
                e.getUpdatedAt(),
                e.getUpdatedBy());
    }
}
