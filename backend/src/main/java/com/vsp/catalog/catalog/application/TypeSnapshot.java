package com.vsp.catalog.catalog.application;

import com.vsp.catalog.shared.spi.CatalogItem;
import java.util.List;

/** Cached items of one catalog type; {@code etag} is a content hash. */
public record TypeSnapshot(String type, List<CatalogItem> items, String etag) {}
