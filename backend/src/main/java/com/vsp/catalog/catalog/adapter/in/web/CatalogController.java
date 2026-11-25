package com.vsp.catalog.catalog.adapter.in.web;

import com.vsp.catalog.catalog.application.CatalogQueryService;
import com.vsp.catalog.catalog.application.TypeSnapshot;
import com.vsp.catalog.shared.spi.CatalogItem;
import com.vsp.catalog.shared.spi.CatalogTypeInfo;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.WebRequest;

/**
 * One call loads every dropdown a screen needs:
 * {@code GET /api/v1/catalog/items?types=GENDER,BANK,PROVINCE}. Responses carry an ETag; send it back as
 * {@code If-None-Match} to get {@code 304} while nothing changed.
 */
@RestController
@RequestMapping("/api/v1/catalog")
class CatalogController {

    private static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final CatalogQueryService query;
    private final Clock clock;

    CatalogController(CatalogQueryService query, Clock clock) {
        this.query = query;
        this.clock = clock;
    }

    record ItemView(
            String code,
            String label,
            String labelVi,
            String labelEn,
            String parentType,
            String parentCode,
            int sortOrder,
            boolean active,
            LocalDate effectiveFrom,
            LocalDate effectiveTo,
            Map<String, Object> attributes) {

        static ItemView of(CatalogItem i, boolean english) {
            String label = english && i.labelEn() != null ? i.labelEn() : i.labelVi();
            return new ItemView(
                    i.code(),
                    label,
                    i.labelVi(),
                    i.labelEn(),
                    i.parentType(),
                    i.parentCode(),
                    i.sortOrder(),
                    i.active(),
                    i.effectiveFrom(),
                    i.effectiveTo(),
                    i.attributes());
        }
    }

    record TypeItems(int count, List<ItemView> items) {}

    record ItemsResponse(LocalDate asOf, Map<String, TypeItems> types) {}

    @GetMapping("/types")
    List<CatalogTypeInfo> types() {
        return query.types();
    }

    /**
     * @param types comma separated catalog type codes
     * @param parentCode keep only children of this parent (cascading dropdowns)
     * @param includeInactive also return inactive / out-of-window items (admin screens)
     * @param date evaluate effective windows on this date (default: today, Asia/Ho_Chi_Minh)
     * @param lang {@code vi} (default) or {@code en}: which label goes into {@code label}
     */
    @GetMapping("/items")
    ResponseEntity<ItemsResponse> items(
            @RequestParam String types,
            @RequestParam(name = "parent_code", required = false) String parentCode,
            @RequestParam(name = "include_inactive", defaultValue = "false") boolean includeInactive,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(defaultValue = "vi") String lang,
            WebRequest request) {
        List<String> requested = Arrays.stream(types.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(s -> s.toUpperCase(Locale.ROOT))
                .distinct()
                .toList();
        LocalDate day = date == null ? LocalDate.now(clock.withZone(DEFAULT_ZONE)) : date;
        boolean english = "en".equalsIgnoreCase(lang);
        Map<String, TypeSnapshot> snapshots = query.snapshots(requested);

        StringBuilder tag = new StringBuilder();
        snapshots
                .values()
                .forEach(s -> tag.append(s.type()).append('=').append(s.etag()).append(';'));
        tag.append(parentCode)
                .append('|')
                .append(includeInactive)
                .append('|')
                .append(english)
                .append('|')
                .append(day.format(DateTimeFormatter.ISO_LOCAL_DATE));
        String etag = "\"" + CatalogQueryService.sha256(tag.toString()) + "\"";
        if (request.checkNotModified(etag)) {
            return null;
        }

        Map<String, TypeItems> out = new LinkedHashMap<>();
        snapshots.forEach((type, snap) -> {
            List<ItemView> items = snap.items().stream()
                    .filter(i -> includeInactive || i.isAvailableOn(day))
                    .filter(i -> parentCode == null || parentCode.equals(i.parentCode()))
                    .map(i -> ItemView.of(i, english))
                    .toList();
            out.put(type, new TypeItems(items.size(), items));
        });
        return ResponseEntity.ok()
                .eTag(etag)
                .cacheControl(CacheControl.noCache())
                .body(new ItemsResponse(day, out));
    }
}
