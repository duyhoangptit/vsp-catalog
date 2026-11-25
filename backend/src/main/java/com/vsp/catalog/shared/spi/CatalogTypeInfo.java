package com.vsp.catalog.shared.spi;

/**
 * @param source {@code LOOKUP} (generic params) or {@code REFERENCE} (typed table)
 * @param parentType type of the parent items, if items are hierarchical
 */
public record CatalogTypeInfo(String code, String name, String source, String parentType) {}
