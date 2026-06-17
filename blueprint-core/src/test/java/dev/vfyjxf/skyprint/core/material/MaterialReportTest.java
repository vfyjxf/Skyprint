package dev.vfyjxf.skyprint.core.material;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import dev.vfyjxf.skyprint.core.id.ResourceKey;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class MaterialReportTest {
    @Test
    void aggregatesMatchingRequirements() {
        MaterialReport report = MaterialReport.of(List.of(
                new MaterialRequirement(ResourceKey.parse("minecraft:stone"), 3, false),
                new MaterialRequirement(ResourceKey.parse("minecraft:stone"), 4, false),
                new MaterialRequirement(ResourceKey.parse("minecraft:diamond_pickaxe"), 1, true)));

        assertEquals(7, report.quantity(ResourceKey.parse("minecraft:stone")));
        assertEquals(1, report.quantity(ResourceKey.parse("minecraft:diamond_pickaxe")));
        assertEquals(1, report.nonConsumed().size());
    }

    @Test
    void aggregatesAbstractElementRequirementsAlongsideItemCompatibility() {
        ElementKey configureTool = ElementKey.tool(ResourceKey.parse("mod:configurator"));
        MaterialReport report = MaterialReport.of(List.of(
                new MaterialRequirement(ResourceKey.parse("mod:machine"), 1, false),
                MaterialRequirement.element(ElementRequirement.nonConsumed(configureTool, 1))));

        assertEquals(1, report.quantity(ResourceKey.parse("mod:machine")));
        assertEquals(1, report.elementQuantity(ElementKey.item(ResourceKey.parse("mod:machine"))));
        assertEquals(1, report.elementQuantity(configureTool));
        assertEquals(1, report.nonConsumedElements().get(configureTool));
    }

    @Test
    void constructorDefensivelyCopiesAndExposesImmutableMaps() {
        ResourceKey stone = ResourceKey.parse("minecraft:stone");
        ResourceKey dirt = ResourceKey.parse("minecraft:dirt");
        ResourceKey pickaxe = ResourceKey.parse("minecraft:diamond_pickaxe");
        Map<ResourceKey, Long> consumed = new LinkedHashMap<>();
        consumed.put(stone, 2L);
        Map<ResourceKey, Long> nonConsumed = new LinkedHashMap<>();
        nonConsumed.put(pickaxe, 1L);

        MaterialReport report = new MaterialReport(consumed, nonConsumed);
        consumed.put(dirt, 5L);
        nonConsumed.put(dirt, 1L);

        assertEquals(2, report.quantity(stone));
        assertEquals(1, report.quantity(pickaxe));
        assertEquals(0, report.quantity(dirt));
        assertThrows(UnsupportedOperationException.class, () -> report.consumed().put(dirt, 5L));
        assertThrows(UnsupportedOperationException.class, () -> report.nonConsumed().put(dirt, 1L));
    }

    @Test
    void absentItemQuantityIsZero() {
        MaterialReport report = new MaterialReport(
                Map.of(ResourceKey.parse("minecraft:stone"), 2L),
                Map.of());

        assertEquals(0, report.quantity(ResourceKey.parse("minecraft:dirt")));
    }

    @Test
    void constructorRejectsInvalidQuantities() {
        ResourceKey stone = ResourceKey.parse("minecraft:stone");

        IllegalArgumentException negative = assertThrows(
                IllegalArgumentException.class,
                () -> new MaterialReport(Map.of(stone, -1L), Map.of()));
        IllegalArgumentException zero = assertThrows(
                IllegalArgumentException.class,
                () -> new MaterialReport(Map.of(), Map.of(stone, 0L)));

        assertEquals("Consumed material quantity must be positive for minecraft:stone", negative.getMessage());
        assertEquals("Non-consumed material quantity must be positive for minecraft:stone", zero.getMessage());
    }

    @Test
    void constructorRejectsNullMaps() {
        IllegalArgumentException nullConsumed = assertThrows(
                IllegalArgumentException.class,
                () -> new MaterialReport(null, Map.of()));
        IllegalArgumentException nullNonConsumed = assertThrows(
                IllegalArgumentException.class,
                () -> new MaterialReport(Map.of(), null));

        assertEquals("Consumed materials must not be null", nullConsumed.getMessage());
        assertEquals("Non-consumed materials must not be null", nullNonConsumed.getMessage());
    }

    @Test
    void constructorRejectsNullEntries() {
        ResourceKey stone = ResourceKey.parse("minecraft:stone");
        Map<ResourceKey, Long> nullKey = new HashMap<>();
        nullKey.put(null, 1L);
        Map<ResourceKey, Long> nullValue = new HashMap<>();
        nullValue.put(stone, null);

        IllegalArgumentException nullItem = assertThrows(
                IllegalArgumentException.class,
                () -> new MaterialReport(nullKey, Map.of()));
        IllegalArgumentException nullQuantity = assertThrows(
                IllegalArgumentException.class,
                () -> new MaterialReport(Map.of(), nullValue));

        assertEquals("Consumed material item must not be null", nullItem.getMessage());
        assertEquals("Non-consumed material quantity must not be null for minecraft:stone", nullQuantity.getMessage());
    }

    @Test
    void ofRejectsNullInput() {
        IllegalArgumentException nullRequirements = assertThrows(
                IllegalArgumentException.class,
                () -> MaterialReport.of(null));
        IllegalArgumentException nullRequirement = assertThrows(
                IllegalArgumentException.class,
                () -> MaterialReport.of(Arrays.asList(
                        new MaterialRequirement(ResourceKey.parse("minecraft:stone"), 1, false),
                        null)));

        assertEquals("Material requirements must not be null", nullRequirements.getMessage());
        assertEquals("Material requirement must not be null", nullRequirement.getMessage());
    }

    @Test
    void quantityRejectsNullItem() {
        MaterialReport report = MaterialReport.of(List.of(
                new MaterialRequirement(ResourceKey.parse("minecraft:stone"), 1, false)));

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> report.quantity(null));

        assertEquals("Material item must not be null", exception.getMessage());
    }
}
