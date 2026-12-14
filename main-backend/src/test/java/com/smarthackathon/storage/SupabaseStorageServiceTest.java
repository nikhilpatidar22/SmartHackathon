package com.smarthackathon.storage;

import com.smarthackathon.exception.StorageUnavailableException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SupabaseStorageServiceTest {

    @Test
    void disabledWhenNotConfigured() {
        SupabaseStorageService storage =
                new SupabaseStorageService("", "", "submissions", true);

        assertThat(storage.isEnabled()).isFalse();
        assertThatThrownBy(() -> storage.upload("a/b.pdf", new byte[] {1}, "application/pdf"))
                .isInstanceOf(StorageUnavailableException.class)
                .hasMessageContaining("not configured");
    }

    @Test
    void buildsPublicUrlsWithTrimmedBaseUrl() {
        SupabaseStorageService storage = new SupabaseStorageService(
                "https://example.supabase.co/", "key", "submissions", true);

        assertThat(storage.isEnabled()).isTrue();
        assertThat(storage.publicUrl("hackathons/x/a b.pdf"))
                .isEqualTo("https://example.supabase.co/storage/v1/object/public/submissions/hackathons/x/a%20b.pdf");
    }
}
