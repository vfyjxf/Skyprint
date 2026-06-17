# Blueprint Mod Design

Date: 2026-06-08

Target implementation: Minecraft 1.21.1, NeoForge, ModDevGradle

## Scope

This design describes a complete blueprint mod, not a minimum viable implementation. The mod should support multiple play styles, with survival mode treated as a first-class scenario. The first user-facing entry point is command-based, but the underlying system must be suitable for projection, material planning, validation, manual assistance, guided placement, batch survival placement, creative placement, and later GUI integration.

The design is version-independent in the architectural sense: the core blueprint model and planning engine must not depend on Minecraft, NeoForge, NBT, registries, `BlockPos`, `BlockState`, or any other platform type. Blueprint data is not promised to be portable across Minecraft versions. Platform-specific migration and compatibility are explicit responsibilities of the NeoForge integration layer and adapters.

The mod uses a self-owned blueprint format. It does not target Sponge schematic, Litematica, or other external formats in the first design.

## Architecture

Use a core engine plus a NeoForge platform integration layer.

### Blueprint Core

`blueprint-core` is pure Java. It defines:

- Blueprint documents, modules, nodes, ports, constraints, parameters, and module instances.
- Resolved blueprint graphs after module references, transforms, and parameter bindings are expanded.
- Validation reports, material reports, placement plans, placement steps, and execution state.
- Platform-neutral structured data used by adapters.
- File format read/write abstractions and rebuildable indexes.

It must not reference Minecraft or NeoForge classes.

### Blueprint Runtime API

`blueprint-api` is the stable compatibility surface for other mods. It may depend on core but not on NeoForge. Other mods use this API to describe blueprint-aware behavior without coupling the core engine to their internals.

Primary extension points:

- `BlueprintNodeType`
- `CaptureAdapter`
- `PlacementAdapter`
- `ConfigSerializer`
- `MaterialResolver`
- `ConstraintProvider`
- `NodeSchema`
- `PreviewAdapter`
- `PlacementPolicy`

The API must treat blocks, block entities, entities, markers, links, machine ports, and other future objects as different blueprint node kinds. Blocks are an important built-in node kind, not the root assumption of the system.

### NeoForge Platform Integration

`blueprint-neoforge` targets Minecraft 1.21.1 with NeoForge and ModDevGradle. This layer includes both platform integration and built-in vanilla adapters because vanilla handling cannot be cleanly separated from platform world access.

Responsibilities:

- Commands and permissions.
- World scanning, capture, dry-run checks, and actual placement.
- Player selection state, preview sessions, and placement sessions.
- Server-side blueprint library storage.
- Network packets and client projection data.
- Vanilla block, block entity, entity, material, and preview adapters.
- Security restrictions for sensitive vanilla content.
- NeoForge test integration and Game Tests.

## Core Data Model

The top-level file model is `BlueprintDocument`. It contains metadata, modules, resources, dependency declarations, format versions, adapter versions, default parameters, and validation summaries.

The core reusable unit is `BlueprintModule`. A module can be captured, saved, previewed, validated, placed, or referenced by another module.

### Nodes

`BlueprintNode` represents any object that can be captured, validated, previewed, or placed. A node contains:

- Stable node ID.
- Node type ID.
- Local position and transform.
- Platform-neutral configuration data.
- Tags.
- Material declarations or resolver references.
- Placement strategy.
- Optional occupancy and dependency metadata.

Node configuration uses a platform-neutral `BlueprintData` tree with strings, numbers, booleans, lists, maps, binary payloads, and resource identifiers. The core engine stores and validates this data structurally, but it does not interpret Minecraft NBT.

### Modules, Instances, And Parameters

`ModuleInstance` references another module and supplies:

- Transform.
- Parameter bindings.
- Port connections.
- Instance ID and tags.

Blueprints support static module composition, not automatic layout generation. Supported transforms are translation, horizontal rotation in 90-degree increments, horizontal mirroring, and composed transforms. Transforms must update local positions, port directions, block-facing data through adapters, occupancy indexes, and constraints.

`BlueprintParameter` supports reusable configuration such as channel names, colors, redstone modes, port names, and adapter-defined values. The first design does not include a template language, conditional generation, or loops.

### Ports

`BlueprintPort` describes module connection points. It has an ID, type, local position, direction, tags, and optional parameter data.

Built-in port families:

- `item`
- `fluid`
- `energy`
- `redstone`
- `logic`
- `structure`
- `access`

Compatibility mods can register custom port types, such as gas, network channel, or mechanical rotation. Port connections express semantic compatibility and alignment. They do not auto-generate pipes, cables, or layouts.

### Constraints

`BlueprintConstraint` covers:

