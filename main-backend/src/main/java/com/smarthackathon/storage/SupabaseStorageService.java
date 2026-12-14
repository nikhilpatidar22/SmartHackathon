package com.smarthackathon.storage;

import com.smarthackathon.exception.StorageUnavailableException;
import com.smarthackathon.util.StoragePathUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.util.Map;

/**
 * Minimal Supabase Storage client (REST API) using the service-role key.
 *
 * The service-role key bypasses storage RLS policies, which is appropriate
 * because this backend has already authenticated and authorized the caller.
 * It must only ever live in server-side environment variables.
 *
 * The bucket (default `submissions`, public) is created lazily on first
 * upload, so no manual bucket setup or storage migration is required. When
 * SUPABASE_URL / SUPABASE_SERVICE_ROLE_KEY are absent the service is disabled
 * and uploads fail with 503 while URL-based submissions keep working.
 */
@Service
public class SupabaseStorageService {

    private static final Logger log = LoggerFactory.getLogger(SupabaseStorageService.class);

    private final String supabaseUrl;
    private final String serviceRoleKey;
    private final String bucket;
    private final boolean publicBucket;
    private final RestClient restClient;

    private volatile boolean bucketEnsured;

    public SupabaseStorageService(
            @Value("${app.storage.supabase-url:}") String supabaseUrl,
            @Value("${app.storage.service-role-key:}") String serviceRoleKey,
            @Value("${app.storage.bucket:submissions}") String bucket,
            @Value("${app.storage.public:true}") boolean publicBucket) {
        this.supabaseUrl = supabaseUrl == null ? "" : supabaseUrl.trim().replaceAll("/+$", "");
        this.serviceRoleKey = serviceRoleKey == null ? "" : serviceRoleKey.trim();
        this.bucket = bucket == null || bucket.isBlank() ? "submissions" : bucket.trim();
        this.publicBucket = publicBucket;
        this.restClient = RestClient.create();
    }

    public boolean isEnabled() {
        return !supabaseUrl.isEmpty() && !serviceRoleKey.isEmpty();
    }

    public String getBucket() {
        return bucket;
    }

    /**
     * Uploads bytes to the configured bucket and returns the public URL.
     * Throws StorageUnavailableException when storage is not configured or
     * the upload fails, so callers map it to a clean 503.
     */
    public String upload(String objectPath, byte[] content, String contentType) {
        assertEnabled();
        ensureBucket();

        String uri = supabaseUrl + "/storage/v1/object/" + bucket + "/" + StoragePathUtils.encodePath(objectPath);
        MediaType mediaType = resolveMediaType(contentType);

        try {
            restClient.post()
                    .uri(uri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + serviceRoleKey)
                    .header("apikey", serviceRoleKey)
                    .contentType(mediaType)
                    .body(content)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientResponseException exception) {
            log.error("Supabase Storage upload failed (status {}): {}",
                    exception.getStatusCode(), exception.getResponseBodyAsString());
            throw new StorageUnavailableException("File upload failed; please try again later");
        } catch (RuntimeException exception) {
            log.error("Supabase Storage upload failed", exception);
            throw new StorageUnavailableException("File upload failed; please try again later");
        }

        return publicUrl(objectPath);
    }

    public String publicUrl(String objectPath) {
        return supabaseUrl + "/storage/v1/object/public/" + bucket + "/" + StoragePathUtils.encodePath(objectPath);
    }

    public void assertEnabled() {
        if (!isEnabled()) {
            throw new StorageUnavailableException(
                    "File storage is not configured. Set SUPABASE_URL and SUPABASE_SERVICE_ROLE_KEY "
                            + "in the main-backend environment, or submit a document URL instead");
        }
    }

    private synchronized void ensureBucket() {
        if (bucketEnsured) {
            return;
        }
        try {
            restClient.post()
                    .uri(supabaseUrl + "/storage/v1/bucket")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + serviceRoleKey)
                    .header("apikey", serviceRoleKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("name", bucket, "public", publicBucket))
                    .retrieve()
                    .toBodilessEntity();
            bucketEnsured = true;
        } catch (RestClientResponseException exception) {
            int status = exception.getStatusCode().value();
            if (status == 400 || status == 409) {
                // Bucket already exists (Supabase returns 400 for duplicates).
                bucketEnsured = true;
                return;
            }
            log.error("Could not create storage bucket {} (status {}): {}",
                    bucket, status, exception.getResponseBodyAsString());
            throw new StorageUnavailableException("File storage is unavailable; please try again later");
        } catch (RuntimeException exception) {
            log.error("Could not create storage bucket {}", bucket, exception);
            throw new StorageUnavailableException("File storage is unavailable; please try again later");
        }
    }

    private static MediaType resolveMediaType(String contentType) {
        if (contentType == null || contentType.isBlank()) {
            return MediaType.APPLICATION_OCTET_STREAM;
        }
        try {
            return MediaType.parseMediaType(contentType);
        } catch (RuntimeException exception) {
            return MediaType.APPLICATION_OCTET_STREAM;
        }
    }
}
