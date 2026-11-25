package com.vsp.catalog.shared.storage;

import com.vsp.catalog.shared.domain.ErrorCode;
import com.vsp.catalog.shared.web.CatalogException;
import java.net.URI;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import software.amazon.awssdk.auth.credentials.AnonymousCredentialsProvider;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.S3Exception;

/** {@link ObjectStorage} over the AWS SDK v2 with endpoint override + path-style access (RustFS). */
public class S3ObjectStorage implements ObjectStorage, DisposableBean {

    private static final Logger log = LoggerFactory.getLogger(S3ObjectStorage.class);

    private final S3Client s3;
    private final StorageProperties props;

    public S3ObjectStorage(StorageProperties props) {
        this.props = props;
        AwsCredentialsProvider credentials = props.accessKey() == null
                        || props.accessKey().isBlank()
                ? AnonymousCredentialsProvider.create()
                : StaticCredentialsProvider.create(AwsBasicCredentials.create(props.accessKey(), props.secretKey()));
        var builder = S3Client.builder()
                .httpClientBuilder(UrlConnectionHttpClient.builder())
                .region(Region.of(props.region()))
                .credentialsProvider(credentials)
                .serviceConfiguration(S3Configuration.builder()
                        .pathStyleAccessEnabled(props.pathStyle())
                        .build());
        if (props.endpoint() != null && !props.endpoint().isBlank()) {
            builder.endpointOverride(URI.create(props.endpoint()));
        }
        this.s3 = builder.build();
    }

    /** Best effort: a missing/unreachable storage must not prevent the catalog from serving reads. */
    @EventListener(ApplicationReadyEvent.class)
    public void ensureBucket() {
        if (!props.createBucket()) {
            return;
        }
        try {
            s3.headBucket(b -> b.bucket(props.bucket()));
        } catch (S3Exception e) {
            if (e.statusCode() == 404) {
                try {
                    s3.createBucket(b -> b.bucket(props.bucket()));
                    log.info("Created bucket {}", props.bucket());
                } catch (SdkException ce) {
                    log.warn("Could not create bucket {}: {}", props.bucket(), ce.toString());
                }
            } else {
                log.warn("Bucket check failed for {}: {}", props.bucket(), e.toString());
            }
        } catch (SdkException e) {
            log.warn("Object storage unreachable at startup ({}); imports/logos unavailable until it is", e.toString());
        }
    }

    @Override
    public void put(String key, byte[] content, String contentType) {
        try {
            s3.putObject(
                    b -> b.bucket(props.bucket()).key(key).contentType(contentType), RequestBody.fromBytes(content));
        } catch (SdkException e) {
            throw unavailable(e);
        }
    }

    @Override
    public Optional<StoredObject> get(String key) {
        try {
            var response = s3.getObject(b -> b.bucket(props.bucket()).key(key));
            var meta = response.response();
            return Optional.of(new StoredObject(key, meta.contentType(), meta.contentLength(), response));
        } catch (NoSuchKeyException e) {
            return Optional.empty();
        } catch (S3Exception e) {
            if (e.statusCode() == 404) {
                return Optional.empty();
            }
            throw unavailable(e);
        } catch (SdkException e) {
            throw unavailable(e);
        }
    }

    @Override
    public void delete(String key) {
        try {
            s3.deleteObject(b -> b.bucket(props.bucket()).key(key));
        } catch (SdkException e) {
            throw unavailable(e);
        }
    }

    private static CatalogException unavailable(SdkException e) {
        log.warn("Object storage call failed: {}", e.toString());
        return new CatalogException(ErrorCode.STORAGE_UNAVAILABLE, "Object storage unavailable");
    }

    @Override
    public void destroy() {
        s3.close();
    }
}