- Structural validity.
- Space occupancy.
- Port compatibility.
- Placement prerequisites.
- Adapter-defined rules.
- Dependency ordering.

Validation output is a `ValidationReport` with errors, warnings, info entries, and optional fix suggestions. Validation must identify the affected blueprint, module, instance, node, port, coordinate, adapter, and dependency whenever possible.

## File Format And Data Management

Blueprint files use a self-owned ZIP container. Recommended extension: `.fblueprint`.

Physical layout:

- `manifest.json`: document ID, name, author, description, created Minecraft version, created mod version, format version, dependency declarations, module list, adapter versions, and validation digest.
- `modules/<module-id>/module.json`: module metadata, parameters, ports, constraints, module instances, transform information, and space index summary.
- `modules/<module-id>/nodes/<chunk>.bin`: partitioned node data.
- `resources/`: preview images, icons, documentation, and adapter-owned resource blobs.
- `schemas/`: optional schema snapshots used for diagnostics.

Nodes are partitioned by module-local space, for example in 16x16x16 sections. The exact partition size can be configurable, but the storage API must support reading the manifest, reading module summaries, and streaming node partitions without loading the whole blueprint.

Indexes are rebuildable. Space indexes, material summaries, preview summaries, and validation caches improve performance but are never the sole source of truth.

Writes are transactional. The writer creates a temporary file, validates it, then atomically replaces the target file. A failed write must not corrupt the existing blueprint.

Blueprint libraries are server-authoritative:

- Personal namespace per player.
- Shared namespace per world or server.
- Import/export commands.
- Manifest inspection without loading the whole file.
- Dependency and adapter diagnostics.

Runtime sessions are separate from persistent documents:

- Capture sessions.
- Preview sessions.
- Validation sessions.
- Placement sessions.

The server owns authoritative session state. Clients receive only the data needed for display and interaction.

## Capture And Adapter API

Capture is a three-stage pipeline.

1. The platform layer scans a region, selected object, module anchor, or adapter-defined source and produces capture candidates.
2. Registered adapters convert platform objects into blueprint nodes, ports, constraints, material declarations, and preview hints.
3. The core normalizes and validates the result, producing diagnostics for missing schemas, unsupported data, dropped fields, conflicting occupancy, invalid references, or incompatible ports.

Adapters must distinguish:

- `StructuralConfig`: persistent structure and configuration needed to recreate the intended object.
- `ContentData`: inventories, stored items, fluids, energy, or user content.
- `RuntimeState`: progress, timers, random state, current power level, transient redstone state, and other values that should not usually be saved.

The core format can represent all three categories, but built-in vanilla behavior saves structural configuration by default, saves content only when explicitly enabled, and does not save runtime state by default.

### Built-In Vanilla Strategy

The NeoForge integration includes vanilla adapters:

- Normal blocks save block ID, full block state properties, local position, and material needs.
- Directional, waterlogged, shape, mode, and similar block properties are saved as platform-neutral key/value data.
- Block entities save structural configuration and filter out inventories, burn time, cooldowns, random seeds, progress, and other runtime fields by default.
- Containers save the container block, custom name, lock data, and structural settings; inventory contents are excluded by default.
- Signs and hanging signs save text, color, and glowing state, with optional sensitive-text filtering.
- Redstone components save orientation, delay, mode, and structural settings; instantaneous power state is not stable configuration.
- Command blocks, structure blocks, jigsaw blocks, and similar sensitive content have adapters but are disabled or permission-gated by default.
- Entities are supported through the node API. Built-in entity capture is conservative and whitelist-based.

Any dropped field or unsupported object must be reported.

## Module Composition And Validation

Resolving a blueprint produces a `ResolvedBlueprintGraph`. This graph expands module instances, applies transforms, resolves parameter bindings, builds port connections, and produces a flattened view for validation, material calculation, preview, or placement.

Validation layers:

1. Structural validation: referenced modules, parameters, schemas, and node IDs exist.
2. Space validation: bounding boxes, occupancy, overlap, and transformed coordinates are coherent.
3. Port validation: connected ports have compatible type, direction, capacity, channel, tags, and adapter-defined properties.
4. Placement validation: target space satisfies node preconditions, dependencies are satisfiable, attachment faces exist, fluids and gravity are handled correctly, and strict conflict rules pass.
5. Adapter validation: custom rules from machine, pipe, entity, or other mod adapters pass.

Default placement conflict behavior is strict. The target position must satisfy the node's precondition. Existing matching blocks, soft replacement, skip-existing behavior, or adapter-defined tolerance require explicit strategy or execution options.

The system does not perform automatic factory layout. It can align modules by anchor or port and validate their compatibility, but it does not arrange an arbitrary graph of modules into a layout.

## Placement, Materials, And Executors

Placement is not a direct world-writing loop. It is a plan, validate, execute workflow.

