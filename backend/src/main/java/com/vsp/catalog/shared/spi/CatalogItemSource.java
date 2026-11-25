package com.vsp.catalog.shared.spi;

import java.util.List;

/**
 * Provides the items of one or more catalog types to the unified {@code /api/v1/catalog} API. Implemented by the
 * lookup module (dynamic types) and the reference module (reserved types). Results are cached by the caller.
 */
public interface CatalogItemSource {

    boolean supports(String type);

    List<CatalogTypeInfo> types();

    /** All non-deleted items of {@code type}, including inactive / out-of-window ones (filtered at query time). */
    List<CatalogItem> load(String type);
}
