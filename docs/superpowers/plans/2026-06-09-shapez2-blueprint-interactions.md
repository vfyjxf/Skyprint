# Shapez 2 Blueprint Interactions Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build the first Shapez 2 inspired blueprint interaction slice: tested core selection, clipboard, paste preview, interaction controller, and a thin NeoForge client bridge.

**Architecture:** Keep interaction semantics in pure Java `blueprint-core`; NeoForge only translates client input and hit targets into core actions. This slice produces placement intents only and does not capture real world data, place blocks, render holograms, sync sessions, or consume survival materials.

**Tech Stack:** Java 21, Gradle 8.14.3, JUnit Jupiter 6.0.3, Minecraft 1.21.1, NeoForge 21.1.233, ModDevGradle 2.0.141.

---

## Sources And Current Context

- Design spec: `docs/superpowers/specs/2026-06-09-shapez2-blueprint-interactions-design.md`.
- Existing foundation includes `blueprint-core`, `blueprint-api`, `blueprint-testkit`, and `blueprint-neoforge`.
- `blueprint-core` already has `Vec3i`, `Rotation`, `Mirror`, `Transform`, `BlueprintDocument`, and `ResourceKey`.
- `blueprint-testkit` has reusable fixtures, but `blueprint-core` tests must not depend on `blueprint-testkit` because that would invert the module dependency direction.
- `blueprint-neoforge` currently has only `BlueprintMod` and a Minecraft-class availability smoke test.
- Local NeoForge 21.1.233 sources contain `RegisterKeyMappingsEvent`, `ClientTickEvent`, `InputEvent`, and `net.minecraft.client.KeyMapping`.
- Local FML loader sources show Java mod constructor injection supports `IEventBus`, `ModContainer`, `FMLModContainer`, and `Dist`. This plan uses `IEventBus`.

## Scope Boundary

Implement:

- Pure Java selection boxes and selection sessions.
- Pure Java clipboard, paste preview, placement intent, and interaction controller.
- Unit tests for state transitions and invalid actions.
- Thin NeoForge client classes for key mappings, target conversion, and local session facade.
- NeoForge compile/smoke tests for the bridge.

Do not implement:

- Real world capture.
- World placement.
- Inventory/material consumption.
- Server packets.
- Client rendering/holograms.
- Persistent blueprint history.
- GUI blueprint library.
- Additive selection, select connected, clear contents, destroy selected, or undo/redo.

## File Structure

Create:

```text
blueprint-core/src/main/java/dev/blueprint/core/interaction/BlueprintClipboard.java
blueprint-core/src/main/java/dev/blueprint/core/interaction/ClipboardMode.java
blueprint-core/src/main/java/dev/blueprint/core/interaction/InteractionAction.java
blueprint-core/src/main/java/dev/blueprint/core/interaction/InteractionController.java
blueprint-core/src/main/java/dev/blueprint/core/interaction/InteractionMode.java
blueprint-core/src/main/java/dev/blueprint/core/interaction/InteractionResult.java
blueprint-core/src/main/java/dev/blueprint/core/interaction/PastePreview.java
blueprint-core/src/main/java/dev/blueprint/core/interaction/PlacementIntent.java
blueprint-core/src/main/java/dev/blueprint/core/interaction/SelectionBox.java
blueprint-core/src/main/java/dev/blueprint/core/interaction/SelectionCaptureService.java
blueprint-core/src/main/java/dev/blueprint/core/interaction/SelectionSession.java
blueprint-core/src/main/java/dev/blueprint/core/interaction/SelectionSummary.java
blueprint-core/src/test/java/dev/blueprint/core/interaction/BlueprintClipboardTest.java
blueprint-core/src/test/java/dev/blueprint/core/interaction/InteractionControllerTest.java
blueprint-core/src/test/java/dev/blueprint/core/interaction/PastePreviewTest.java
blueprint-core/src/test/java/dev/blueprint/core/interaction/SelectionBoxTest.java
blueprint-core/src/test/java/dev/blueprint/core/interaction/SelectionSessionTest.java
blueprint-neoforge/src/main/java/dev/blueprint/neoforge/client/BlueprintClientInteractionBridge.java
blueprint-neoforge/src/main/java/dev/blueprint/neoforge/client/BlueprintKeyMappings.java
blueprint-neoforge/src/main/java/dev/blueprint/neoforge/client/ClientSelectionCaptureService.java
blueprint-neoforge/src/main/java/dev/blueprint/neoforge/client/MinecraftTargetAdapter.java
blueprint-neoforge/src/test/java/dev/blueprint/neoforge/BlueprintClientBridgeSmokeTest.java
```

Modify:

```text
blueprint-core/src/main/java/dev/blueprint/core/math/Mirror.java
blueprint-core/src/main/java/dev/blueprint/core/math/Rotation.java
blueprint-core/src/test/java/dev/blueprint/core/math/TransformTest.java
blueprint-neoforge/src/main/java/dev/blueprint/neoforge/BlueprintMod.java
```

## Task 1: Core Selection Geometry

**Files:**
- Create: `blueprint-core/src/test/java/dev/blueprint/core/interaction/SelectionBoxTest.java`
- Create: `blueprint-core/src/main/java/dev/blueprint/core/interaction/SelectionBox.java`
- Create: `blueprint-core/src/main/java/dev/blueprint/core/interaction/SelectionSummary.java`

- [ ] **Step 1: Write failing selection box tests**

Create `SelectionBoxTest.java`:

```java
package dev.vfyjxf.skyprint.core.interaction;

import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.math.Vec3i;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class SelectionBoxTest {
    @Test
    void normalizesCornersAndUsesInclusiveDimensions() {
        SelectionBox box = SelectionBox.between(new Vec3i(5, 2, -1), new Vec3i(3, 4, 2));

        assertEquals(new Vec3i(3, 2, -1), box.min());
        assertEquals(new Vec3i(5, 4, 2), box.max());
        assertEquals(new Vec3i(3, 3, 4), box.size());
        assertEquals(36L, box.volume());
    }

    @Test
    void containsUsesInclusiveBounds() {
        SelectionBox box = SelectionBox.between(new Vec3i(0, 0, 0), new Vec3i(2, 1, 2));

        assertTrue(box.contains(new Vec3i(0, 0, 0)));
        assertTrue(box.contains(new Vec3i(2, 1, 2)));
        assertFalse(box.contains(new Vec3i(3, 1, 2)));
        assertFalse(box.contains(new Vec3i(2, 2, 2)));
    }

    @Test
    void translatesWithoutMutatingOriginal() {
        SelectionBox box = SelectionBox.between(new Vec3i(0, 0, 0), new Vec3i(1, 1, 1));

        SelectionBox translated = box.translate(new Vec3i(3, -2, 5));

        assertEquals(new Vec3i(0, 0, 0), box.min());
        assertEquals(new Vec3i(3, -2, 5), translated.min());
        assertEquals(new Vec3i(4, -1, 6), translated.max());
    }

    @Test
    void rejectsNullInputs() {
        assertThrows(NullPointerException.class, () -> SelectionBox.between(null, new Vec3i(0, 0, 0)));
        assertThrows(NullPointerException.class, () -> SelectionBox.between(new Vec3i(0, 0, 0), null));
        assertThrows(NullPointerException.class, () -> SelectionBox.between(new Vec3i(0, 0, 0), new Vec3i(1, 1, 1)).contains(null));
        assertThrows(NullPointerException.class, () -> SelectionBox.between(new Vec3i(0, 0, 0), new Vec3i(1, 1, 1)).translate(null));
    }

    @Test
    void summaryCopiesTypeCounts() {
        Map<ResourceKey, Integer> counts = new java.util.HashMap<>();
        counts.put(ResourceKey.parse("blueprint:block"), 3);
        SelectionSummary summary = new SelectionSummary(
                SelectionBox.between(new Vec3i(0, 0, 0), new Vec3i(1, 0, 1)),
                3,
                counts
        );

        counts.put(ResourceKey.parse("blueprint:machine"), 1);

        assertEquals(new Vec3i(2, 1, 2), summary.dimensions());
        assertEquals(4L, summary.volume());
        assertEquals(3, summary.nodeCount());
        assertEquals(Map.of(ResourceKey.parse("blueprint:block"), 3), summary.nodeTypeCounts());
    }
}
```

