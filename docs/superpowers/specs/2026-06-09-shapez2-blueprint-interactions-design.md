# Shapez 2 Style Blueprint Interactions Design

Date: 2026-06-09

Target implementation: Minecraft 1.21.1, NeoForge, ModDevGradle

## Scope

This design covers the next interaction-focused iteration for the Blueprint mod. The goal is to move from a platform-neutral blueprint foundation toward factory-game-style editing, with Shapez 2 as the primary interaction reference.

The first deliverable is not a complete placement executor. It is a stable interaction foundation:

- Box selection in the world.
- Copy and cut semantics from the current selection.
- A player-local blueprint clipboard.
- Paste preview state that follows the current target anchor.
- Rotation, inverse rotation, mirror, inverse mirror, vertical layer movement, cancel, and confirm semantics.
- A thin NeoForge client bridge for key bindings and target-block input.
- Pure Java interaction models and state transitions that can be covered by JUnit.

The first deliverable stops at producing a platform-neutral placement intent. It does not write blocks into the world, consume survival materials, sync full sessions over the network, render final projection visuals, or expose a full blueprint library UI. Those are later plans that build on this interaction state.

## Shapez 2 Reference

Shapez 2 treats blueprints as a selection-driven workflow:

- A selection is made by holding the select-area hotkey, default `Shift`, and dragging with the base selection input, default left click.
- Selection actions include clone/copy, cut, save, destroy, clear contents, and select connected.
- The selection tooltip shows dimensions, counts, blueprint cost, and type breakdowns.
- Copy and cut create a blueprint from the selection. Copy leaves the source in place; cut removes it.
- A selected blueprint becomes a hologram that follows the cursor.
- Blueprint placement supports confirm, cancel, rotate, inverse rotate, mirror, inverse mirror, and vertical transform up/down.
- The latest blueprint can be brought back through paste, default `Ctrl+V`.

This mod should borrow the interaction shape rather than the exact game rules. Minecraft is a first-person 3D world with server authority, survival inventory constraints, block entities, and modded objects. The design therefore maps Shapez 2 concepts onto Minecraft-safe abstractions instead of trying to mimic the UI literally.

Reference checked: https://shapez2.wiki.gg/wiki/Blueprints

## Design Approach

Use an interaction core plus a thin NeoForge bridge.

The interaction core lives in `blueprint-core` and stays pure Java. It models selection boxes, clipboard entries, paste previews, input actions, and interaction results without referencing Minecraft or NeoForge types.

The NeoForge bridge lives in `blueprint-neoforge`. It translates Minecraft key and mouse input into core interaction actions, translates hit results into `Vec3i` anchors, and stores a client-side player interaction session. It must remain thin until server packets, capture adapters, and preview rendering are planned separately.

This approach keeps the most error-prone state transitions testable in normal JUnit while still creating a path to real player interaction.

## Core Interaction Model

### SelectionBox

`SelectionBox` is an immutable inclusive axis-aligned box expressed in `Vec3i` coordinates. It is constructed from any two corners and normalizes them into `min` and `max`.

It provides:

- `min()`
- `max()`
- `size()` as an inclusive `Vec3i`
- `volume()` as a `long`
- `contains(Vec3i position)`
- `translate(Vec3i delta)`

Selection boxes use integer block coordinates. A one-block selection from `(4, 5, 6)` to `(4, 5, 6)` has size `(1, 1, 1)` and volume `1`.

### SelectionSession

`SelectionSession` represents the player selection state:

- `idle`: no selection and no active drag.
- `dragging`: drag started at an anchor and is updating toward the current target.
- `selected`: a stable selection box exists.

Transitions:

- `beginDrag(anchor)` moves from `idle` or `selected` to `dragging`.
- `updateDrag(target)` updates the current box while dragging.
- `commitDrag(target)` moves to `selected`.
- `cancel()` returns to `idle`.
- `clear()` returns to `idle`.

