package com.vsp.catalog.reference.application;

import com.vsp.catalog.reference.adapter.out.persistence.AdminUnitEntity;
import com.vsp.catalog.reference.adapter.out.persistence.AdminUnitRepository;
import com.vsp.catalog.reference.adapter.out.persistence.BankEntity;
import com.vsp.catalog.reference.adapter.out.persistence.BankRepository;
import com.vsp.catalog.reference.adapter.out.persistence.CountryEntity;
import com.vsp.catalog.reference.adapter.out.persistence.CountryRepository;
import com.vsp.catalog.reference.adapter.out.persistence.CurrencyEntity;
import com.vsp.catalog.reference.adapter.out.persistence.CurrencyRepository;
import com.vsp.catalog.reference.domain.ReferenceSet;
import com.vsp.catalog.reference.domain.ReferenceViews.AdminUnit;
import com.vsp.catalog.reference.domain.ReferenceViews.Bank;
import com.vsp.catalog.reference.domain.ReferenceViews.Country;
import com.vsp.catalog.reference.domain.ReferenceViews.Currency;
import com.vsp.catalog.shared.infra.CacheNames;
import com.vsp.catalog.shared.infra.SnapshotCache;
import com.vsp.catalog.shared.web.CatalogException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import tools.jackson.core.type.TypeReference;

/** Typed reference lists, served from the two-level cache. */
@Service
public class ReferenceQueryService {

    private static final TypeReference<List<Country>> COUNTRIES = new TypeReference<>() {};
    private static final TypeReference<List<Currency>> CURRENCIES = new TypeReference<>() {};
    private static final TypeReference<List<Bank>> BANKS = new TypeReference<>() {};
    private static final TypeReference<List<AdminUnit>> UNITS = new TypeReference<>() {};

    private final CountryRepository countries;
    private final CurrencyRepository currencies;
    private final BankRepository banks;
    private final AdminUnitRepository units;
    private final SnapshotCache cache;

    public ReferenceQueryService(
            CountryRepository countries,
            CurrencyRepository currencies,
            BankRepository banks,
            AdminUnitRepository units,
            SnapshotCache cache) {
        this.countries = countries;
        this.currencies = currencies;
        this.banks = banks;
        this.units = units;
        this.cache = cache;
    }

    public List<Country> countries() {
        return cache.get(
                CacheNames.REFERENCE,
                ReferenceSet.COUNTRY.name(),
                COUNTRIES,
                () -> countries.findAllByOrderBySortOrderAscCodeAsc().stream()
                        .map(ReferenceQueryService::view)
                        .toList());
    }

    public List<Currency> currencies() {
        return cache.get(
                CacheNames.REFERENCE,
                ReferenceSet.CURRENCY.name(),
                CURRENCIES,
                () -> currencies.findAllByOrderBySortOrderAscCodeAsc().stream()
                        .map(ReferenceQueryService::view)
                        .toList());
    }

    public List<Bank> banks() {
        return cache.get(
                CacheNames.REFERENCE,
                ReferenceSet.BANK.name(),
                BANKS,
                () -> banks.findAllByOrderBySortOrderAscCodeAsc().stream()
                        .map(ReferenceQueryService::view)
                        .toList());
    }

    public List<AdminUnit> adminUnits() {
        return cache.get(CacheNames.REFERENCE, ReferenceSet.ADMIN_UNIT.name(), UNITS, () -> {
            List<AdminUnitEntity> all = units.findAllByOrderBySortOrderAscCodeAsc();
            Map<Long, String> codes =
                    all.stream().collect(Collectors.toMap(AdminUnitEntity::getId, AdminUnitEntity::getCode));
            return all.stream()
                    .map(u -> new AdminUnit(
                            u.getId(),
                            u.getCode(),
                            u.getLevel(),
                            u.getUnitType(),
                            u.getParentId(),
                            u.getParentId() == null ? null : codes.get(u.getParentId()),
                            u.getNameVi(),
                            u.getNameEn(),
                            u.getEffectiveFrom(),
                            u.getEffectiveTo(),
                            u.getSortOrder(),
                            u.isActive(),
                            u.getVersion()))
                    .toList();
        });
    }

    public Bank bank(String code) {
        return banks().stream()
                .filter(b -> b.code().equals(code))
                .findFirst()
                .orElseThrow(() -> CatalogException.notFound("Bank", code));
    }

    public Optional<Bank> bankByBin(String bin) {
        return banks().stream().filter(b -> bin.equals(b.napasBin())).findFirst();
    }

    public Optional<Bank> bankByCitad(String citad) {
        return banks().stream().filter(b -> citad.equals(b.citadCode())).findFirst();
    }

    public static Country view(CountryEntity e) {
        return new Country(
                e.getId(),
                e.getCode(),
                e.getAlpha3(),
                e.getNumericCode(),
                e.getNameVi(),
                e.getNameEn(),
                e.getPhoneCode(),
                e.getSortOrder(),
                e.isActive(),
                e.getVersion());
    }

    public static Currency view(CurrencyEntity e) {
        return new Currency(
                e.getId(),
                e.getCode(),
                e.getNumericCode(),
                e.getNameVi(),
                e.getNameEn(),
                e.getSymbol(),
                e.getMinorUnit(),
                e.getSortOrder(),
                e.isActive(),
                e.getVersion());
    }

    public static Bank view(BankEntity e) {
        return new Bank(
                e.getId(),
                e.getCode(),
                e.getShortName(),
                e.getNameVi(),
                e.getNameEn(),
                e.getNapasBin(),
                e.getCitadCode(),
                e.getSwiftCode(),
                e.getLogoObjectKey() != null,
                e.getSortOrder(),
                e.isActive(),
                e.getVersion());
    }
}
