package com.vsp.catalog.catalog.application;

import com.vsp.catalog.shared.domain.ErrorCode;
import com.vsp.catalog.shared.infra.CacheNames;
import com.vsp.catalog.shared.infra.SnapshotCache;
import com.vsp.catalog.shared.spi.CatalogItem;
import com.vsp.catalog.shared.spi.CatalogItemSource;
import com.vsp.catalog.shared.spi.CatalogTypeInfo;
import com.vsp.catalog.shared.web.CatalogException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Service
public class CatalogQueryService {

    public static final int MAX_TYPES_PER_REQUEST = 50;
    private static final TypeReference<TypeSnapshot> SNAPSHOT = new TypeReference<>() {};

    private final List<CatalogItemSource> sources;
    private final SnapshotCache cache;
    private final JsonMapper json;

    public CatalogQueryService(List<CatalogItemSource> sources, SnapshotCache cache, JsonMapper json) {
        this.sources = sources;
        this.cache = cache;
        this.json = json;
    }

    public List<CatalogTypeInfo> types() {
        return sources.stream()
                .flatMap(s -> s.types().stream())
                .sorted(Comparator.comparing(CatalogTypeInfo::code))
                .toList();
    }

    /** Snapshots in request order; unknown types → 404 listing all of them. */
    public Map<String, TypeSnapshot> snapshots(List<String> types) {
        if (types.isEmpty()) {
            throw CatalogException.field("types", "at least one type is required");
        }
        if (types.size() > MAX_TYPES_PER_REQUEST) {
            throw CatalogException.field("types", "at most " + MAX_TYPES_PER_REQUEST + " types per request");
        }
        Map<String, TypeSnapshot> out = new LinkedHashMap<>();
        List<String> unknown = new ArrayList<>();
        for (String type : types) {
            Optional<CatalogItemSource> source =
                    sources.stream().filter(s -> s.supports(type)).findFirst();
            if (source.isEmpty()) {
                unknown.add(type);
                continue;
            }
            out.put(type, cache.get(CacheNames.CATALOG_ITEMS, type, SNAPSHOT, () -> build(type, source.get())));
        }
        if (!unknown.isEmpty()) {
            throw new CatalogException(
                    ErrorCode.NOT_FOUND,
                    "Unknown catalog type(s): " + String.join(", ", unknown),
                    List.of(),
                    Map.of("unknown_types", unknown));
        }
        return out;
    }

    private TypeSnapshot build(String type, CatalogItemSource source) {
        List<CatalogItem> items = source.load(type).stream()
                .sorted(Comparator.comparingInt(CatalogItem::sortOrder).thenComparing(CatalogItem::code))
                .toList();
        return new TypeSnapshot(type, items, sha256(json.writeValueAsString(items)));
    }

    public static String sha256(String text) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest, 0, 16);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
