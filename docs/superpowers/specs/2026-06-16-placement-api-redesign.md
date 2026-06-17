# Placement API Redesign

Date: 2026-06-16

Target implementation: Java 21, Minecraft 1.21.1, NeoForge 21.1.233, ModDevGradle

## Scope

This design covers the next core/API refactor for the Blueprint mod. The current API and placement model are too thin for survival-grade placement, adapter compatibility, or complex testing. The first refactor slice will rebuild the placement planning trunk and expand API contracts around that trunk.

The slice is intentionally platform-neutral. `blueprint-core` and `blueprint-api` must still have no Minecraft, NeoForge, NBT, `BlockPos`, `BlockState`, world, inventory, packet, or renderer types. NeoForge world access, real block placement, material consumption, networking, rendering, commands, and GUI integration remain later layers.

## Problems In The Current Design

`PlacementPlanner` currently accepts `List<BlueprintNode>` and returns a `PlacementPlan` that is only an ordered list of `PlacementStep`. This loses the placement request: which document, root module, target anchor, transform, and execution mode produced the plan. It also treats placement as direct node ordering rather than a plan, validate, execute workflow.

`PlacementStep` currently contains only `nodeId`, `position`, `strategy`, and `dependsOn`. It cannot represent step type, phase, node type, effective transform, configuration work, verification work, or adapter-declared sequencing.

The API is too skeletal:

- `PlacementAdapter` operates on a single node and has only `dryRun` and `place`.
- `PlacementPolicy` receives only a context object and a plan, with no typed placement context.
- `MaterialResolver` receives only a node, so it cannot account for request mode, transformed placement, adapter decisions, or step type.
- `NodeSchema` only maps field names to broad field types, which is not enough for validation diagnostics or adapter contracts.

The tests mostly cover happy paths and simple invalid inputs. They do not exercise transformed placement requests, mixed generated step types, diagnostic plans, adapter result contracts, immutable API values, or complex dependency graphs.

## Goals

1. Make placement planning request-driven.
2. Make placement plans diagnostic and inspectable.
3. Make placement steps expressive enough for future executors.
4. Expand API contracts around placement context, adapter results, policy checks, materials, and schema fields.
5. Add complex tests that prove behavior through public APIs, not implementation details.
6. Keep the slice pure Java and platform-neutral.

## Non-Goals

This slice does not place blocks, read world state, consume inventories, sync sessions, render previews, add commands, implement NeoForge adapters, implement undo/redo, or support automatic factory layout. It creates the core and API surface needed for those later plans.

## Core Placement Model

### PlacementRequest

`PlacementRequest` represents the input to planning:

- `BlueprintDocument document`
- `String rootModuleId`
- `Vec3i anchor`
- `Transform transform`
- `PlacementExecutionMode mode`

The request is immutable. `document`, `rootModuleId`, `anchor`, `transform`, and `mode` are required. `rootModuleId` must not be blank. `transform` is applied after module resolution and before anchoring. `anchor` is the final world-neutral target offset for the resolved graph.

`PlacementExecutionMode` has:

- `PREVIEW`
- `MANUAL_ASSIST`
- `GUIDED`
- `BATCH_SURVIVAL`
- `CREATIVE`

These modes are intent labels only in this slice. They let policies, material resolvers, and future executors reason about the plan without introducing platform behavior.

### PlacementPlan

`PlacementPlan` becomes:

- `PlacementRequest request`
- `String rootModuleId`
- `List<PlacementStep> steps`
- `ValidationReport diagnostics`

The plan is immutable. `steps` is copied. `diagnostics` is required. A plan may contain errors. Planning should prefer returning diagnostics for blueprint/request problems so callers can show actionable feedback. Programmer errors, such as a null request, still throw.

Convenience methods:

- `boolean hasErrors()`
- `List<PlacementStep> stepsForNode(String nodeId)`

### PlacementStep

`PlacementStep` becomes:

- `String id`
- `PlacementStepType type`
- `PlacementPhase phase`
- `String nodeId`
- `ResourceKey nodeType`
- `Vec3i position`
- `Transform transform`
- `PlacementStrategy strategy`
- `List<String> dependsOn`

`id` is stable and derived from node plus type, for example `machine#place`, `machine#configure`, and `machine#verify`. `dependsOn` references step IDs, not raw node IDs.

`PlacementStepType` has:

- `PLACE_NODE`
- `CONFIGURE_NODE`
- `VERIFY_NODE`

`PlacementPhase` has:

- `PLACE`
- `CONFIGURE`
- `VERIFY`

Each resolved node gets a `PLACE_NODE` step and a `VERIFY_NODE` step. Nodes with non-empty config get a `CONFIGURE_NODE` step between place and verify. The planner may add more step types in later slices, but this slice keeps the minimum set that makes placement more than a node-order list.

## Planning Algorithm

`PlacementPlanner.plan(PlacementRequest request)` performs:

1. Validate request object and required fields.
2. Resolve the document root module with `GraphResolver`.
3. Build a node index by resolved node ID.
4. Detect duplicate node IDs.
5. Detect missing node dependencies.
6. Detect cyclic node dependencies.
7. Apply the request transform and anchor to each resolved node:
   - `effectivePosition = request.anchor() + request.transform().apply(resolvedNode.position())`
   - `effectiveTransform = new Transform(effectivePosition, request.transform().rotation(), request.transform().mirror()).then(resolvedNode.localTransform())`
