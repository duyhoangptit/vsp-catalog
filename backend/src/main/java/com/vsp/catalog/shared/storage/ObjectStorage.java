package com.vsp.catalog.shared.storage;

import java.io.InputStream;
import java.util.Optional;

/** Object storage port (RustFS / any S3 API). Failures surface as {@code STORAGE_UNAVAILABLE} (503). */
public interface ObjectStorage {

    void put(String key, byte[] content, String contentType);

    /** Empty when the object does not exist. */
    Optional<StoredObject> get(String key);

    void delete(String key);

    record StoredObject(String key, String contentType, long size, InputStream content) {}
}
