package com.vsp.catalog.reference.adapter.in.web;

import com.vsp.catalog.reference.application.ReferenceAdminService;
import com.vsp.catalog.reference.application.ReferenceCommands.AdminUnitCmd;
import com.vsp.catalog.reference.application.ReferenceCommands.BankCmd;
import com.vsp.catalog.reference.application.ReferenceCommands.CountryCmd;
import com.vsp.catalog.reference.application.ReferenceCommands.CurrencyCmd;
import com.vsp.catalog.reference.application.ReferenceQueryService;
import com.vsp.catalog.reference.domain.ReferenceViews.AdminUnit;
import com.vsp.catalog.reference.domain.ReferenceViews.Bank;
import com.vsp.catalog.reference.domain.ReferenceViews.Country;
import com.vsp.catalog.reference.domain.ReferenceViews.Currency;
import com.vsp.catalog.shared.web.CatalogException;
import com.vsp.catalog.shared.web.PageResponse;
import com.vsp.catalog.shared.web.Paging;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.function.Predicate;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/admin")
class ReferenceAdminController {

    private final ReferenceAdminService admin;
    private final ReferenceQueryService query;

    ReferenceAdminController(ReferenceAdminService admin, ReferenceQueryService query) {
        this.admin = admin;
        this.query = query;
    }

    // ── requests ─────────────────────────────────────────────────────────────

    record CountryRequest(
            Long version,
            @Pattern(regexp = "^[A-Z]{2}$") String code,
            @NotBlank @Pattern(regexp = "^[A-Z]{3}$") String alpha3,
            @Pattern(regexp = "^[0-9]{3}$") String numericCode,
            @NotBlank @Size(max = 150) String nameVi,
            @NotBlank @Size(max = 150) String nameEn,
            @Size(max = 10) String phoneCode,
            Integer sortOrder,
            Boolean active) {
        CountryCmd cmd() {
            return new CountryCmd(alpha3, numericCode, nameVi, nameEn, phoneCode, orZero(sortOrder), orTrue(active));
        }
    }

    record CurrencyRequest(
            Long version,
            @Pattern(regexp = "^[A-Z]{3}$") String code,
            @Pattern(regexp = "^[0-9]{3}$") String numericCode,
            @NotBlank @Size(max = 150) String nameVi,
            @NotBlank @Size(max = 150) String nameEn,
            @Size(max = 10) String symbol,
            Integer minorUnit,
            Integer sortOrder,
            Boolean active) {
        CurrencyCmd cmd() {
            return new CurrencyCmd(
                    numericCode,
                    nameVi,
                    nameEn,
                    symbol,
                    minorUnit == null ? 2 : minorUnit,
                    orZero(sortOrder),
                    orTrue(active));
        }
    }

    record BankRequest(
            Long version,
            @Pattern(regexp = "^[A-Z0-9_]{2,20}$") String code,
            @NotBlank @Size(max = 50) String shortName,
            @NotBlank @Size(max = 255) String nameVi,
            @Size(max = 255) String nameEn,
            @Pattern(regexp = "^[0-9]{6,8}$") String napasBin,
            @Pattern(regexp = "^[0-9]{8,12}$") String citadCode,

            @Pattern(regexp = "^[A-Za-z]{6}[A-Za-z0-9]{2}([A-Za-z0-9]{3})?$")
            String swiftCode,

            Integer sortOrder,
            Boolean active) {
        BankCmd cmd() {
            return new BankCmd(
                    shortName, nameVi, nameEn, napasBin, citadCode, swiftCode, orZero(sortOrder), orTrue(active));
        }
    }

    record AdminUnitRequest(
            Long version,
            @Pattern(regexp = "^[0-9]{2,10}$") String code,
            String level,
            @NotBlank String unitType,
            String parentCode,
            @NotBlank @Size(max = 150) String nameVi,
            @Size(max = 150) String nameEn,
            LocalDate effectiveFrom,
            LocalDate effectiveTo,
            Integer sortOrder,
            Boolean active) {
        AdminUnitCmd cmd() {
            return new AdminUnitCmd(
                    unitType,
                    parentCode,
                    nameVi,
                    nameEn,
                    effectiveFrom,
                    effectiveTo,
                    orZero(sortOrder),
                    orTrue(active));
        }
    }

    // ── countries ────────────────────────────────────────────────────────────

    @GetMapping("/countries")
    PageResponse<Country> countries(
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return page(query.countries(), matches(q, Country::code, Country::nameVi, Country::nameEn), page, size);
    }

    @PostMapping("/countries")
    @ResponseStatus(HttpStatus.CREATED)
    Country createCountry(@Valid @RequestBody CountryRequest r) {
        return ReferenceQueryService.view(admin.saveCountry(null, null, required(r.code(), "code"), r.cmd()));
    }

    @PutMapping("/countries/{id}")
    Country updateCountry(@PathVariable long id, @Valid @RequestBody CountryRequest r) {
        return ReferenceQueryService.view(admin.saveCountry(id, r.version(), null, r.cmd()));
    }

    @DeleteMapping("/countries/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteCountry(@PathVariable long id, @RequestParam long version) {
        admin.deleteCountry(id, version);
    }

    // ── currencies ───────────────────────────────────────────────────────────