Starting a new drag while selected replaces the previous selection for this first iteration. Additive selections and type filtering are deliberately deferred.

### SelectionSummary

`SelectionSummary` is a platform-neutral summary used for HUD/tooltips and diagnostics. In the first iteration it contains:

- `SelectionBox box`
- `Vec3i dimensions`
- `long volume`
- `int nodeCount`
- `Map<ResourceKey, Integer> nodeTypeCounts`

When the NeoForge bridge does not yet perform real capture, it can show a geometric summary with `nodeCount = 0` and an empty type map. Later capture integration will fill the counts from captured nodes.

### Clipboard

`BlueprintClipboard` stores the latest copied or cut blueprint.

It contains:

- `ClipboardMode mode`: `COPY` or `CUT`
- `BlueprintDocument document`
- `SelectionBox sourceSelection`
- `Transform sourceTransform`
- `Instant-like timestamp` is not required in core because deterministic tests are more valuable for this stage.

The clipboard is in memory for the first iteration. Persistent blueprint history and import/export remain part of the library plan.

Copy and cut differ semantically:

- Copy creates a clipboard entry and leaves source-world handling untouched.
- Cut creates a clipboard entry with mode `CUT`, but does not remove world blocks in this iteration. The eventual server executor will decide whether a cut intent is allowed and how removal is performed.

### PastePreview

`PastePreview` represents a blueprint hologram following the player's current target.

It contains:

- `BlueprintDocument document`
- `Vec3i anchor`
- `Rotation rotation`
- `Mirror mirror`
- `int verticalOffset`

It supports:

- `moveTo(Vec3i anchor)`
- `rotateClockwise()`
- `rotateCounterClockwise()`
- `mirror()`
- `mirrorInverse()`
- `moveUp()`
- `moveDown()`
- `toPlacementIntent()`

Vertical movement is stored separately from anchor movement to match Shapez 2's up/down transform semantics. `toPlacementIntent()` converts the current preview into the platform-neutral intent consumed by later placement planning.

### PlacementIntent

`PlacementIntent` is a pure Java request object. It contains:

- `BlueprintDocument document`
- `Vec3i anchor`
- `Transform transform`
- `ClipboardMode sourceMode`

It is not a placement plan and it is not an executor. It is the bridge between interactive preview and future server-side planning.

## Interaction Controller

`InteractionController` owns a session and consumes high-level actions. It should not know about keyboard scancodes or Minecraft input classes.

Input actions:

- `BEGIN_SELECTION(Vec3i target)`
- `UPDATE_SELECTION(Vec3i target)`
- `COMMIT_SELECTION(Vec3i target)`
- `CANCEL`
- `COPY_SELECTION`
- `CUT_SELECTION`
- `PASTE_CLIPBOARD(Vec3i target)`
- `MOVE_PREVIEW(Vec3i target)`
- `ROTATE_PREVIEW`
- `ROTATE_PREVIEW_INVERSE`
- `MIRROR_PREVIEW`
- `MIRROR_PREVIEW_INVERSE`
- `MOVE_PREVIEW_UP`
- `MOVE_PREVIEW_DOWN`
- `CONFIRM_PREVIEW`

The controller returns `InteractionResult` values:

- Current mode.
- Current selection box, if any.
- Current paste preview, if any.
- Placement intent, only when confirm succeeds.
- Diagnostic messages for invalid actions.

Invalid actions are non-destructive. For example, paste with an empty clipboard leaves the session unchanged and returns a warning result. Confirm with no preview returns no placement intent.

## Blueprint Creation Stub

The first iteration needs copy and cut to produce a `BlueprintDocument`, but real world capture is out of scope. To keep the boundary honest, the core controller depends on a small pure Java service interface:

```java
public interface SelectionCaptureService {
    BlueprintDocument capture(SelectionBox selection, ClipboardMode mode);
}
```

Tests can use deterministic fake capture services. The NeoForge bridge can use a placeholder capture service that creates a geometric placeholder document until the real server capture plan exists.