### Placement Plan

`PlacementPlan` is built from a blueprint, target anchor, transform, parameters, execution mode, and world snapshot summary. It outputs ordered `PlacementStep` entries such as:

- Place node.
- Configure block entity.
- Place optional entity.
- Run adapter post-processing.
- Verify neighbor or port state.
- Emit preview update.

Adapters declare ordering constraints. Examples include supports before attached blocks, blocks before block entity configuration, water handling before final verification, and multi-block structures before post-processing.

### Materials

Materials are resolved through `MaterialResolver`. The system must not assume a block maps to exactly one item.

Material reports support:

- Alternative material groups.
- Component- or configuration-sensitive requirements.
- Consumables.
- Tools.
- Catalysts or non-consumed requirements.
- Adapter-declared unknown material needs.

Survival placement starts with a dry-run material check. Real execution uses an `InventoryProvider` abstraction for player inventory, nearby containers, or future storage integrations. The core only sees material requests and consume results.

### Executors

Executor types:

- `PreviewExecutor`: projection, conflicts, and materials only.
- `ManualAssistExecutor`: player manually places; the mod highlights next steps and required materials.
- `GuidedPlacementExecutor`: player triggers actions while the mod helps select target, item, orientation, and configuration.
- `BatchSurvivalExecutor`: rate-limited survival placement that consumes materials, observes tick budgets, and reports failures.
- `CreativeExecutor`: permission-gated placement without material consumption.
- `ExternalPolicyExecutor`: extension point for claims, permissions, economy, quotas, and server governance.

Each step supports dry-run, apply, and verify. The system guarantees step-level consistency and resumable session state, not full rollback of an entire build, because the world may change during placement.

## Commands And Player Workflow

The first interaction model is command-first. The main command is `/blueprint`; `/bp` can be an alias.

### Capture And Module Commands

- `/bp select pos1`
- `/bp select pos2`
- `/bp capture <name> [--namespace personal|shared] [--module <id>]`
- `/bp capture entity|block|adapter ...`
- `/bp anchor add <id> <x> <y> <z> [direction]`
- `/bp port add <id> <type> [direction] [tags]`
- `/bp constraint add ...`
- `/bp module create|rename|delete|list`

### Library Commands

- `/bp list [personal|shared]`
- `/bp info <blueprint>`
- `/bp inspect <blueprint> [module]`
- `/bp copy <source> <target>`
- `/bp delete <blueprint>`
- `/bp export <blueprint>`
- `/bp import <file>`
- `/bp validate <blueprint>`

### Preview And Validation Commands

- `/bp preview <blueprint> [module] [rotation] [mirror]`
- `/bp move|rotate|mirror`
- `/bp validate placement`
- `/bp materials <blueprint>`
- `/bp conflicts`
- `/bp clearpreview`

### Placement Commands

- `/bp place plan`
- `/bp place start --mode preview|manual|guided|batch|creative`
- `/bp place pause|resume|cancel|status`
- `/bp place step`
- `/bp place report`

Command output must be diagnostic. It should list missing adapters, version mismatches, conflicts, missing materials, invalid ports, and failed placement steps with enough coordinates and IDs to act on the problem.

## Networking, Preview, And Performance

The server is authoritative for capture, save, validation, placement planning, and execution. Clients send requests and render server-provided preview and report data.

Packet groups:

- `SelectionPacket`
- `PreviewCreatePacket`
- `PreviewChunkPacket`
- `PreviewUpdatePacket`
- `ReportPacket`
- `PlacementControlPacket`
- `AdapterDiagnosticPacket`

Preview data is lightweight. The client does not need the full blueprint file. The platform layer uses preview adapters to generate renderable summaries.

Projection states:

- Normal nodes: translucent projection.
- Satisfied nodes: subdued or optionally hidden.
- Conflict nodes: red highlight.
- Missing-material nodes: yellow or orange highlight.
- Ports: directional marker with type color.
- Module boundaries: line box.
- Anchors: distinct marker.
- Unsupported nodes: placeholder box and diagnostic label.

Performance target is thousands to tens of thousands of nodes, with large factory blueprints up to the low hundreds of thousands handled by partitioning and batching. The first design does not target million-node world-scale builds.

Strategies:

- Partition node data by module and local space.
- Validate and preview by partition.
- Generate and execute placement plans in batches.
- Enforce per-tick budgets.
- Keep rebuildable material and space indexes.
- Render nearby or visible preview partitions only.
- Page long reports.
- Avoid large single network packets.

## Errors, Safety, And Policy

Every major workflow returns structured results:

- `BlueprintLoadResult`
- `CaptureResult`
- `ValidationReport`
- `MaterialReport`
- `PlacementPlanResult`
- `PlacementExecutionReport`