- [ ] **Step 2: Run test to verify failure**

Run:

```bash
./gradlew :blueprint-core:test --tests dev.vfyjxf.skyprint.core.interaction.SelectionBoxTest
```

Expected: FAIL because `SelectionBox` and `SelectionSummary` do not exist.

- [ ] **Step 3: Implement selection geometry**

Create `SelectionBox.java`:

```java
package dev.vfyjxf.skyprint.core.interaction;

import dev.vfyjxf.skyprint.core.math.Vec3i;

import java.util.Objects;

public record SelectionBox(Vec3i min, Vec3i max) {
    public SelectionBox {
        Objects.requireNonNull(min, "min");
        Objects.requireNonNull(max, "max");
        if (min.x() > max.x() || min.y() > max.y() || min.z() > max.z()) {
            throw new IllegalArgumentException("Selection min must be less than or equal to max");
        }
    }

    public static SelectionBox between(Vec3i first, Vec3i second) {
        Objects.requireNonNull(first, "first");
        Objects.requireNonNull(second, "second");
        return new SelectionBox(
                new Vec3i(
                        Math.min(first.x(), second.x()),
                        Math.min(first.y(), second.y()),
                        Math.min(first.z(), second.z())
                ),
                new Vec3i(
                        Math.max(first.x(), second.x()),
                        Math.max(first.y(), second.y()),
                        Math.max(first.z(), second.z())
                )
        );
    }

    public Vec3i size() {
        return new Vec3i(max.x() - min.x() + 1, max.y() - min.y() + 1, max.z() - min.z() + 1);
    }

    public long volume() {
        Vec3i size = size();
        return (long) size.x() * size.y() * size.z();
    }

    public boolean contains(Vec3i position) {
        Objects.requireNonNull(position, "position");
        return position.x() >= min.x() && position.x() <= max.x()
                && position.y() >= min.y() && position.y() <= max.y()
                && position.z() >= min.z() && position.z() <= max.z();
    }

    public SelectionBox translate(Vec3i delta) {
        Objects.requireNonNull(delta, "delta");
        return new SelectionBox(min.add(delta), max.add(delta));
    }
}
```

Create `SelectionSummary.java`:

```java
package dev.vfyjxf.skyprint.core.interaction;

import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.math.Vec3i;

import java.util.Map;
import java.util.Objects;

public record SelectionSummary(
        SelectionBox box,
        Vec3i dimensions,
        long volume,
        int nodeCount,
        Map<ResourceKey, Integer> nodeTypeCounts
) {
    public SelectionSummary(SelectionBox box, int nodeCount, Map<ResourceKey, Integer> nodeTypeCounts) {
        this(box, box.size(), box.volume(), nodeCount, nodeTypeCounts);
    }

    public SelectionSummary {
        Objects.requireNonNull(box, "box");
        Objects.requireNonNull(dimensions, "dimensions");
        if (volume < 1) {
            throw new IllegalArgumentException("Selection volume must be positive");
        }
        if (nodeCount < 0) {
            throw new IllegalArgumentException("Selection node count must not be negative");
        }
        nodeTypeCounts = Map.copyOf(nodeTypeCounts == null ? Map.of() : nodeTypeCounts);
        nodeTypeCounts.forEach((type, count) -> {
            Objects.requireNonNull(type, "node type");
            Objects.requireNonNull(count, "node type count");
            if (count < 0) {
                throw new IllegalArgumentException("Selection node type count must not be negative");
            }
        });
    }
}
```

- [ ] **Step 4: Run focused test**

Run:

```bash
./gradlew :blueprint-core:test --tests dev.vfyjxf.skyprint.core.interaction.SelectionBoxTest
```

Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add blueprint-core/src/main/java/dev/blueprint/core/interaction/SelectionBox.java \
        blueprint-core/src/main/java/dev/blueprint/core/interaction/SelectionSummary.java \
        blueprint-core/src/test/java/dev/blueprint/core/interaction/SelectionBoxTest.java
git commit -m "feat(core): add blueprint selection boxes"
```

## Task 2: Selection Session State

**Files:**
- Create: `blueprint-core/src/test/java/dev/blueprint/core/interaction/SelectionSessionTest.java`
- Create: `blueprint-core/src/main/java/dev/blueprint/core/interaction/InteractionMode.java`
- Create: `blueprint-core/src/main/java/dev/blueprint/core/interaction/SelectionSession.java`

- [ ] **Step 1: Write failing selection session tests**

Create `SelectionSessionTest.java`:

```java
package dev.vfyjxf.skyprint.core.interaction;

import dev.vfyjxf.skyprint.core.math.Vec3i;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class SelectionSessionTest {
    @Test
    void startsIdle() {
        SelectionSession session = SelectionSession.idle();

        assertEquals(InteractionMode.IDLE, session.mode());
        assertTrue(session.selection().isEmpty());
        assertTrue(session.dragAnchor().isEmpty());
    }

    @Test
    void dragLifecycleCreatesStableSelection() {
        SelectionSession session = SelectionSession.idle()
                .beginDrag(new Vec3i(3, 3, 3))
                .updateDrag(new Vec3i(1, 2, 5));

        assertEquals(InteractionMode.SELECTING, session.mode());
        assertEquals(SelectionBox.between(new Vec3i(3, 3, 3), new Vec3i(1, 2, 5)), session.selection().orElseThrow());

        SelectionSession selected = session.commitDrag(new Vec3i(2, 4, 4));

        assertEquals(InteractionMode.SELECTED, selected.mode());
        assertEquals(SelectionBox.between(new Vec3i(3, 3, 3), new Vec3i(2, 4, 4)), selected.selection().orElseThrow());
        assertTrue(selected.dragAnchor().isEmpty());
    }

    @Test
    void newDragReplacesPreviousSelection() {
        SelectionSession selected = SelectionSession.idle()
                .beginDrag(new Vec3i(0, 0, 0))
                .commitDrag(new Vec3i(1, 1, 1));

        SelectionSession dragging = selected.beginDrag(new Vec3i(10, 0, 10));

        assertEquals(InteractionMode.SELECTING, dragging.mode());
        assertEquals(SelectionBox.between(new Vec3i(10, 0, 10), new Vec3i(10, 0, 10)), dragging.selection().orElseThrow());
    }

    @Test
    void cancelAndClearReturnToIdle() {
        SelectionSession dragging = SelectionSession.idle().beginDrag(new Vec3i(0, 0, 0));
        SelectionSession selected = dragging.commitDrag(new Vec3i(1, 1, 1));

        assertEquals(InteractionMode.IDLE, dragging.cancel().mode());
        assertEquals(InteractionMode.IDLE, selected.clear().mode());
        assertFalse(selected.cancel().selection().isPresent());
    }

    @Test
    void updateAndCommitRequireActiveDrag() {
        SelectionSession idle = SelectionSession.idle();

        assertThrows(IllegalStateException.class, () -> idle.updateDrag(new Vec3i(1, 1, 1)));
        assertThrows(IllegalStateException.class, () -> idle.commitDrag(new Vec3i(1, 1, 1)));
    }
}
```

- [ ] **Step 2: Run test to verify failure**

Run:

```bash
./gradlew :blueprint-core:test --tests dev.vfyjxf.skyprint.core.interaction.SelectionSessionTest
```

Expected: FAIL because `SelectionSession` and `InteractionMode` do not exist.

- [ ] **Step 3: Implement session state**

Create `InteractionMode.java`:

```java
package dev.vfyjxf.skyprint.core.interaction;

