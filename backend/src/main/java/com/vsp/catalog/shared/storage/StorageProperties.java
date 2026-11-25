package com.vsp.catalog.shared.storage;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("catalog.storage")
public record StorageProperties(
        String endpoint,
        String region,
        String accessKey,
        String secretKey,
        String bucket,
        boolean pathStyle,
        boolean createBucket) {

    public StorageProperties {
        region = region == null || region.isBlank() ? "us-east-1" : region;
        bucket = bucket == null || bucket.isBlank() ? "vsp-catalog" : bucket;
    }
}
