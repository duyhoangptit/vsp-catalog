package com.vsp.catalog.reference.application;

import com.vsp.catalog.reference.adapter.out.persistence.AdminUnitEntity;
import com.vsp.catalog.reference.adapter.out.persistence.AdminUnitRepository;
import com.vsp.catalog.reference.adapter.out.persistence.BankEntity;
import com.vsp.catalog.reference.adapter.out.persistence.BankRepository;
import com.vsp.catalog.reference.adapter.out.persistence.CountryEntity;
import com.vsp.catalog.reference.adapter.out.persistence.CountryRepository;
import com.vsp.catalog.reference.adapter.out.persistence.CurrencyEntity;
import com.vsp.catalog.reference.adapter.out.persistence.CurrencyRepository;
import com.vsp.catalog.reference.application.ReferenceCommands.AdminUnitCmd;
import com.vsp.catalog.reference.application.ReferenceCommands.BankCmd;
import com.vsp.catalog.reference.application.ReferenceCommands.CountryCmd;
import com.vsp.catalog.reference.application.ReferenceCommands.CurrencyCmd;
import com.vsp.catalog.reference.domain.ReferenceSet;
import com.vsp.catalog.shared.domain.ErrorCode;
import com.vsp.catalog.shared.infra.CacheNames;
import com.vsp.catalog.shared.infra.SnapshotCache;
import com.vsp.catalog.shared.spi.ReservedTypes;
import com.vsp.catalog.shared.storage.ObjectStorage;
import com.vsp.catalog.shared.web.CatalogException;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ReferenceAdminService {

    public static final String PROVINCE = "PROVINCE";
    public static final String WARD = "WARD";
    private static final Set<String> PROVINCE_TYPES = Set.of("THANH_PHO", "TINH");
    private static final Set<String> WARD_TYPES = Set.of("PHUONG", "XA", "DAC_KHU");
    private static final Set<String> LOGO_TYPES = Set.of("image/png", "image/jpeg", "image/svg+xml", "image/webp");
    private static final int MAX_LOGO_BYTES = 512 * 1024;

    private final CountryRepository countries;
    private final CurrencyRepository currencies;
    private final BankRepository banks;
    private final AdminUnitRepository units;
    private final SnapshotCache cache;
    private final ObjectStorage storage;

    public ReferenceAdminService(
            CountryRepository countries,
            CurrencyRepository currencies,
            BankRepository banks,
            AdminUnitRepository units,
            SnapshotCache cache,
            ObjectStorage storage) {
        this.countries = countries;
        this.currencies = currencies;
        this.banks = banks;
        this.units = units;
        this.cache = cache;
        this.storage = storage;
    }

    // ── country ──────────────────────────────────────────────────────────────

    public CountryEntity saveCountry(Long id, Long version, String code, CountryCmd c) {
        CountryEntity e = id == null
                ? newRow(countries.findByCode(code).isPresent(), "Country", code, () -> new CountryEntity(code))
                : versioned(
                        countries.findById(id).orElseThrow(() -> CatalogException.notFound("Country", id)), version);
        e.update(c.alpha3(), c.numericCode(), c.nameVi(), c.nameEn(), c.phoneCode(), c.sortOrder(), c.active());
        evict(ReferenceSet.COUNTRY, ReservedTypes.COUNTRY);
        return countries.saveAndFlush(e);
    }

    public void upsertCountry(String code, CountryCmd c) {
        CountryEntity e = countries.findByCode(code).orElseGet(() -> new CountryEntity(code));
        e.update(c.alpha3(), c.numericCode(), c.nameVi(), c.nameEn(), c.phoneCode(), c.sortOrder(), c.active());
        countries.save(e);
        evict(ReferenceSet.COUNTRY, ReservedTypes.COUNTRY);
    }

    public void deleteCountry(long id, long version) {
        CountryEntity e =
                versioned(countries.findById(id).orElseThrow(() -> CatalogException.notFound("Country", id)), version);
        e.markDeleted();
        countries.saveAndFlush(e);
        evict(ReferenceSet.COUNTRY, ReservedTypes.COUNTRY);
    }

    // ── currency ─────────────────────────────────────────────────────────────

    public CurrencyEntity saveCurrency(Long id, Long version, String code, CurrencyCmd c) {
        if (c.minorUnit() < 0 || c.minorUnit() > 4) {
            throw CatalogException.field("minor_unit", "must be between 0 and 4");
        }
        CurrencyEntity e = id == null
                ? newRow(currencies.findByCode(code).isPresent(), "Currency", code, () -> new CurrencyEntity(code))
                : versioned(
                        currencies.findById(id).orElseThrow(() -> CatalogException.notFound("Currency", id)), version);
        e.update(c.numericCode(), c.nameVi(), c.nameEn(), c.symbol(), (short) c.minorUnit(), c.sortOrder(), c.active());
        evict(ReferenceSet.CURRENCY, ReservedTypes.CURRENCY);
        return currencies.saveAndFlush(e);
    }

    public void deleteCurrency(long id, long version) {
        CurrencyEntity e = versioned(
                currencies.findById(id).orElseThrow(() -> CatalogException.notFound("Currency", id)), version);
        e.markDeleted();
        currencies.saveAndFlush(e);
        evict(ReferenceSet.CURRENCY, ReservedTypes.CURRENCY);
    }

    // ── bank ─────────────────────────────────────────────────────────────────

    public BankEntity saveBank(Long id, Long version, String code, BankCmd c) {
        BankEntity e = id == null
                ? newRow(banks.findByCode(code).isPresent(), "Bank", code, () -> new BankEntity(code))
                : versioned(banks.findById(id).orElseThrow(() -> CatalogException.notFound("Bank", id)), version);
        applyBank(e, c);
        evict(ReferenceSet.BANK, ReservedTypes.BANK);
        return banks.saveAndFlush(e);
    }

    public void upsertBank(String code, BankCmd c) {
        BankEntity e = banks.findByCode(code).orElseGet(() -> new BankEntity(code));
        applyBank(e, c);
        banks.saveAndFlush(e);
        evict(ReferenceSet.BANK, ReservedTypes.BANK);
    }

    private void applyBank(BankEntity e, BankCmd c) {
        if (c.napasBin() != null) {
            banks.findByNapasBin(c.napasBin())
                    .filter(o -> !o.getId().equals(e.getId()))
                    .ifPresent(o -> {
                        throw CatalogException.duplicate("Bank with napas_bin", c.napasBin());
                    });
        }
        if (c.citadCode() != null) {
            banks.findByCitadCode(c.citadCode())
                    .filter(o -> !o.getId().equals(e.getId()))
                    .ifPresent(o -> {
                        throw CatalogException.duplicate("Bank with citad_code", c.citadCode());
                    });
        }
        e.update(
                c.shortName(),
                c.nameVi(),
                c.nameEn(),
                c.napasBin(),
                c.citadCode(),
                c.swiftCode() == null ? null : c.swiftCode().toUpperCase(Locale.ROOT),
                c.sortOrder(),
                c.active());
    }

    public void deleteBank(long id, long version) {
        BankEntity e = versioned(banks.findById(id).orElseThrow(() -> CatalogException.notFound("Bank", id)), version);
        e.markDeleted();
        banks.saveAndFlush(e);
        evict(ReferenceSet.BANK, ReservedTypes.BANK);
    }

    /** Stores the logo under a new key (cache-busting) and keeps the old object until the row points away. */
    public BankEntity uploadLogo(long id, byte[] content, String contentType) {
        if (content.length == 0 || content.length > MAX_LOGO_BYTES) {
            throw CatalogException.field("file", "logo must be 1 byte .. 512 KB");
        }
        if (contentType == null || !LOGO_TYPES.contains(contentType)) {
            throw CatalogException.field("file", "logo must be PNG, JPEG, SVG or WebP");
        }
        BankEntity e = banks.findById(id).orElseThrow(() -> CatalogException.notFound("Bank", id));
        String old = e.getLogoObjectKey();
        String key = "banks/" + e.getCode() + "/logo-" + UUID.randomUUID();
        storage.put(key, content, contentType);
        e.setLogoObjectKey(key);
        banks.saveAndFlush(e);
        evict(ReferenceSet.BANK, ReservedTypes.BANK);
        if (old != null) {
            deleteQuietly(old);
        }
        return e;
    }

    public BankEntity deleteLogo(long id) {
        BankEntity e = banks.findById(id).orElseThrow(() -> CatalogException.notFound("Bank", id));
        String old = e.getLogoObjectKey();
        e.setLogoObjectKey(null);
        banks.saveAndFlush(e);
        evict(ReferenceSet.BANK, ReservedTypes.BANK);
        if (old != null) {
            deleteQuietly(old);
        }
        return e;
    }

    @Transactional(readOnly = true)
    public String logoKey(String bankCode) {
        return banks.findByCode(bankCode)
                .map(BankEntity::getLogoObjectKey)
                .orElseThrow(() -> CatalogException.notFound("Bank logo", bankCode));
    }

    private void deleteQuietly(String key) {
        try {
            storage.delete(key);
        } catch (CatalogException ignored) {
            // orphan object; harmless
        }
    }

    // ── admin units ──────────────────────────────────────────────────────────

    public AdminUnitEntity saveAdminUnit(Long id, Long version, String code, String level, AdminUnitCmd c) {
        AdminUnitEntity e;
        if (id == null) {
            if (!PROVINCE.equals(level) && !WARD.equals(level)) {
                throw CatalogException.field("level", "must be PROVINCE or WARD");
            }
            e = newRow(
                    units.findByCode(code).isPresent(),
                    "Administrative unit",
                    code,
                    () -> new AdminUnitEntity(code, level));
        } else {
            e = versioned(
                    units.findById(id).orElseThrow(() -> CatalogException.notFound("Administrative unit", id)),
                    version);
        }
        applyUnit(e, c);
        evictUnits();
        return units.saveAndFlush(e);
    }

    public void upsertAdminUnit(String code, String level, AdminUnitCmd c) {
        AdminUnitEntity e = units.findByCode(code).orElseGet(() -> new AdminUnitEntity(code, level));
        if (!e.getLevel().equals(level)) {
            throw CatalogException.field("level", "cannot change level of " + code);
        }
        applyUnit(e, c);
        units.saveAndFlush(e);
        evictUnits();
    }

    private void applyUnit(AdminUnitEntity e, AdminUnitCmd c) {
        Long parentId = null;
        if (PROVINCE.equals(e.getLevel())) {
            if (c.parentCode() != null) {
                throw CatalogException.field("parent_code", "must be empty for a province");
            }
            if (!PROVINCE_TYPES.contains(c.unitType())) {
                throw CatalogException.field("unit_type", "province must be THANH_PHO or TINH");
            }
        } else {
            if (c.parentCode() == null) {
                throw CatalogException.field("parent_code", "is required for a ward");
            }
            if (!WARD_TYPES.contains(c.unitType())) {
                throw CatalogException.field("unit_type", "ward must be PHUONG, XA or DAC_KHU");
            }
            AdminUnitEntity parent = units.findByCode(c.parentCode())
                    .filter(p -> PROVINCE.equals(p.getLevel()))
                    .orElseThrow(() -> CatalogException.field("parent_code", "unknown province " + c.parentCode()));
            parentId = parent.getId();
        }
        if (c.effectiveFrom() != null
                && c.effectiveTo() != null
                && c.effectiveTo().isBefore(c.effectiveFrom())) {
            throw CatalogException.field("effective_to", "must not be before effective_from");
        }
        e.update(
                c.unitType(),
                parentId,
                c.nameVi(),
                c.nameEn(),
                c.effectiveFrom(),
                c.effectiveTo(),
                c.sortOrder(),
                c.active());
    }

    public void deleteAdminUnit(long id, long version) {
        AdminUnitEntity e = versioned(
                units.findById(id).orElseThrow(() -> CatalogException.notFound("Administrative unit", id)), version);
        if (units.existsByParentId(id)) {
            throw new CatalogException(ErrorCode.IN_USE, "Province " + e.getCode() + " still has wards");
        }
        e.markDeleted();
        units.saveAndFlush(e);
        evictUnits();
    }

    // ── helpers ──────────────────────────────────────────────────────────────

    private static <T> T newRow(boolean exists, String what, String code, java.util.function.Supplier<T> factory) {
        if (exists) {
            throw CatalogException.duplicate(what, code);
        }
        return factory.get();
    }

    private static <T extends com.vsp.catalog.shared.audit.AuditableEntity> T versioned(T e, Long version) {
        if (version == null) {
            throw CatalogException.field("version", "is required");
        }
        e.checkVersion(version);
        return e;
    }

    private void evict(ReferenceSet set, String catalogType) {
        cache.invalidate(CacheNames.REFERENCE, set.name());
        cache.invalidate(CacheNames.CATALOG_ITEMS, catalogType);
    }

    private void evictUnits() {
        cache.invalidate(CacheNames.REFERENCE, ReferenceSet.ADMIN_UNIT.name());
        cache.invalidate(CacheNames.CATALOG_ITEMS, ReservedTypes.PROVINCE);
        cache.invalidate(CacheNames.CATALOG_ITEMS, ReservedTypes.WARD);
    }
}
