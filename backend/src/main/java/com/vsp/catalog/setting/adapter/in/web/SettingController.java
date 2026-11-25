package com.vsp.catalog.setting.adapter.in.web;

import com.vsp.catalog.setting.application.SettingService;
import com.vsp.catalog.setting.domain.Setting;
import com.vsp.catalog.setting.domain.ValueType;
import com.vsp.catalog.shared.security.CatalogPermissions;
import com.vsp.catalog.shared.web.CatalogException;
import com.vsp.catalog.shared.web.CurrentCaller;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
class SettingController {

    private final SettingService settings;
    private final CurrentCaller caller;

    SettingController(SettingService settings, CurrentCaller caller) {
        this.settings = settings;
        this.caller = caller;
    }

    record SettingRequest(
            Long version,
            @Pattern(regexp = "^[a-z][a-z0-9_.\\-]{1,149}$") String key,
            @NotNull String value,
            ValueType valueType,
            @Size(max = 500) String description,
            Boolean publicSetting) {
        boolean isPublic() {
            return Boolean.TRUE.equals(publicSetting);
        }
    }

    /** Without catalog.setting.view only public settings are visible; a private key answers 404 (no existence leak). */
    @GetMapping("/api/v1/settings")
    List<Setting> list(@RequestParam(required = false) String prefix) {
        boolean admin = caller.has(CatalogPermissions.SETTING_VIEW, CatalogPermissions.SETTING_MANAGE);
        return settings.all().stream()
                .filter(s -> admin || s.publicSetting())
                .filter(s -> prefix == null || s.key().startsWith(prefix))
                .toList();
    }

    @GetMapping("/api/v1/settings/{key}")
    Setting get(@PathVariable String key) {
        boolean admin = caller.has(CatalogPermissions.SETTING_VIEW, CatalogPermissions.SETTING_MANAGE);
        return settings.find(key)
                .filter(s -> admin || s.publicSetting())
                .orElseThrow(() -> CatalogException.notFound("Setting", key));
    }

    @PostMapping("/api/v1/admin/settings")
    @ResponseStatus(HttpStatus.CREATED)
    Setting create(@Valid @RequestBody SettingRequest r) {
        if (r.key() == null) {
            throw CatalogException.field("key", "is required");
        }
        return settings.create(r.key(), r.value(), r.valueType(), r.description(), r.isPublic());
    }

    @PutMapping("/api/v1/admin/settings/{id}")
    Setting update(@PathVariable long id, @Valid @RequestBody SettingRequest r) {
        if (r.version() == null) {
            throw CatalogException.field("version", "is required");
        }
        return settings.update(id, r.version(), r.value(), r.valueType(), r.description(), r.isPublic());
    }

    @DeleteMapping("/api/v1/admin/settings/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable long id, @RequestParam long version) {
        settings.delete(id, version);
    }
}
