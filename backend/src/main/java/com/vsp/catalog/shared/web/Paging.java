package com.vsp.catalog.shared.web;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

public final class Paging {

    public static final int MAX_SIZE = 500;

    private Paging() {}

    public static Pageable of(int page, int size, Sort sort) {
        if (page < 0) {
            throw CatalogException.field("page", "must be >= 0");
        }
        if (size < 1 || size > MAX_SIZE) {
            throw CatalogException.field("size", "must be between 1 and " + MAX_SIZE);
        }
        return PageRequest.of(page, size, sort);
    }
}
