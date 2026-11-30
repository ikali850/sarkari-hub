package com.sarkarihub.service;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Set;
import org.junit.jupiter.api.Test;

class TextsTest {
    @Test void slugifyKeepsLettersAndDigits() { assertEquals("ssc-cgl-2026", Texts.slugify("SSC CGL 2026!")); }

    @Test void uniqueSlugAddsNumber() {
        Set<String> used = Set.of("ssc-cgl-2026", "ssc-cgl-2026-2");
        assertEquals("ssc-cgl-2026-3", Texts.uniqueSlug("SSC CGL 2026", used::contains));
    }

    @Test void similarTitlesScoreHigh() {
        assertTrue(Texts.similarity("UP Police Constable Recruitment 2026", "UP Police Constable Recruitment 2026 notice") >= 0.8);
        assertTrue(Texts.similarity("UP Police SI Recruitment 2026", "UP Police Constable Recruitment 2026") < 0.8);
    }
}
