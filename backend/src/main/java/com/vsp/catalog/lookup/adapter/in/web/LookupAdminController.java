package com.vsp.catalog.lookup.adapter.in.web;

import com.vsp.catalog.lookup.adapter.out.persistence.LookupTypeEntity;
import com.vsp.catalog.lookup.adapter.out.persistence.LookupValueEntity;
import com.vsp.catalog.lookup.application.LookupAdminService;
import com.vsp.catalog.lookup.application.LookupValueCommand;
import com.vsp.catalog.shared.web.PageResponse;
import com.vsp.catalog.shared.web.Paging;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@RestController
@RequestMapping("/api/v1/admin/lookup-types")
class LookupAdminController {

    private static final TypeReference<Map<String, Object>> ATTRS = new TypeReference<>() {};

    private final LookupAdminService admin;
    private final JsonMapper json;

    LookupAdminController(LookupAdminService admin, JsonMapper json) {
        this.admin = admin;
        this.json = json;
    }

    record TypeView(
            Long id,
            String code,
            String name,
            String description,
            boolean system,
            boolean hierarchical,
            long version,
            Instant updatedAt,
            String updatedBy) {
        static TypeView of(LookupTypeEntity e) {
            return new TypeView(
                    e.getId(),
                    e.getCode(),
                    e.getName(),
                    e.getDescription(),
                    e.isSystem(),
                    e.isHierarchical(),
                    e.getVersion(),
                    e.getUpdatedAt(),
                    e.getUpdatedBy());
        }
    }

    record CreateType(
            @NotBlank @Pattern(regexp = "^[A-Z][A-Z0-9_]{1,49}$")
            String code,

            @NotBlank @Size(max = 150) String name,
            @Size(max = 500) String description,
            Boolean system,
            Boolean hierarchical) {}

    record UpdateType(
            @NotNull Long version,
            @NotBlank @Size(max = 150) String name,
            @Size(max = 500) String description,
            Boolean system,
            Boolean hierarchical) {}

    record ValueView(
            Long id,
            Long typeId,
            String code,
            String labelVi,
            String labelEn,
            String description,
            Long parentId,
            int sortOrder,
            boolean active,
            LocalDate effectiveFrom,
            LocalDate effectiveTo,
            Map<String, Object> attributes,
            long version,
            Instant updatedAt,
            String updatedBy) {}

    record ValueRequest(
            Long version,

            @Pattern(regexp = "^[A-Za-z0-9][A-Za-z0-9_.\\-]{0,99}$")
            String code,

            @NotBlank @Size(max = 255) String labelVi,
            @Size(max = 255) String labelEn,
            @Size(max = 500) String description,
            Long parentId,
            Integer sortOrder,
            Boolean active,
            LocalDate effectiveFrom,
            LocalDate effectiveTo,
            Map<String, Object> attributes) {
        LookupValueCommand command() {
            return new LookupValueCommand(
                    labelVi, labelEn, description, parentId, sortOrder, active, effectiveFrom, effectiveTo, attributes);
        }
    }

    @GetMapping
    List<TypeView> types() {
        return admin.listTypes().stream().map(TypeView::of).toList();
    }

    @GetMapping("/{id}")
    TypeView type(@PathVariable long id) {
        return TypeView.of(admin.getType(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    TypeView createType(@Valid @RequestBody CreateType req) {
        return TypeView.of(admin.createType(
                req.code(), req.name(), req.description(), isTrue(req.system()), isTrue(req.hierarchical())));
    }

    @PutMapping("/{id}")
    TypeView updateType(@PathVariable long id, @Valid @RequestBody UpdateType req) {
        return TypeView.of(admin.updateType(
                id, req.version(), req.name(), req.description(), isTrue(req.system()), isTrue(req.hierarchical())));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteType(@PathVariable long id, @RequestParam long version) {
        admin.deleteType(id, version);
    }

    @GetMapping("/{typeId}/values")
    PageResponse<ValueView> values(
            @PathVariable long typeId,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return PageResponse.of(
                admin.searchValues(typeId, q, Paging.of(page, size, Sort.by("sortOrder", "code"))), this::view);
    }

    @PostMapping("/{typeId}/values")
    @ResponseStatus(HttpStatus.CREATED)
    ValueView createValue(@PathVariable long typeId, @Valid @RequestBody ValueRequest req) {
        if (req.code() == null) {
            throw com.vsp.catalog.shared.web.CatalogException.field("code", "is required");
        }
        return view(admin.createValue(typeId, req.code(), req.command()));
    }

    @GetMapping("/values/{id}")
    ValueView value(@PathVariable long id) {
        return view(admin.getValue(id));
    }

    @PutMapping("/values/{id}")
    ValueView updateValue(@PathVariable long id, @Valid @RequestBody ValueRequest req) {
        if (req.version() == null) {
            throw com.vsp.catalog.shared.web.CatalogException.field("version", "is required");
        }
        return view(admin.updateValue(id, req.version(), req.command()));
    }

    @DeleteMapping("/values/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteValue(@PathVariable long id, @RequestParam long version) {
        admin.deleteValue(id, version);
    }

    private ValueView view(LookupValueEntity e) {
        return new ValueView(
                e.getId(),
                e.getTypeId(),
                e.getCode(),
                e.getLabelVi(),
                e.getLabelEn(),
                e.getDescription(),
                e.getParentId(),
                e.getSortOrder(),
                e.isActive(),
                e.getEffectiveFrom(),
                e.getEffectiveTo(),
                json.readValue(e.getAttributes(), ATTRS),
                e.getVersion(),
                e.getUpdatedAt(),
                e.getUpdatedBy());
    }

    private static boolean isTrue(Boolean b) {
        return Boolean.TRUE.equals(b);
    }
}
