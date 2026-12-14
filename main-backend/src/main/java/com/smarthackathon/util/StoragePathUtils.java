package com.smarthackathon.util;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Builds safe Supabase Storage object paths for submission files and validates
 * uploadable file types.
 *
 * Path layout: hackathons/{hackathonId}/projects/{projectId}/v{version}-{uuid}-{filename}
 * The random UUID segment makes public-bucket URLs unguessable even though the
 * bucket itself is public.
 */
public final class StoragePathUtils {

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            "pdf", "ppt", "pptx", "zip", "txt", "md",
            "mp4", "mov", "png", "jpg", "jpeg", "webp");

    private static final int MAX_FILENAME_LENGTH = 120;

    private StoragePathUtils() {
    }

    public static String sanitizeFileName(String originalFilename) {
        if (originalFilename == null || originalFilename.isBlank()) {
            return "submission";
        }

        String name = originalFilename.replace('\\', '/');
        int lastSlash = name.lastIndexOf('/');
        if (lastSlash >= 0) {
            name = name.substring(lastSlash + 1);
        }

        name = name.trim()
                .replaceAll("[^A-Za-z0-9._-]", "_")
                .replaceAll("\\.{2,}", ".")
                .replaceAll("^\\.+", "");

        if (name.isEmpty() || ".".equals(name)) {
            return "submission";
        }

        return truncatePreservingExtension(name, MAX_FILENAME_LENGTH);
    }

    public static boolean isAllowedFileName(String originalFilename) {
        if (originalFilename == null || originalFilename.isBlank()) {
            return false;
        }
        int dot = originalFilename.lastIndexOf('.');
        if (dot < 0 || dot == originalFilename.length() - 1) {
            return false;
        }
        String extension = originalFilename.substring(dot + 1).toLowerCase(Locale.ROOT);
        return ALLOWED_EXTENSIONS.contains(extension);
    }

    public static String buildObjectPath(
            UUID hackathonId, UUID projectId, int version, UUID uniqueId, String originalFilename) {

        return "hackathons/" + hackathonId
                + "/projects/" + projectId
                + "/v" + version + "-" + uniqueId + "-" + sanitizeFileName(originalFilename);
    }

    /** Percent-encodes each path segment for use in a public storage URL. */
    public static String encodePath(String objectPath) {
        StringBuilder encoded = new StringBuilder();
        String[] segments = objectPath.split("/");
        for (int i = 0; i < segments.length; i++) {
            if (i > 0) {
                encoded.append('/');
            }
            encoded.append(URLEncoder.encode(segments[i], StandardCharsets.UTF_8)
                    .replace("+", "%20"));
        }
        return encoded.toString();
    }

    private static String truncatePreservingExtension(String name, int maxLength) {
        if (name.length() <= maxLength) {
            return name;
        }
        int dot = name.lastIndexOf('.');
        if (dot > 0 && name.length() - dot <= 11) {
            String extension = name.substring(dot);
            return name.substring(0, maxLength - extension.length()) + extension;
        }
        return name.substring(0, maxLength);
    }
}