8. Generate ordered steps.
9. Return a `PlacementPlan` containing steps and diagnostics.

Duplicate, missing, and cyclic dependencies become `ValidationReport` errors in the plan. The planner should avoid producing steps for nodes whose required dependencies are missing or cyclic. It may still produce valid independent steps so diagnostics can be shown with partial plan context.

The ordering rules are:

- Dependency node place steps come before dependent node place steps.
- A node configure step depends on the same node place step.
- A node verify step depends on the same node configure step when present, otherwise the same node place step.
- A dependent node place step depends on the dependency node verify step, not only the dependency node place step. This prevents placing attached or dependent nodes before prerequisites are fully configured and verified.

## API Redesign

### PlacementContext

`PlacementContext<C>` is the platform-neutral API wrapper around runtime context:

- `C target`
- `PlacementRequest request`
- `PlacementPlan plan`

`target` is the platform adapter's own world/session/context object. It is generic so `blueprint-api` does not depend on Minecraft or NeoForge.

### PlacementResult

`PlacementResult` describes adapter execution results:

- `boolean applied`
- `ValidationReport report`
- `Map<String, BlueprintData> metadata`

Static factories:

- `PlacementResult.applied()`
- `PlacementResult.skipped(ValidationReport report)`
- `PlacementResult.failed(ValidationReport report)`

The result is immutable. Reports are required. Metadata is copied.

### PlacementAdapter

`PlacementAdapter<C>` becomes:

- `ResourceKey nodeType()`
- `boolean supports(PlacementStep step)`
- `ValidationReport dryRun(PlacementContext<C> context, PlacementStep step)`
- `PlacementResult apply(PlacementContext<C> context, PlacementStep step)`
- `ValidationReport verify(PlacementContext<C> context, PlacementStep step)`

Adapters operate on planned steps, not raw nodes. This lets vanilla blocks, block entities, entities, and modded machines handle different phases without forcing the core to know platform details.

### PlacementPolicy

`PlacementPolicy<C>` becomes:

- `ValidationReport check(PlacementContext<C> context)`

Policies evaluate a full plan in a runtime context. Later policies can enforce claims, permissions, quotas, survival restrictions, or economy rules without changing the core planner.

### MaterialResolver

`MaterialResolver` becomes:

- `List<MaterialRequirement> resolve(PlacementRequest request, PlacementStep step)`

Materials are step-aware and mode-aware. This first slice does not implement alternatives, inventory providers, or material consumption, but the signature no longer blocks them.

### NodeSchema

`NodeSchema` is extended enough to support future adapter validation without becoming a full schema language:

- `ResourceKey nodeType`
- `int schemaVersion`
- `Map<String, Field> fields`

`Field` contains:

- `FieldType type`
- `boolean required`
- `BlueprintData defaultValue`

This supports required fields and defaults. It does not implement nested validation or constraints in this slice.

## Error Handling

Null programmer inputs throw `NullPointerException` or `IllegalArgumentException` consistently with the existing codebase.

Blueprint/request validity problems become diagnostics in `PlacementPlan`:

- duplicate node IDs
- missing node dependencies
- cyclic node dependencies
- unknown root module references from the request

API result objects reject null reports, null keys, and null values. Empty reports are used for successful operations.

## Testing Strategy

The implementation must add more than smoke tests. It must include complex cases that stress interactions between transforms, dependencies, generated steps, diagnostics, and API contracts.

Core placement tests:

- Request validates null and blank fields.
- Planner resolves a nested module document and applies request transform plus anchor.
- Planner generates place/configure/verify steps for configured nodes.
- Dependency node verify happens before dependent node place.
- Multiple independent branches keep deterministic input order after dependencies.
- Missing dependencies produce diagnostics and avoid invalid dependent steps.
- Cyclic dependencies produce diagnostics and avoid cyclic steps.
- Duplicate resolved node IDs produce diagnostics.
- Plan lists are immutable.
- `stepsForNode` returns only matching node steps and rejects blank node IDs.

API tests:

- `PlacementContext` validates required fields and preserves the supplied target, request, and plan references.
- `PlacementResult` factories produce immutable reports and metadata.
- A fake `PlacementAdapter` can dry-run/apply/verify a planned step without seeing platform types.
- `PlacementPolicy` receives the full context and can return diagnostics.
- `MaterialResolver` can vary requirements by request mode and step type.
- `NodeSchema.Field` supports required/default metadata and immutable maps.

Boundary tests:

- `blueprint-core` and `blueprint-api` contain no Minecraft, NeoForge, NBT, `BlockPos`, or `BlockState` references.
- Existing interaction, graph, material, validation, storage, and NeoForge smoke tests continue to pass.

## Compatibility

This is an internal pre-release API refactor. Existing tests and call sites should be updated to the new placement request model. Backward compatibility with the old `PlacementPlanner.plan(List<BlueprintNode>)` API is not required because it encodes the flawed design this refactor replaces.

## Implementation Notes

Work should happen in an isolated branch or worktree. Existing uncommitted edits to `NodeSchema.java` and `PlacementStep.java` are formatting-only at the time of this design and must be preserved or intentionally absorbed when those files are edited for the refactor.

Use TDD for each behavior. Add failing tests first, confirm the failure, implement, then run focused tests. After the slice is complete, run `./gradlew test` and the platform-boundary scans.
