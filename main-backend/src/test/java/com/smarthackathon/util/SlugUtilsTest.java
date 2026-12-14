package com.smarthackathon.util;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SlugUtilsTest {

    @Test
    void slugifiesATitle() {
        assertThat(SlugUtils.slugify("Smart Hackathon 2026")).isEqualTo("smart-hackathon-2026");
    }

    @Test
    void stripsAccents() {
        assertThat(SlugUtils.slugify("Café Déjà Vu")).isEqualTo("cafe-deja-vu");
    }

    @Test
    void collapsesPunctuationAndRepeatedSeparators() {
        assertThat(SlugUtils.slugify("  AI / ML -- Challenge!!  ")).isEqualTo("ai-ml-challenge");
    }

    @Test
    void neverReturnsAnEmptySlug() {
        assertThat(SlugUtils.slugify("!!!")).isEqualTo("hackathon");
        assertThat(SlugUtils.slugify(null)).isEqualTo("hackathon");
    }

    @Test
    void truncatesToTheColumnLimit() {
        String slug = SlugUtils.slugify("a".repeat(300));
        assertThat(slug).hasSize(220);
    }

    @Test
    void suffixKeepsTheSlugWithinTheColumnLimit() {
        String suffixed = SlugUtils.withSuffix("a".repeat(220), 12);
        assertThat(suffixed).hasSize(220).endsWith("-12");
    }
}