public enum InteractionMode {
    IDLE,
    SELECTING,
    SELECTED,
    PREVIEWING
}
```

Create `SelectionSession.java`:

```java
package dev.vfyjxf.skyprint.core.interaction;

import dev.vfyjxf.skyprint.core.math.Vec3i;

import java.util.Objects;
import java.util.Optional;

public record SelectionSession(InteractionMode mode, SelectionBox currentSelection, Vec3i currentDragAnchor) {
    public SelectionSession {
        Objects.requireNonNull(mode, "mode");
        if (mode == InteractionMode.SELECTING && currentDragAnchor == null) {
            throw new IllegalArgumentException("Selecting session requires a drag anchor");
        }
        if ((mode == InteractionMode.SELECTED || mode == InteractionMode.SELECTING) && currentSelection == null) {
            throw new IllegalArgumentException("Selection session requires a selection");
        }
        if (mode != InteractionMode.SELECTING) {
            currentDragAnchor = null;
        }
    }

    public static SelectionSession idle() {
        return new SelectionSession(InteractionMode.IDLE, null, null);
    }

    public Optional<SelectionBox> selection() {
        return Optional.ofNullable(currentSelection);
    }

    public Optional<Vec3i> dragAnchor() {
        return Optional.ofNullable(currentDragAnchor);
    }

    public SelectionSession beginDrag(Vec3i anchor) {
        Objects.requireNonNull(anchor, "anchor");
        return new SelectionSession(InteractionMode.SELECTING, SelectionBox.between(anchor, anchor), anchor);
    }

    public SelectionSession updateDrag(Vec3i target) {
        Objects.requireNonNull(target, "target");
        if (mode != InteractionMode.SELECTING) {
            throw new IllegalStateException("Cannot update selection when not dragging");
        }
        return new SelectionSession(InteractionMode.SELECTING, SelectionBox.between(currentDragAnchor, target), currentDragAnchor);
    }

    public SelectionSession commitDrag(Vec3i target) {
        Objects.requireNonNull(target, "target");
        if (mode != InteractionMode.SELECTING) {
            throw new IllegalStateException("Cannot commit selection when not dragging");
        }
        return new SelectionSession(InteractionMode.SELECTED, SelectionBox.between(currentDragAnchor, target), null);
    }

    public SelectionSession cancel() {
        return idle();
    }

    public SelectionSession clear() {
        return idle();
    }
}
```

- [ ] **Step 4: Run focused tests**

Run:

```bash
./gradlew :blueprint-core:test --tests dev.vfyjxf.skyprint.core.interaction.SelectionSessionTest
```

Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add blueprint-core/src/main/java/dev/blueprint/core/interaction/InteractionMode.java \
        blueprint-core/src/main/java/dev/blueprint/core/interaction/SelectionSession.java \
        blueprint-core/src/test/java/dev/blueprint/core/interaction/SelectionSessionTest.java
git commit -m "feat(core): add selection sessions"
```

## Task 3: Clipboard, Preview, And Placement Intent

**Files:**
- Create: `blueprint-core/src/test/java/dev/blueprint/core/interaction/BlueprintClipboardTest.java`
- Create: `blueprint-core/src/test/java/dev/blueprint/core/interaction/PastePreviewTest.java`
- Modify: `blueprint-core/src/test/java/dev/blueprint/core/math/TransformTest.java`
- Create: `blueprint-core/src/main/java/dev/blueprint/core/interaction/BlueprintClipboard.java`
- Create: `blueprint-core/src/main/java/dev/blueprint/core/interaction/ClipboardMode.java`
- Create: `blueprint-core/src/main/java/dev/blueprint/core/interaction/PastePreview.java`
- Create: `blueprint-core/src/main/java/dev/blueprint/core/interaction/PlacementIntent.java`
- Modify: `blueprint-core/src/main/java/dev/blueprint/core/math/Mirror.java`
- Modify: `blueprint-core/src/main/java/dev/blueprint/core/math/Rotation.java`

- [ ] **Step 1: Write failing clipboard and preview tests**

Create `BlueprintClipboardTest.java`:

```java
package dev.vfyjxf.skyprint.core.interaction;

import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.math.Transform;
import dev.vfyjxf.skyprint.core.math.Vec3i;
import dev.vfyjxf.skyprint.core.model.BlueprintDocument;
import dev.vfyjxf.skyprint.core.model.BlueprintModule;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

final class BlueprintClipboardTest {
    @Test
    void createsCopyAndCutEntries() {
        SelectionBox selection = SelectionBox.between(new Vec3i(0, 0, 0), new Vec3i(2, 0, 2));

        BlueprintClipboard copy = BlueprintClipboard.copy(document(), selection);
        BlueprintClipboard cut = BlueprintClipboard.cut(document(), selection);

        assertEquals(ClipboardMode.COPY, copy.mode());
        assertEquals(ClipboardMode.CUT, cut.mode());
        assertEquals(selection, copy.sourceSelection());
        assertEquals(Transform.IDENTITY, copy.sourceTransform());
    }

    @Test
    void rejectsNullEntries() {
        SelectionBox selection = SelectionBox.between(new Vec3i(0, 0, 0), new Vec3i(0, 0, 0));

        assertThrows(NullPointerException.class, () -> BlueprintClipboard.copy(null, selection));
        assertThrows(NullPointerException.class, () -> BlueprintClipboard.copy(document(), null));
    }

    private static BlueprintDocument document() {
        return new BlueprintDocument(
                ResourceKey.parse("blueprint:test_line"),
                "Test Line",
                "1",
                "1.21.1",
                "0.1.0",
                List.of(new BlueprintModule("root", "Root", List.of(), List.of(), List.of(), Map.of())),
                Map.of("blueprint:block", "1")
        );
    }
}
```

Create `PastePreviewTest.java`:

```java
package dev.vfyjxf.skyprint.core.interaction;

import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.math.Mirror;
import dev.vfyjxf.skyprint.core.math.Rotation;
import dev.vfyjxf.skyprint.core.math.Vec3i;
import dev.vfyjxf.skyprint.core.model.BlueprintDocument;
import dev.vfyjxf.skyprint.core.model.BlueprintModule;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

final class PastePreviewTest {
    @Test
    void movesAndTransformsPreviewWithoutMutatingOriginal() {
        PastePreview preview = PastePreview.create(document(), ClipboardMode.COPY, new Vec3i(1, 2, 3));

        PastePreview transformed = preview
                .moveTo(new Vec3i(4, 5, 6))
                .rotateClockwise()
                .mirror()
                .moveUp();

        assertEquals(new Vec3i(1, 2, 3), preview.anchor());
        assertEquals(Rotation.NONE, preview.rotation());
        assertEquals(Mirror.NONE, preview.mirror());
        assertEquals(0, preview.verticalOffset());

        assertEquals(new Vec3i(4, 5, 6), transformed.anchor());
        assertEquals(Rotation.CLOCKWISE_90, transformed.rotation());
        assertEquals(Mirror.LEFT_RIGHT, transformed.mirror());
        assertEquals(1, transformed.verticalOffset());
    }

    @Test
    void supportsInverseTransformsAndPlacementIntent() {
        PastePreview preview = PastePreview.create(document(), ClipboardMode.CUT, new Vec3i(10, 64, 10))
                .rotateCounterClockwise()
                .mirrorInverse()
                .moveDown();

        PlacementIntent intent = preview.toPlacementIntent();

        assertEquals(Rotation.COUNTERCLOCKWISE_90, intent.transform().rotation());
        assertEquals(Mirror.FRONT_BACK, intent.transform().mirror());
        assertEquals(new Vec3i(10, 63, 10), intent.anchor());
        assertEquals(new Vec3i(10, 63, 10), intent.transform().translation());
        assertEquals(ClipboardMode.CUT, intent.sourceMode());
    }

    @Test
    void rejectsNullInputs() {
        assertThrows(NullPointerException.class, () -> PastePreview.create(null, ClipboardMode.COPY, new Vec3i(0, 0, 0)));
        assertThrows(NullPointerException.class, () -> PastePreview.create(document(), null, new Vec3i(0, 0, 0)));
        assertThrows(NullPointerException.class, () -> PastePreview.create(document(), ClipboardMode.COPY, null));
    }

    private static BlueprintDocument document() {
        return new BlueprintDocument(
                ResourceKey.parse("blueprint:test_line"),
                "Test Line",
                "1",
                "1.21.1",
                "0.1.0",
                List.of(new BlueprintModule("root", "Root", List.of(), List.of(), List.of(), Map.of())),
                Map.of("blueprint:block", "1")
        );
    }
}
```

Modify `TransformTest.java` by adding:

```java
    @Test
    void rotationAndMirrorCycleForPreviewControls() {
        assertEquals(Rotation.CLOCKWISE_90, Rotation.NONE.clockwise());
        assertEquals(Rotation.NONE, Rotation.CLOCKWISE_90.counterClockwise());
        assertEquals(Rotation.COUNTERCLOCKWISE_90, Rotation.NONE.counterClockwise());
        assertEquals(Mirror.LEFT_RIGHT, Mirror.NONE.next());
        assertEquals(Mirror.FRONT_BACK, Mirror.NONE.previous());
    }
```

- [ ] **Step 2: Run tests to verify failure**

Run:

```bash
./gradlew :blueprint-core:test --tests dev.vfyjxf.skyprint.core.interaction.BlueprintClipboardTest --tests dev.vfyjxf.skyprint.core.interaction.PastePreviewTest --tests dev.vfyjxf.skyprint.core.math.TransformTest
```

Expected: FAIL because clipboard/preview types and rotation/mirror helper methods do not exist.

- [ ] **Step 3: Add rotation and mirror helpers**

Modify `Rotation.java` by adding methods inside the enum:

```java
    public Rotation clockwise() {
        return switch (this) {
            case NONE -> CLOCKWISE_90;
            case CLOCKWISE_90 -> CLOCKWISE_180;
            case CLOCKWISE_180 -> COUNTERCLOCKWISE_90;
            case COUNTERCLOCKWISE_90 -> NONE;
        };
    }

    public Rotation counterClockwise() {
        return switch (this) {
            case NONE -> COUNTERCLOCKWISE_90;
            case COUNTERCLOCKWISE_90 -> CLOCKWISE_180;
            case CLOCKWISE_180 -> CLOCKWISE_90;
            case CLOCKWISE_90 -> NONE;
        };
    }
```

Modify `Mirror.java` by adding methods inside the enum:

```java
    public Mirror next() {
        return switch (this) {
            case NONE -> LEFT_RIGHT;
            case LEFT_RIGHT -> FRONT_BACK;
            case FRONT_BACK -> NONE;
        };
    }

    public Mirror previous() {
        return switch (this) {
            case NONE -> FRONT_BACK;
            case FRONT_BACK -> LEFT_RIGHT;
            case LEFT_RIGHT -> NONE;
        };
    }
```

- [ ] **Step 4: Implement clipboard and preview**

Create `ClipboardMode.java`:

```java
package dev.vfyjxf.skyprint.core.interaction;

public enum ClipboardMode {
    COPY,
    CUT
}
```

Create `BlueprintClipboard.java`:

```java
package dev.vfyjxf.skyprint.core.interaction;

import dev.vfyjxf.skyprint.core.math.Transform;
import dev.vfyjxf.skyprint.core.model.BlueprintDocument;

import java.util.Objects;

public record BlueprintClipboard(
        ClipboardMode mode,
        BlueprintDocument document,
        SelectionBox sourceSelection,
        Transform sourceTransform
) {
    public BlueprintClipboard {
        Objects.requireNonNull(mode, "mode");
        Objects.requireNonNull(document, "document");
        Objects.requireNonNull(sourceSelection, "sourceSelection");
        sourceTransform = sourceTransform == null ? Transform.IDENTITY : sourceTransform;
    }

    public static BlueprintClipboard copy(BlueprintDocument document, SelectionBox sourceSelection) {
        return new BlueprintClipboard(ClipboardMode.COPY, document, sourceSelection, Transform.IDENTITY);
    }

    public static BlueprintClipboard cut(BlueprintDocument document, SelectionBox sourceSelection) {
        return new BlueprintClipboard(ClipboardMode.CUT, document, sourceSelection, Transform.IDENTITY);
    }
}
```

Create `PlacementIntent.java`:

```java
package dev.vfyjxf.skyprint.core.interaction;

import dev.vfyjxf.skyprint.core.math.Transform;
import dev.vfyjxf.skyprint.core.math.Vec3i;
import dev.vfyjxf.skyprint.core.model.BlueprintDocument;

import java.util.Objects;

public record PlacementIntent(
        BlueprintDocument document,
        Vec3i anchor,
        Transform transform,
        ClipboardMode sourceMode
) {
    public PlacementIntent {
        Objects.requireNonNull(document, "document");
        Objects.requireNonNull(anchor, "anchor");
        Objects.requireNonNull(transform, "transform");
        Objects.requireNonNull(sourceMode, "sourceMode");
    }
}
```

Create `PastePreview.java`:

```java
package dev.vfyjxf.skyprint.core.interaction;

import dev.vfyjxf.skyprint.core.math.Mirror;
import dev.vfyjxf.skyprint.core.math.Rotation;
import dev.vfyjxf.skyprint.core.math.Transform;
import dev.vfyjxf.skyprint.core.math.Vec3i;
import dev.vfyjxf.skyprint.core.model.BlueprintDocument;

import java.util.Objects;

public record PastePreview(
        BlueprintDocument document,
        ClipboardMode sourceMode,
        Vec3i anchor,
        Rotation rotation,
        Mirror mirror,
        int verticalOffset
) {
    public PastePreview {
        Objects.requireNonNull(document, "document");
        Objects.requireNonNull(sourceMode, "sourceMode");
        Objects.requireNonNull(anchor, "anchor");
        rotation = rotation == null ? Rotation.NONE : rotation;
        mirror = mirror == null ? Mirror.NONE : mirror;
    }

    public static PastePreview create(BlueprintDocument document, ClipboardMode sourceMode, Vec3i anchor) {
        return new PastePreview(document, sourceMode, anchor, Rotation.NONE, Mirror.NONE, 0);
    }

    public PastePreview moveTo(Vec3i anchor) {
        return new PastePreview(document, sourceMode, anchor, rotation, mirror, verticalOffset);
    }

    public PastePreview rotateClockwise() {
        return new PastePreview(document, sourceMode, anchor, rotation.clockwise(), mirror, verticalOffset);
    }

    public PastePreview rotateCounterClockwise() {
        return new PastePreview(document, sourceMode, anchor, rotation.counterClockwise(), mirror, verticalOffset);
    }

    public PastePreview mirror() {
        return new PastePreview(document, sourceMode, anchor, rotation, mirror.next(), verticalOffset);
    }

    public PastePreview mirrorInverse() {
        return new PastePreview(document, sourceMode, anchor, rotation, mirror.previous(), verticalOffset);
    }

    public PastePreview moveUp() {
        return new PastePreview(document, sourceMode, anchor, rotation, mirror, verticalOffset + 1);
    }

    public PastePreview moveDown() {
        return new PastePreview(document, sourceMode, anchor, rotation, mirror, verticalOffset - 1);
    }

    public PlacementIntent toPlacementIntent() {
        Vec3i translatedAnchor = new Vec3i(anchor.x(), anchor.y() + verticalOffset, anchor.z());
        return new PlacementIntent(
                document,
                translatedAnchor,
                new Transform(translatedAnchor, rotation, mirror),
                sourceMode
        );
    }
}
```

