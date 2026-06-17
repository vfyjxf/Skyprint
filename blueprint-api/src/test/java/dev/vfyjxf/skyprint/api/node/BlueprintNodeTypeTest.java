package dev.vfyjxf.skyprint.api.node;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.placement.PlacementStepType;

import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

final class BlueprintNodeTypeTest {
    @Test
    void nodeTypeDescribesCapabilitiesAndSupportedSteps() {
        Set<BlueprintNodeCapability> capabilities = new HashSet<>();
        capabilities.add(BlueprintNodeCapability.place);
        Set<PlacementStepType> steps = new HashSet<>();
        steps.add(PlacementStepType.placeNode);

        BlueprintNodeType nodeType = new BlueprintNodeType(
                ResourceKey.parse("blueprint:block"),
                "Block",
                capabilities,
                steps);
        capabilities.clear();
        steps.clear();

        assertEquals("Block", nodeType.displayName());
        assertTrue(nodeType.supports(BlueprintNodeCapability.place));
        assertTrue(nodeType.supports(PlacementStepType.placeNode));
        assertFalse(nodeType.supports(BlueprintNodeCapability.configure));
        assertThrows(UnsupportedOperationException.class,
                () -> nodeType.capabilities().add(BlueprintNodeCapability.verify));
        assertThrows(UnsupportedOperationException.class,
                () -> nodeType.supportedStepTypes().add(PlacementStepType.verifyNode));
    }

    @Test
    void nodeTypeDefaultsDisplayNameAndEmptySets() {
        BlueprintNodeType nodeType = new BlueprintNodeType(ResourceKey.parse("mod:machine"), " ", null, null);

        assertEquals("mod:machine", nodeType.displayName());
        assertTrue(nodeType.capabilities().isEmpty());
        assertTrue(nodeType.supportedStepTypes().isEmpty());
    }

    @Test
    void rejectsInvalidInputs() {
        assertThrows(NullPointerException.class, () -> new BlueprintNodeType(null, "Block", Set.of(), Set.of()));
        assertThrows(NullPointerException.class, () -> new BlueprintNodeType(
                ResourceKey.parse("blueprint:block"),
                "Block",
                Collections.singleton(null),
                Set.of()));
        assertThrows(NullPointerException.class, () -> new BlueprintNodeType(
                ResourceKey.parse("blueprint:block"),
                "Block",
                Set.of(),
                Collections.singleton(null)));
        BlueprintNodeType nodeType = new BlueprintNodeType(ResourceKey.parse("blueprint:block"), "Block", Set.of(),
                Set.of());
        assertThrows(NullPointerException.class, () -> nodeType.supports((BlueprintNodeCapability) null));
        assertThrows(NullPointerException.class, () -> nodeType.supports((PlacementStepType) null));
    }
}