    @GetMapping("/currencies")
    PageResponse<Currency> currencies(
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return page(query.currencies(), matches(q, Currency::code, Currency::nameVi, Currency::nameEn), page, size);
    }

    @PostMapping("/currencies")
    @ResponseStatus(HttpStatus.CREATED)
    Currency createCurrency(@Valid @RequestBody CurrencyRequest r) {
        return ReferenceQueryService.view(admin.saveCurrency(null, null, required(r.code(), "code"), r.cmd()));
    }

    @PutMapping("/currencies/{id}")
    Currency updateCurrency(@PathVariable long id, @Valid @RequestBody CurrencyRequest r) {
        return ReferenceQueryService.view(admin.saveCurrency(id, r.version(), null, r.cmd()));
    }

    @DeleteMapping("/currencies/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteCurrency(@PathVariable long id, @RequestParam long version) {
        admin.deleteCurrency(id, version);
    }

    // ── banks ────────────────────────────────────────────────────────────────

    @GetMapping("/banks")
    PageResponse<Bank> banks(
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return page(query.banks(), matches(q, Bank::code, Bank::shortName, Bank::nameVi, Bank::napasBin), page, size);
    }

    @PostMapping("/banks")
    @ResponseStatus(HttpStatus.CREATED)
    Bank createBank(@Valid @RequestBody BankRequest r) {
        return ReferenceQueryService.view(admin.saveBank(null, null, required(r.code(), "code"), r.cmd()));
    }

    @PutMapping("/banks/{id}")
    Bank updateBank(@PathVariable long id, @Valid @RequestBody BankRequest r) {
        return ReferenceQueryService.view(admin.saveBank(id, r.version(), null, r.cmd()));
    }

    @DeleteMapping("/banks/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteBank(@PathVariable long id, @RequestParam long version) {
        admin.deleteBank(id, version);
    }

    @PutMapping(value = "/banks/{id}/logo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    Bank uploadLogo(@PathVariable long id, @RequestPart("file") MultipartFile file) throws IOException {
        return ReferenceQueryService.view(admin.uploadLogo(id, file.getBytes(), file.getContentType()));
    }

    @DeleteMapping("/banks/{id}/logo")
    Bank deleteLogo(@PathVariable long id) {
        return ReferenceQueryService.view(admin.deleteLogo(id));
    }

    // ── administrative units ─────────────────────────────────────────────────

    @GetMapping("/admin-units")
    PageResponse<AdminUnit> adminUnits(
            @RequestParam(required = false) String level,
            @RequestParam(name = "parent_code", required = false) String parentCode,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        Predicate<AdminUnit> filter = matches(q, AdminUnit::code, AdminUnit::nameVi, AdminUnit::nameEn);
        Predicate<AdminUnit> byLevel = u -> level == null || level.equals(u.level());
        Predicate<AdminUnit> byParent = u -> parentCode == null || parentCode.equals(u.parentCode());
        return page(query.adminUnits(), filter.and(byLevel).and(byParent), page, size);
    }

    @PostMapping("/admin-units")
    @ResponseStatus(HttpStatus.CREATED)
    AdminUnit createAdminUnit(@Valid @RequestBody AdminUnitRequest r) {
        admin.saveAdminUnit(null, null, required(r.code(), "code"), required(r.level(), "level"), r.cmd());
        return unit(r.code());
    }

    @PutMapping("/admin-units/{id}")
    AdminUnit updateAdminUnit(@PathVariable long id, @Valid @RequestBody AdminUnitRequest r) {
        return unit(admin.saveAdminUnit(id, r.version(), null, null, r.cmd()).getCode());
    }

    @DeleteMapping("/admin-units/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteAdminUnit(@PathVariable long id, @RequestParam long version) {
        admin.deleteAdminUnit(id, version);
    }

    // ── helpers ──────────────────────────────────────────────────────────────

    private AdminUnit unit(String code) {
        // read-your-write: the snapshot is evicted after commit, so this reloads it
        return query.adminUnits().stream()
                .filter(u -> u.code().equals(code))
                .findFirst()
                .orElseThrow(() -> CatalogException.notFound("Administrative unit", code));
    }

    @SafeVarargs
    private static <T> Predicate<T> matches(String q, Function<T, String>... fields) {
        if (q == null || q.isBlank()) {
            return t -> true;
        }
        String needle = q.trim().toLowerCase(Locale.ROOT);
        return t -> {
            for (Function<T, String> f : fields) {
                String v = f.apply(t);
                if (v != null && v.toLowerCase(Locale.ROOT).contains(needle)) {
                    return true;
                }
            }
            return false;
        };
    }

    private static <T> PageResponse<T> page(List<T> all, Predicate<T> filter, int page, int size) {
        Paging.of(page, size, Sort.unsorted());
        List<T> filtered = all.stream().filter(filter).toList();
        int from = Math.min(page * size, filtered.size());
        int to = Math.min(from + size, filtered.size());
        return new PageResponse<>(filtered.subList(from, to), filtered.size(), page, size);
    }

    private static String required(String value, String field) {
        if (value == null || value.isBlank()) {
            throw CatalogException.field(field, "is required");
        }
        return value;
    }

    static int orZero(Integer v) {
        return v == null ? 0 : v;
    }

    static boolean orTrue(Boolean v) {
        return v == null || v;
    }
}
