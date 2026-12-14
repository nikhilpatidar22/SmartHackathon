package com.smarthackathon.util;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class StoragePathUtilsTest {

    @Test
    void stripsDirectoryTraversalFromFileNames() {
        assertThat(StoragePathUtils.sanitizeFileName("../../etc/passwd")).isEqualTo("passwd");
        assertThat(StoragePathUtils.sanitizeFileName("C:\\Users\\me\\deck.pdf")).isEqualTo("deck.pdf");
    }

    @Test
    void replacesUnsafeCharacters() {
        assertThat(StoragePathUtils.sanitizeFileName("my deck (final)!.pdf"))
                .isEqualTo("my_deck__final__.pdf");
    }

    @Test
    void fallsBackForBlankNames() {
        assertThat(StoragePathUtils.sanitizeFileName(null)).isEqualTo("submission");
        assertThat(StoragePathUtils.sanitizeFileName("   ")).isEqualTo("submission");
        assertThat(StoragePathUtils.sanitizeFileName("..")).isEqualTo("submission");
    }

    @Test
    void truncatesLongNamesPreservingTheExtension() {
        String sanitized = StoragePathUtils.sanitizeFileName("a".repeat(200) + ".pdf");
        assertThat(sanitized).hasSize(120).endsWith(".pdf");
    }

    @Test
    void validatesAllowedExtensionsCaseInsensitively() {
        assertThat(StoragePathUtils.isAllowedFileName("deck.pdf")).isTrue();
        assertThat(StoragePathUtils.isAllowedFileName("DECK.PPTX")).isTrue();
        assertThat(StoragePathUtils.isAllowedFileName("video.mp4")).isTrue();
        assertThat(StoragePathUtils.isAllowedFileName("malware.exe")).isFalse();
        assertThat(StoragePathUtils.isAllowedFileName("no-extension")).isFalse();
        assertThat(StoragePathUtils.isAllowedFileName(null)).isFalse();
    }

    @Test
    void buildsHierarchicalObjectPaths() {
        UUID hackathonId = UUID.randomUUID();
        UUID projectId = UUID.randomUUID();
        UUID uniqueId = UUID.randomUUID();

        String path = StoragePathUtils.buildObjectPath(
                hackathonId, projectId, 3, uniqueId, "my deck.pdf");

        assertThat(path).isEqualTo(
                "hackathons/" + hackathonId + "/projects/" + projectId
                        + "/v3-" + uniqueId + "-my_deck.pdf");
    }

    @Test
    void encodesPathsForUrls() {
        assertThat(StoragePathUtils.encodePath("a b/c+d.pdf")).isEqualTo("a%20b/c%2Bd.pdf");
    }
}
