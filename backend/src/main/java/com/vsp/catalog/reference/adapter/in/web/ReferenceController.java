package com.vsp.catalog.reference.adapter.in.web;

import com.vsp.catalog.reference.application.ReferenceAdminService;
import com.vsp.catalog.reference.application.ReferenceQueryService;
import com.vsp.catalog.reference.domain.ReferenceViews.AdminUnit;
import com.vsp.catalog.reference.domain.ReferenceViews.Bank;
import com.vsp.catalog.reference.domain.ReferenceViews.Country;
import com.vsp.catalog.reference.domain.ReferenceViews.Currency;
import com.vsp.catalog.shared.storage.ObjectStorage;
import com.vsp.catalog.shared.web.CatalogException;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Typed reads of reference data for services (all fields, lookups by business key). */
@RestController
@RequestMapping("/api/v1")
class ReferenceController {

    private static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");

    private final ReferenceQueryService query;
    private final ReferenceAdminService admin;
    private final ObjectStorage storage;
    private final Clock clock;

    ReferenceController(ReferenceQueryService query, ReferenceAdminService admin, ObjectStorage storage, Clock clock) {
        this.query = query;
        this.admin = admin;
        this.storage = storage;
        this.clock = clock;
    }

    @GetMapping("/countries")
    List<Country> countries(@RequestParam(name = "include_inactive", defaultValue = "false") boolean all) {
        return query.countries().stream().filter(c -> all || c.active()).toList();
    }

    @GetMapping("/currencies")
    List<Currency> currencies(@RequestParam(name = "include_inactive", defaultValue = "false") boolean all) {
        return query.currencies().stream().filter(c -> all || c.active()).toList();
    }

    @GetMapping("/banks")
    List<Bank> banks(@RequestParam(name = "include_inactive", defaultValue = "false") boolean all) {
        return query.banks().stream().filter(b -> all || b.active()).toList();
    }

    @GetMapping("/banks/{code}")
    Bank bank(@PathVariable String code) {
        return query.bank(code);
    }

    @GetMapping("/banks/by-bin/{bin}")
    Bank bankByBin(@PathVariable String bin) {
        return query.bankByBin(bin).orElseThrow(() -> CatalogException.notFound("Bank with BIN", bin));
    }

    @GetMapping("/banks/by-citad/{citad}")
    Bank bankByCitad(@PathVariable String citad) {
        return query.bankByCitad(citad).orElseThrow(() -> CatalogException.notFound("Bank with CITAD code", citad));
    }

    /** Public (no token): referenced from {@code <img>}; immutable per key, so cacheable for a day. */
    @GetMapping("/banks/{code}/logo")
    ResponseEntity<InputStreamResource> logo(@PathVariable String code) {
        String key = admin.logoKey(code);
        if (key == null) {
            throw CatalogException.notFound("Bank logo", code);
        }
        ObjectStorage.StoredObject obj =
                storage.get(key).orElseThrow(() -> CatalogException.notFound("Bank logo", code));
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(Duration.ofDays(1)).cachePublic())
                .eTag(key.substring(key.lastIndexOf('/') + 1))
                .contentType(
                        obj.contentType() == null
                                ? MediaType.APPLICATION_OCTET_STREAM
                                : MediaType.parseMediaType(obj.contentType()))
                .contentLength(obj.size())
                .body(new InputStreamResource(obj.content()));
    }

    @GetMapping("/admin-units/provinces")
    List<AdminUnit> provinces(@RequestParam(name = "include_inactive", defaultValue = "false") boolean all) {
        LocalDate today = LocalDate.now(clock.withZone(VN));
        return query.adminUnits().stream()
                .filter(u -> ReferenceAdminService.PROVINCE.equals(u.level()))
                .filter(u -> all || u.isAvailableOn(today))
                .toList();
    }

    @GetMapping("/admin-units/provinces/{code}/wards")
    List<AdminUnit> wards(
            @PathVariable String code, @RequestParam(name = "include_inactive", defaultValue = "false") boolean all) {
        LocalDate today = LocalDate.now(clock.withZone(VN));
        return query.adminUnits().stream()
                .filter(u -> code.equals(u.parentCode()))
                .filter(u -> all || u.isAvailableOn(today))
                .toList();
    }
}
