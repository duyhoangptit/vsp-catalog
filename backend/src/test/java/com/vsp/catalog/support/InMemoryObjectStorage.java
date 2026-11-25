package com.vsp.catalog.support;

import com.vsp.catalog.shared.storage.ObjectStorage;
import java.io.ByteArrayInputStream;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Test double for RustFS/S3. */
public class InMemoryObjectStorage implements ObjectStorage {

    private record Blob(byte[] content, String contentType) {}

    private final Map<String, Blob> objects = new ConcurrentHashMap<>();

    @Override
    public void put(String key, byte[] content, String contentType) {
        objects.put(key, new Blob(content.clone(), contentType));
    }

    @Override
    public Optional<StoredObject> get(String key) {
        Blob b = objects.get(key);
        return b == null
                ? Optional.empty()
                : Optional.of(new StoredObject(
                        key, b.contentType(), b.content().length, new ByteArrayInputStream(b.content())));
    }

    @Override
    public void delete(String key) {
        objects.remove(key);
    }

    public int size() {
        return objects.size();
    }
}