Errors block save or placement by default. Warnings allow continuation but must be visible. Info entries provide diagnostics and performance notes. A privileged configuration may allow saving an invalid blueprint as a read-only diagnostic artifact.

Security requirements:

- Shared library writes require permission.
- Sensitive vanilla content is disabled or permission-gated by default.
- Clients cannot submit arbitrary blueprints directly for server execution.
- Imports validate manifest size, file count, node count, dependency declarations, schema data, and compression behavior before accepting data.
- Placement calls a `PlacementPolicy` hook before execution.
- Batch placement has tick budgets, count limits, and session timeouts.

Server management integrations such as claims, quotas, economy, and region protection are not built into the core design. They integrate through policy and executor APIs.

## Testing Strategy

Testing must combine pure JUnit tests, NeoForge-aware JUnit tests, ephemeral server tests, and Game Tests.

The test setup is based on the official NeoForge toolchain documentation. ModDevGradle supports JUnit unit testing for mods and can load test classes in the mod context. With `net.neoforged:testframework:<neoforge version>`, JUnit tests can also run against an ephemeral `MinecraftServer`. NeoForge Game Tests cover in-game structure-based behavior and can be run through the `gameTestServer` run configuration.

### Core JUnit

`blueprint-core` uses JUnit Jupiter without Minecraft dependencies.

Coverage:

- Model serialization and deserialization.
- Module expansion and transforms.
- Port connection rules.
- Constraint validation.
- Space conflict detection.
- Material aggregation.
- Placement plan sorting.
- File format read/write.
- Corrupt file handling and index rebuild.

### NeoForge JUnit With ModDevGradle

`blueprint-neoforge` uses ModDevGradle's unit test integration with JUnit so tests can run with Minecraft classes available in the mod context.

Coverage:

- Vanilla capture adapters.
- Block state and platform-neutral data conversion.
- Block entity configuration filtering.
- Material resolution to Minecraft item concepts.
- Command parsing and permission checks.
- Network packet encode/decode.
- Server library path strategy.

### Ephemeral Server JUnit

Use NeoForge's test framework with JUnit and an ephemeral server provider when tests need a real `MinecraftServer`.

Coverage:

- Capturing real world regions.
- Strict placement dry-run.
- Placement session lifecycle.
- Inventory and container material consumption.
- Server-authoritative blueprint library behavior.

### NeoForge Game Tests

Use NeoForge Game Tests for world behavior that must be verified in actual game conditions.

Coverage:

- Final placed blocks and block entity data.
- Attachment order.
- Gravity-sensitive placement.
- Waterlogged placement.
- Redstone component behavior.
- Containers, signs, and other vanilla adapters.
- Conflict detection in fixture structures.

The intended testing pyramid is:

1. Fast core JUnit tests.
2. NeoForge JUnit platform tests.
3. Ephemeral server JUnit integration tests.
4. GameTest world behavior tests.

## Suggested Gradle Modules

Recommended modules:

- `blueprint-core`
- `blueprint-api`
- `blueprint-neoforge`
- `blueprint-testkit`

Optional future module:

- `blueprint-codecs`, if storage and encoding grow enough to justify separation.

Suggested packages:

- `...core.model`
- `...core.graph`
- `...core.validation`
- `...core.placement`
- `...core.storage`
- `...api.adapter`
- `...api.schema`
- `...neoforge.command`
- `...neoforge.platform`
- `...neoforge.preview`
- `...neoforge.network`
- `...neoforge.adapter.vanilla`

## Non-Goals For The First Complete Design

These are intentionally outside the first implementation plan:

- Compatibility with external schematic formats.
- Automatic factory layout from a graph of modules.
- Million-node world-scale blueprint handling.
- Built-in claims, economy, quotas, or region-protection management.
- Full GUI-first workflow.
- Cross-Minecraft-version file portability guarantee.
- Saving runtime state by default.

## Approved Design Decisions

- Use core engine plus NeoForge platform integration.
- Merge vanilla adapters into the NeoForge integration layer.
- Use a self-owned blueprint format.
- Treat blocks as one node type, not the only node type.
- Keep core independent of Minecraft and NeoForge types.
- Support medium and large factory blueprints, but not world-scale builds.
- Support module references, ports, and constraint validation.
- Default placement conflict behavior is strict.
- Use commands as the first complete interaction surface.
- Design survival support fully, including materials and multiple executor styles.
- Provide policy APIs for server management integrations without implementing those systems in core.
- Use NeoForge testing support together with JUnit and Game Tests.

## References

- NeoForge ModDevGradle documentation: https://docs.neoforged.net/toolchain/docs/plugins/mdg/
- NeoForge Game Tests documentation: https://docs.neoforged.net/docs/misc/gametest
