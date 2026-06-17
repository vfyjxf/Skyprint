package dev.vfyjxf.skyprint.testkit;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

final class BlueprintFixturesTest {
    @Test
    void createsSingleBlockDocument() {
        assertEquals("blueprint:test_line", BlueprintFixtures.singleBlockDocument().id().toString());
        assertEquals(1, BlueprintFixtures.singleBlockDocument().modules().getFirst().nodes().size());
    }
}
