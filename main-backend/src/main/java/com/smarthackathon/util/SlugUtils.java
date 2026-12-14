package com.smarthackathon.util;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Generates URL-safe slugs for hackathons.
 *
 * "Smart Hackathon 2026!" -> "smart-hackathon-2026"
 * "Café Déjà Vu"          -> "cafe-deja-vu"
 */
public final class SlugUtils {

    private static final Pattern NON_ALPHANUMERIC = Pattern.compile("[^a-z0-9]+");
    private static final Pattern EDGE_HYPHENS = Pattern.compile("^-+|-+$");
    private static final int MAX_LENGTH = 220;

    private SlugUtils() {
    }

    public static String slugify(String input) {
        if (input == null || input.isBlank()) {
            return "hackathon";
        }

        String normalized = Normalizer.normalize(input, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .trim();

        String slug = NON_ALPHANUMERIC.matcher(normalized).replaceAll("-");
        slug = EDGE_HYPHENS.matcher(slug).replaceAll("");

        if (slug.length() > MAX_LENGTH) {
            slug = EDGE_HYPHENS.matcher(slug.substring(0, MAX_LENGTH)).replaceAll("");
        }

        return slug.isEmpty() ? "hackathon" : slug;
    }

    /** Shortens a slug so a numeric suffix can still fit inside the column limit. */
    public static String withSuffix(String baseSlug, int suffix) {
        String suffixText = "-" + suffix;
        int maxBaseLength = MAX_LENGTH - suffixText.length();
        String base = baseSlug.length() > maxBaseLength
                ? EDGE_HYPHENS.matcher(baseSlug.substring(0, maxBaseLength)).replaceAll("")
                : baseSlug;
        return base + suffixText;
    }
}