- [ ] **Step 5: Run focused tests**

Run:

```bash
./gradlew :blueprint-core:test --tests dev.vfyjxf.skyprint.core.interaction.BlueprintClipboardTest --tests dev.vfyjxf.skyprint.core.interaction.PastePreviewTest --tests dev.vfyjxf.skyprint.core.math.TransformTest
```

Expected: PASS.

- [ ] **Step 6: Commit**

```bash
git add blueprint-core/src/main/java/dev/blueprint/core/interaction/BlueprintClipboard.java \
        blueprint-core/src/main/java/dev/blueprint/core/interaction/ClipboardMode.java \
        blueprint-core/src/main/java/dev/blueprint/core/interaction/PastePreview.java \
        blueprint-core/src/main/java/dev/blueprint/core/interaction/PlacementIntent.java \
        blueprint-core/src/main/java/dev/blueprint/core/math/Mirror.java \
        blueprint-core/src/main/java/dev/blueprint/core/math/Rotation.java \
        blueprint-core/src/test/java/dev/blueprint/core/interaction/BlueprintClipboardTest.java \
        blueprint-core/src/test/java/dev/blueprint/core/interaction/PastePreviewTest.java \
        blueprint-core/src/test/java/dev/blueprint/core/math/TransformTest.java
git commit -m "feat(core): add blueprint clipboard previews"
```

## Task 4: Interaction Controller

**Files:**
- Create: `blueprint-core/src/test/java/dev/blueprint/core/interaction/InteractionControllerTest.java`
- Create: `blueprint-core/src/main/java/dev/blueprint/core/interaction/InteractionAction.java`
- Create: `blueprint-core/src/main/java/dev/blueprint/core/interaction/InteractionController.java`
- Create: `blueprint-core/src/main/java/dev/blueprint/core/interaction/InteractionResult.java`
- Create: `blueprint-core/src/main/java/dev/blueprint/core/interaction/SelectionCaptureService.java`

- [ ] **Step 1: Write failing controller tests**

Create `InteractionControllerTest.java`:

```java
package dev.vfyjxf.skyprint.core.interaction;

import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.math.Vec3i;
import dev.vfyjxf.skyprint.core.model.BlueprintDocument;
import dev.vfyjxf.skyprint.core.model.BlueprintModule;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class InteractionControllerTest {
    private final SelectionCaptureService captureService = (selection, mode) -> document();

    @Test
    void selectsCopiesPastesAndConfirmsIntent() {
        InteractionController controller = new InteractionController(captureService);

        InteractionResult selected = controller.handle(InteractionAction.beginSelection(new Vec3i(0, 0, 0)))
                .then(() -> controller.handle(InteractionAction.updateSelection(new Vec3i(2, 0, 2))))
                .then(() -> controller.handle(InteractionAction.commitSelection(new Vec3i(2, 0, 2))));

        assertEquals(InteractionMode.SELECTED, selected.mode());
        assertEquals(SelectionBox.between(new Vec3i(0, 0, 0), new Vec3i(2, 0, 2)), selected.selection().orElseThrow());

        InteractionResult copied = controller.handle(InteractionAction.copySelection());
        assertTrue(copied.clipboard().isPresent());
        assertEquals(ClipboardMode.COPY, copied.clipboard().orElseThrow().mode());

        InteractionResult previewing = controller.handle(InteractionAction.pasteClipboard(new Vec3i(10, 64, 10)))
                .then(() -> controller.handle(InteractionAction.rotatePreview()))
                .then(() -> controller.handle(InteractionAction.movePreviewUp()));

        assertEquals(InteractionMode.PREVIEWING, previewing.mode());
        assertEquals(new Vec3i(10, 64, 10), previewing.preview().orElseThrow().anchor());

        InteractionResult confirmed = controller.handle(InteractionAction.confirmPreview());

        assertEquals(InteractionMode.SELECTED, confirmed.mode());
        assertTrue(confirmed.placementIntent().isPresent());
        assertEquals(new Vec3i(10, 65, 10), confirmed.placementIntent().orElseThrow().anchor());
    }

    @Test
    void pasteWithoutClipboardReturnsWarningAndKeepsState() {
        InteractionController controller = new InteractionController(captureService);

        InteractionResult result = controller.handle(InteractionAction.pasteClipboard(new Vec3i(1, 2, 3)));

        assertEquals(InteractionMode.IDLE, result.mode());
        assertTrue(result.preview().isEmpty());
        assertEquals(1, result.diagnostics().size());
        assertEquals("Clipboard is empty", result.diagnostics().getFirst());
    }

    @Test
    void invalidCopyAndConfirmAreNonDestructive() {
        InteractionController controller = new InteractionController(captureService);

        InteractionResult copy = controller.handle(InteractionAction.copySelection());
        InteractionResult confirm = controller.handle(InteractionAction.confirmPreview());

        assertEquals(InteractionMode.IDLE, copy.mode());
        assertEquals("No selection to copy", copy.diagnostics().getFirst());
        assertEquals(InteractionMode.IDLE, confirm.mode());
        assertTrue(confirm.placementIntent().isEmpty());
    }

    @Test
    void cancelFromPreviewReturnsToPreviousSelection() {
        InteractionController controller = new InteractionController(captureService);

        controller.handle(InteractionAction.beginSelection(new Vec3i(0, 0, 0)));
        controller.handle(InteractionAction.commitSelection(new Vec3i(1, 0, 1)));
        controller.handle(InteractionAction.copySelection());
        controller.handle(InteractionAction.pasteClipboard(new Vec3i(5, 5, 5)));

        InteractionResult cancelled = controller.handle(InteractionAction.cancel());

        assertEquals(InteractionMode.SELECTED, cancelled.mode());
        assertTrue(cancelled.preview().isEmpty());
        assertTrue(cancelled.selection().isPresent());
    }

    private static BlueprintDocument document() {
        return new BlueprintDocument(
                ResourceKey.parse("blueprint:test_line"),
                "Test Line",
                "1",
                "1.21.1",
                "0.1.0",
                List.of(new BlueprintModule("root", "Root", List.of(), List.of(), List.of(), Map.of())),
                Map.of("blueprint:block", "1")
        );
    }
}
```

- [ ] **Step 2: Run test to verify failure**

Run:

```bash
./gradlew :blueprint-core:test --tests dev.vfyjxf.skyprint.core.interaction.InteractionControllerTest
```

