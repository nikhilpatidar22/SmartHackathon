package com.smarthackathon.util;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TeamCodeUtilsTest {

    @Test
    void generatesEightUnambiguousCharacters() {
        for (int i = 0; i < 100; i++) {
            assertThat(TeamCodeUtils.generate())
                    .hasSize(8)
                    .matches("[ABCDEFGHJKMNPQRSTUVWXYZ23456789]{8}");
        }
    }

    @Test
    void normalizesCodesForComparison() {
        assertThat(TeamCodeUtils.normalize("  ab12cd34 ")).isEqualTo("AB12CD34");
        assertThat(TeamCodeUtils.normalize(null)).isEmpty();
    }
}