This prevents UI state work from pretending that world capture is finished.

## NeoForge Client Bridge

The NeoForge bridge adds client-only classes under `blueprint-neoforge`.

Responsibilities:

- Register key mappings for blueprint mode and Shapez 2 inspired actions.
- Track whether the player is in blueprint interaction mode.
- Convert the current block hit result into a core `Vec3i`.
- Forward key and mouse events to `InteractionController`.
- Hold one client-local interaction session per Minecraft client player.
- Expose the current selection, summary, and preview state for later renderer/HUD work.

Suggested default inputs:

- Enter or exit blueprint mode: configurable key, default `B`.
- Begin/update selection: hold `Shift` and drag with left mouse while in blueprint mode.
- Copy selection: `Ctrl+C`.
- Cut selection: `Ctrl+X`.
- Paste latest blueprint: `Ctrl+V`.
- Cancel: `Esc` or right click.
- Confirm preview: left click.
- Rotate preview: `R`.
- Inverse rotate: `Shift+R`.
- Mirror preview: `F`.
- Inverse mirror: `Shift+F`.
- Move preview up: `Shift+E`.
- Move preview down: `Shift+Q`.

These defaults should be represented as NeoForge key mappings where possible. Mouse drag handling may require event-level logic rather than a plain key mapping.

## Survival And Multiplayer Semantics

Survival remains a first-class target, but this interaction slice does not consume inventory or modify world state.

The important design decision is that the client produces intent, not authority:

- Client selection and preview are local interaction conveniences.
- Real capture, validation, material checks, cut removal, and placement execution must be server-authoritative in later plans.
- A future network plan will send selection and preview actions to the server or send a final placement intent for validation.
- A future material plan will turn the confirmed intent into material reports and survival execution checks.

This keeps the first interaction implementation useful without creating insecure client-authoritative placement.

## Non-Goals For This Iteration

The first interaction implementation does not include:

- Real world capture of blocks or block entities.
- Real world placement.
- Inventory consumption or material reservation.
- Server-side multiplayer synchronization.
- Persistent blueprint history.
- Blueprint library GUI.
- Rendering selection outlines or holograms.
- Additive selections.
- Select connected.
- Clear contents.
- Destroy selected region.
- Type filtering from selection tooltip.
- Undo/redo.

These are compatible with the model and should be planned separately.

## Testing Strategy

Most tests should live in `blueprint-core`:

- `SelectionBoxTest`
- `SelectionSessionTest`
- `BlueprintClipboardTest`
- `PastePreviewTest`
- `InteractionControllerTest`

The tests should cover:

- Corner normalization and inclusive dimensions.
- Selection drag transitions.
- Cancel behavior from every mode.
- Copy and cut creating clipboard entries from a selected box.
- Paste failing cleanly when the clipboard is empty.
- Paste preview movement, rotation, mirror, and vertical movement.
- Confirming a preview produces a placement intent.
- Invalid actions do not corrupt previous stable state.

NeoForge tests remain smoke-level for this iteration:

- Key registration classes compile.
- Client bridge can be constructed with fake core services where practical.

Full Minecraft client rendering behavior is deferred until a renderer plan exists.

## Implementation Order

The implementation should be split into focused plans:

1. Core interaction state and tests.
2. Clipboard and placement intent tests.
3. Controller action flow tests.
4. NeoForge key mapping and thin client bridge compile/smoke tests.

Do not start with rendering or networking. Those layers depend on the state model and should not define it.

## Acceptance Criteria

The iteration is complete when:

- The core interaction package exists and has JUnit coverage for selection, clipboard, preview, and controller behavior.
- `blueprint-core` and `blueprint-api` remain free of Minecraft, NeoForge, NBT, `BlockPos`, and `BlockState` references.
- `blueprint-neoforge` contains only thin client bridge code for this slice.
- `./gradlew test` passes.
- The implementation produces a placement intent but does not modify the world.
- Non-goals remain unimplemented.