Expected: FAIL because controller types do not exist.

- [ ] **Step 3: Implement action and result records**

Create `SelectionCaptureService.java`:

```java
package dev.vfyjxf.skyprint.core.interaction;

import dev.vfyjxf.skyprint.core.model.BlueprintDocument;

public interface SelectionCaptureService {
    BlueprintDocument capture(SelectionBox selection, ClipboardMode mode);
}
```

Create `InteractionAction.java`:

```java
package dev.vfyjxf.skyprint.core.interaction;

import dev.vfyjxf.skyprint.core.math.Vec3i;

import java.util.Objects;

public record InteractionAction(Type type, Vec3i target) {
    public InteractionAction {
        Objects.requireNonNull(type, "type");
    }

    public static InteractionAction beginSelection(Vec3i target) {
        return targeted(Type.BEGIN_SELECTION, target);
    }

    public static InteractionAction updateSelection(Vec3i target) {
        return targeted(Type.UPDATE_SELECTION, target);
    }

    public static InteractionAction commitSelection(Vec3i target) {
        return targeted(Type.COMMIT_SELECTION, target);
    }

    public static InteractionAction pasteClipboard(Vec3i target) {
        return targeted(Type.PASTE_CLIPBOARD, target);
    }

    public static InteractionAction movePreview(Vec3i target) {
        return targeted(Type.MOVE_PREVIEW, target);
    }

    public static InteractionAction copySelection() {
        return new InteractionAction(Type.COPY_SELECTION, null);
    }

    public static InteractionAction cutSelection() {
        return new InteractionAction(Type.CUT_SELECTION, null);
    }

    public static InteractionAction cancel() {
        return new InteractionAction(Type.CANCEL, null);
    }

    public static InteractionAction rotatePreview() {
        return new InteractionAction(Type.ROTATE_PREVIEW, null);
    }

    public static InteractionAction rotatePreviewInverse() {
        return new InteractionAction(Type.ROTATE_PREVIEW_INVERSE, null);
    }

    public static InteractionAction mirrorPreview() {
        return new InteractionAction(Type.MIRROR_PREVIEW, null);
    }

    public static InteractionAction mirrorPreviewInverse() {
        return new InteractionAction(Type.MIRROR_PREVIEW_INVERSE, null);
    }

    public static InteractionAction movePreviewUp() {
        return new InteractionAction(Type.MOVE_PREVIEW_UP, null);
    }

    public static InteractionAction movePreviewDown() {
        return new InteractionAction(Type.MOVE_PREVIEW_DOWN, null);
    }

    public static InteractionAction confirmPreview() {
        return new InteractionAction(Type.CONFIRM_PREVIEW, null);
    }

    private static InteractionAction targeted(Type type, Vec3i target) {
        return new InteractionAction(type, Objects.requireNonNull(target, "target"));
    }

    public enum Type {
        BEGIN_SELECTION,
        UPDATE_SELECTION,
        COMMIT_SELECTION,
        CANCEL,
        COPY_SELECTION,
        CUT_SELECTION,
        PASTE_CLIPBOARD,
        MOVE_PREVIEW,
        ROTATE_PREVIEW,
        ROTATE_PREVIEW_INVERSE,
        MIRROR_PREVIEW,
        MIRROR_PREVIEW_INVERSE,
        MOVE_PREVIEW_UP,
        MOVE_PREVIEW_DOWN,
        CONFIRM_PREVIEW
    }
}
```

Create `InteractionResult.java`:

```java
package dev.vfyjxf.skyprint.core.interaction;

import java.util.List;
import java.util.Optional;

public record InteractionResult(
        InteractionMode mode,
        SelectionBox currentSelection,
        BlueprintClipboard currentClipboard,
        PastePreview currentPreview,
        PlacementIntent currentPlacementIntent,
        List<String> diagnostics
) {
    public InteractionResult {
        diagnostics = List.copyOf(diagnostics == null ? List.of() : diagnostics);
    }

    public Optional<SelectionBox> selection() {
        return Optional.ofNullable(currentSelection);
    }

    public Optional<BlueprintClipboard> clipboard() {
        return Optional.ofNullable(currentClipboard);
    }

    public Optional<PastePreview> preview() {
        return Optional.ofNullable(currentPreview);
    }

    public Optional<PlacementIntent> placementIntent() {
        return Optional.ofNullable(currentPlacementIntent);
    }

    public InteractionResult then(java.util.function.Supplier<InteractionResult> next) {
        return next.get();
    }
}
```

- [ ] **Step 4: Implement controller**

Create `InteractionController.java`:

```java
package dev.vfyjxf.skyprint.core.interaction;

import dev.vfyjxf.skyprint.core.model.BlueprintDocument;

import java.util.List;
import java.util.Objects;

public final class InteractionController {
    private final SelectionCaptureService captureService;
    private SelectionSession selectionSession = SelectionSession.idle();
    private BlueprintClipboard clipboard;
    private PastePreview preview;

    public InteractionController(SelectionCaptureService captureService) {
        this.captureService = Objects.requireNonNull(captureService, "captureService");
    }

    public InteractionResult handle(InteractionAction action) {
        Objects.requireNonNull(action, "action");
        return switch (action.type()) {
            case BEGIN_SELECTION -> resultWithSelection(selectionSession = selectionSession.beginDrag(action.target()));
            case UPDATE_SELECTION -> updateSelection(action);
            case COMMIT_SELECTION -> resultWithSelection(selectionSession = selectionSession.commitDrag(action.target()));
            case CANCEL -> cancel();
            case COPY_SELECTION -> copyOrCut(ClipboardMode.COPY);
            case CUT_SELECTION -> copyOrCut(ClipboardMode.CUT);
            case PASTE_CLIPBOARD -> paste(action);
            case MOVE_PREVIEW -> transformPreview(action, "No preview to move");
            case ROTATE_PREVIEW -> transformPreview(current -> current.rotateClockwise(), "No preview to rotate");
            case ROTATE_PREVIEW_INVERSE -> transformPreview(current -> current.rotateCounterClockwise(), "No preview to rotate");
            case MIRROR_PREVIEW -> transformPreview(current -> current.mirror(), "No preview to mirror");
            case MIRROR_PREVIEW_INVERSE -> transformPreview(current -> current.mirrorInverse(), "No preview to mirror");
            case MOVE_PREVIEW_UP -> transformPreview(current -> current.moveUp(), "No preview to move");
            case MOVE_PREVIEW_DOWN -> transformPreview(current -> current.moveDown(), "No preview to move");
            case CONFIRM_PREVIEW -> confirmPreview();
        };
    }

    private InteractionResult updateSelection(InteractionAction action) {
        try {
            selectionSession = selectionSession.updateDrag(action.target());
            return resultWithSelection(selectionSession);
        } catch (IllegalStateException exception) {
            return result(List.of(exception.getMessage()));
        }
    }

    private InteractionResult cancel() {
        if (preview != null) {
            preview = null;
            return result(List.of());
        }
        selectionSession = selectionSession.cancel();
        return result(List.of());
    }

    private InteractionResult copyOrCut(ClipboardMode mode) {
        if (selectionSession.selection().isEmpty()) {
            return result(List.of(mode == ClipboardMode.COPY ? "No selection to copy" : "No selection to cut"));
        }
        SelectionBox selection = selectionSession.selection().orElseThrow();
        BlueprintDocument document = captureService.capture(selection, mode);
        clipboard = mode == ClipboardMode.COPY
                ? BlueprintClipboard.copy(document, selection)
                : BlueprintClipboard.cut(document, selection);
        return result(List.of());
    }

    private InteractionResult paste(InteractionAction action) {
        if (clipboard == null) {
            return result(List.of("Clipboard is empty"));
        }
        preview = PastePreview.create(clipboard.document(), clipboard.mode(), action.target());
        return result(List.of());
    }

    private InteractionResult transformPreview(InteractionAction action, String missingMessage) {
        if (preview == null) {
            return result(List.of(missingMessage));
        }
        preview = preview.moveTo(action.target());
        return result(List.of());
    }

    private InteractionResult transformPreview(java.util.function.Function<PastePreview, PastePreview> transform, String missingMessage) {
        if (preview == null) {
            return result(List.of(missingMessage));
        }
        preview = transform.apply(preview);
        return result(List.of());
    }

    private InteractionResult confirmPreview() {
        if (preview == null) {
            return result(List.of("No preview to confirm"));
        }
        PlacementIntent intent = preview.toPlacementIntent();
        preview = null;
        return result(intent, List.of());
    }

    private InteractionResult resultWithSelection(SelectionSession session) {
        return result(List.of());
    }

    private InteractionResult result(List<String> diagnostics) {
        return result(null, diagnostics);
    }

    private InteractionResult result(PlacementIntent placementIntent, List<String> diagnostics) {
        InteractionMode mode = preview != null ? InteractionMode.PREVIEWING : selectionSession.mode();
        return new InteractionResult(
                mode,
                selectionSession.selection().orElse(null),
                clipboard,
                preview,
                placementIntent,
                diagnostics
        );
    }
}
```

- [ ] **Step 5: Run focused test**

Run:

```bash
./gradlew :blueprint-core:test --tests dev.vfyjxf.skyprint.core.interaction.InteractionControllerTest
```

Expected: PASS.

- [ ] **Step 6: Commit**

```bash
git add blueprint-core/src/main/java/dev/blueprint/core/interaction/InteractionAction.java \
        blueprint-core/src/main/java/dev/blueprint/core/interaction/InteractionController.java \
        blueprint-core/src/main/java/dev/blueprint/core/interaction/InteractionResult.java \
        blueprint-core/src/main/java/dev/blueprint/core/interaction/SelectionCaptureService.java \
        blueprint-core/src/test/java/dev/blueprint/core/interaction/InteractionControllerTest.java
git commit -m "feat(core): add blueprint interaction controller"
```

## Task 5: NeoForge Thin Client Bridge

**Files:**
- Create: `blueprint-neoforge/src/main/java/dev/blueprint/neoforge/client/BlueprintClientInteractionBridge.java`
- Create: `blueprint-neoforge/src/main/java/dev/blueprint/neoforge/client/BlueprintKeyMappings.java`
- Create: `blueprint-neoforge/src/main/java/dev/blueprint/neoforge/client/ClientSelectionCaptureService.java`
- Create: `blueprint-neoforge/src/main/java/dev/blueprint/neoforge/client/MinecraftTargetAdapter.java`
- Create: `blueprint-neoforge/src/test/java/dev/blueprint/neoforge/BlueprintClientBridgeSmokeTest.java`
- Modify: `blueprint-neoforge/src/main/java/dev/blueprint/neoforge/BlueprintMod.java`

- [ ] **Step 1: Write failing NeoForge smoke test**

Create `BlueprintClientBridgeSmokeTest.java`:

```java
package dev.vfyjxf.skyprint.neoforge;

import dev.vfyjxf.skyprint.core.interaction.InteractionAction;
import dev.vfyjxf.skyprint.core.interaction.InteractionMode;
import dev.vfyjxf.skyprint.core.math.Vec3i;
import dev.vfyjxf.skyprint.neoforge.client.BlueprintClientInteractionBridge;
import dev.vfyjxf.skyprint.neoforge.client.BlueprintKeyMappings;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class BlueprintClientBridgeSmokeTest {
    @Test
    void keyMappingsAreCreated() {
        assertNotNull(BlueprintKeyMappings.TOGGLE_MODE);
        assertNotNull(BlueprintKeyMappings.COPY);
        assertNotNull(BlueprintKeyMappings.PASTE);
    }

    @Test
    void bridgeCanDriveCoreSessionWithSyntheticTargets() {
        BlueprintClientInteractionBridge bridge = BlueprintClientInteractionBridge.createForTests();

        assertEquals(InteractionMode.IDLE, bridge.currentResult().mode());
        bridge.setBlueprintModeEnabled(true);
        bridge.handleCoreAction(InteractionAction.beginSelection(new Vec3i(0, 0, 0)));
        bridge.handleCoreAction(InteractionAction.commitSelection(new Vec3i(1, 0, 1)));

        assertTrue(bridge.currentResult().selection().isPresent());
        assertEquals(InteractionMode.SELECTED, bridge.currentResult().mode());
    }
}
```

- [ ] **Step 2: Run test to verify failure**

Run:

```bash
./gradlew :blueprint-neoforge:test --tests dev.vfyjxf.skyprint.neoforge.BlueprintClientBridgeSmokeTest
```

Expected: FAIL because NeoForge bridge classes do not exist.

- [ ] **Step 3: Add key mappings**

Create `BlueprintKeyMappings.java`:

```java
package dev.vfyjxf.skyprint.neoforge.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import org.lwjgl.glfw.GLFW;

public final class BlueprintKeyMappings {
    public static final String CATEGORY = "key.categories.blueprint";

    public static final KeyMapping TOGGLE_MODE = key("key.blueprint.toggle_mode", GLFW.GLFW_KEY_B);
    public static final KeyMapping COPY = key("key.blueprint.copy", GLFW.GLFW_KEY_C);
    public static final KeyMapping CUT = key("key.blueprint.cut", GLFW.GLFW_KEY_X);
    public static final KeyMapping PASTE = key("key.blueprint.paste", GLFW.GLFW_KEY_V);
    public static final KeyMapping CANCEL = key("key.blueprint.cancel", GLFW.GLFW_KEY_ESCAPE);
    public static final KeyMapping ROTATE = key("key.blueprint.rotate", GLFW.GLFW_KEY_R);
    public static final KeyMapping MIRROR = key("key.blueprint.mirror", GLFW.GLFW_KEY_F);
    public static final KeyMapping MOVE_UP = key("key.blueprint.move_up", GLFW.GLFW_KEY_E);
    public static final KeyMapping MOVE_DOWN = key("key.blueprint.move_down", GLFW.GLFW_KEY_Q);

    private BlueprintKeyMappings() {
    }

    public static void register(RegisterKeyMappingsEvent event) {
        event.register(TOGGLE_MODE);
        event.register(COPY);
        event.register(CUT);
        event.register(PASTE);
        event.register(CANCEL);
        event.register(ROTATE);
        event.register(MIRROR);
        event.register(MOVE_UP);
        event.register(MOVE_DOWN);
    }

    private static KeyMapping key(String id, int keyCode) {
        return new KeyMapping(id, KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, keyCode, CATEGORY);
    }
}
```

- [ ] **Step 4: Add geometry-only capture service and target adapter**

Create `ClientSelectionCaptureService.java`:

```java
package dev.vfyjxf.skyprint.neoforge.client;

import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.interaction.ClipboardMode;
import dev.vfyjxf.skyprint.core.interaction.SelectionBox;
import dev.vfyjxf.skyprint.core.interaction.SelectionCaptureService;
import dev.vfyjxf.skyprint.core.math.Transform;
import dev.vfyjxf.skyprint.core.math.Vec3i;
import dev.vfyjxf.skyprint.core.model.BlueprintDocument;
import dev.vfyjxf.skyprint.core.model.BlueprintModule;
import dev.vfyjxf.skyprint.core.model.BlueprintNode;
import dev.vfyjxf.skyprint.core.model.PlacementStrategy;

import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ClientSelectionCaptureService implements SelectionCaptureService {
    @Override
    public BlueprintDocument capture(SelectionBox selection, ClipboardMode mode) {
        BlueprintNode marker = new BlueprintNode(
                "selection",
                ResourceKey.parse("blueprint:selection_preview"),
                new Vec3i(0, 0, 0),
                Transform.IDENTITY,
                BlueprintData.object(Map.of(
                        "mode", BlueprintData.string(mode.name().toLowerCase(java.util.Locale.ROOT)),
                        "volume", BlueprintData.integer((int) Math.min(selection.volume(), Integer.MAX_VALUE))
                )),
                Set.of("client-selection"),
                PlacementStrategy.REQUIRE_EMPTY,
                List.of()
        );
        BlueprintModule root = new BlueprintModule(
                "root",
                "Client Selection",
                List.of(marker),
                List.of(),
                List.of(),
                Map.of()
        );
        return new BlueprintDocument(
                ResourceKey.parse("blueprint:client_selection"),
                "Client Selection",
                "1",
                "1.21.1",
                "0.1.0",
                List.of(root),
                Map.of("blueprint:selection_preview", "1")
        );
    }
}
```

Create `MinecraftTargetAdapter.java`:

```java
package dev.vfyjxf.skyprint.neoforge.client;

import dev.vfyjxf.skyprint.core.math.Vec3i;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.Optional;

public final class MinecraftTargetAdapter {
    public Optional<Vec3i> currentBlockTarget(Minecraft minecraft) {
        if (minecraft == null || minecraft.hitResult == null || minecraft.hitResult.getType() != HitResult.Type.BLOCK) {
            return Optional.empty();
        }
        BlockHitResult blockHit = (BlockHitResult) minecraft.hitResult;
        return Optional.of(new Vec3i(blockHit.getBlockPos().getX(), blockHit.getBlockPos().getY(), blockHit.getBlockPos().getZ()));
    }
}
```

- [ ] **Step 5: Add client bridge**

Create `BlueprintClientInteractionBridge.java`:

```java
package dev.vfyjxf.skyprint.neoforge.client;

import dev.vfyjxf.skyprint.core.interaction.InteractionAction;
import dev.vfyjxf.skyprint.core.interaction.InteractionController;
import dev.vfyjxf.skyprint.core.interaction.InteractionMode;
import dev.vfyjxf.skyprint.core.interaction.InteractionResult;
import dev.vfyjxf.skyprint.core.interaction.SelectionCaptureService;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.ClientTickEvent;

public final class BlueprintClientInteractionBridge {
    private final InteractionController controller;
    private final MinecraftTargetAdapter targetAdapter;
    private boolean blueprintModeEnabled;
    private InteractionResult currentResult;

    public BlueprintClientInteractionBridge(SelectionCaptureService captureService, MinecraftTargetAdapter targetAdapter) {
        this.controller = new InteractionController(captureService);
        this.targetAdapter = targetAdapter;
        this.currentResult = new InteractionResult(InteractionMode.IDLE, null, null, null, null, java.util.List.of());
    }

    public static BlueprintClientInteractionBridge createForTests() {
        return new BlueprintClientInteractionBridge(new ClientSelectionCaptureService(), new MinecraftTargetAdapter());
    }

    public boolean isBlueprintModeEnabled() {
        return blueprintModeEnabled;
    }

    public void setBlueprintModeEnabled(boolean blueprintModeEnabled) {
        this.blueprintModeEnabled = blueprintModeEnabled;
    }

    public InteractionResult currentResult() {
        return currentResult;
    }

    public InteractionResult handleCoreAction(InteractionAction action) {
        currentResult = controller.handle(action);
        return currentResult;
    }

    public void onClientTick(ClientTickEvent.Post event) {
        if (!blueprintModeEnabled) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        targetAdapter.currentBlockTarget(minecraft)
                .ifPresent(target -> {
                    if (currentResult.preview().isPresent()) {
                        handleCoreAction(InteractionAction.movePreview(target));
                    }
                });
    }
}
```

- [ ] **Step 6: Wire mod event registration**

Modify `BlueprintMod.java` to:

```java
package dev.vfyjxf.skyprint.neoforge;

import dev.vfyjxf.skyprint.neoforge.client.BlueprintKeyMappings;
import net.neoforged.fml.common.Mod;
import net.neoforged.bus.api.IEventBus;

@Mod(BlueprintMod.MOD_ID)
public final class BlueprintMod {
    public static final String MOD_ID = "blueprint";

    public BlueprintMod(IEventBus modBus) {
        modBus.addListener(BlueprintKeyMappings::register);
    }
}
```

- [ ] **Step 7: Run focused NeoForge test**

Run:

```bash
./gradlew :blueprint-neoforge:test --tests dev.vfyjxf.skyprint.neoforge.BlueprintClientBridgeSmokeTest
```

Expected: PASS.

- [ ] **Step 8: Commit**

```bash
git add blueprint-neoforge/src/main/java/dev/blueprint/neoforge/BlueprintMod.java \
        blueprint-neoforge/src/main/java/dev/blueprint/neoforge/client/BlueprintClientInteractionBridge.java \
        blueprint-neoforge/src/main/java/dev/blueprint/neoforge/client/BlueprintKeyMappings.java \
        blueprint-neoforge/src/main/java/dev/blueprint/neoforge/client/ClientSelectionCaptureService.java \
        blueprint-neoforge/src/main/java/dev/blueprint/neoforge/client/MinecraftTargetAdapter.java \
        blueprint-neoforge/src/test/java/dev/blueprint/neoforge/BlueprintClientBridgeSmokeTest.java
git commit -m "feat(neoforge): add blueprint client interaction bridge"
```

## Task 6: Full Verification

**Files:**
- No new files.

- [ ] **Step 1: Run all tests**

Run:

```bash
./gradlew test
```

Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 2: Confirm core and API remain platform-neutral**

Run:

```bash
rg -n "net\\.minecraft|net\\.neoforged|NBT|BlockPos|BlockState" blueprint-core blueprint-api
```

Expected: no output.

- [ ] **Step 3: Confirm this slice did not implement out-of-scope systems**

Run:

```bash
rg -n "Packet|GameTest|RenderLevelStageEvent|LevelRenderer|setBlock|destroyBlock|removeBlock|Inventory|ServerPlayer" blueprint-core blueprint-api blueprint-neoforge/src/main/java
```

Expected: no output, except harmless references if NeoForge/Minecraft source-generated imports are not under project source. If project source has matches, inspect them and remove out-of-scope behavior.

- [ ] **Step 4: Check git status**

Run:

```bash
git status --short
```

Expected: only pre-existing `.DS_Store` files may remain untracked. No source or docs files should be unstaged.

## Self-Review Checklist

- Spec coverage: Tasks cover selection boxes, selection session, clipboard, paste preview, placement intent, interaction controller, NeoForge key mappings, target adapter, and bridge smoke tests.
- Non-goal protection: Verification scans for networking, renderer, world mutation, GameTest, inventory, and server-player concepts.
- Platform boundary: Core and API import scan remains required.
- Testability: Interaction logic is in `blueprint-core` and covered by focused JUnit tests.
- Type consistency: `InteractionMode.PREVIEWING`, `ClipboardMode`, `PastePreview`, `PlacementIntent`, and `SelectionCaptureService` names match the design spec.
