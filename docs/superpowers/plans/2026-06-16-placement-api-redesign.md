# Placement API Redesign Implementation Plan

Date: 2026-06-16

Spec: `docs/superpowers/specs/2026-06-16-placement-api-redesign.md`

## Goal

Refactor placement from a raw node-list sorter into a request-driven, diagnostic placement plan model, and expand the platform-neutral API contracts needed by later survival placement executors and compatibility adapters.

## Scope

Implemented:

- `PlacementRequest`, `PlacementExecutionMode`, `PlacementStepType`, and `PlacementPhase`.
- Diagnostic `PlacementPlan` carrying request, root module id, typed steps, and diagnostics.
- Typed phased `PlacementStep` with stable step id, node type, effective position, effective transform, strategy, and step dependencies.
- Request-driven `PlacementPlanner.plan(PlacementRequest)`.
- Expanded API contracts: `PlacementContext`, `PlacementResult`, `PlacementAdapter`, `PlacementPolicy`, `MaterialResolver`, and `NodeSchema.Field`.
- Complex placement and API contract tests.
- Platform-boundary verification.

Out of scope and not implemented:

- World placement and world reads.
- Inventory/material consumption.
- NeoForge placement adapters.
- Packets/networking.
- Rendering/holograms.
- Commands/GUI.
- Backward compatibility for `PlacementPlanner.plan(List<BlueprintNode>)`.

## Implementation Tasks

- [x] Add failing core value-type tests for request, step, and plan contracts.
- [x] Implement core placement value types.
- [x] Run focused core tests and make them pass.
- [x] Add failing complex planner tests for nested transforms, generated configure/verify steps, deterministic dependency order, partial diagnostic plans, duplicate ids, missing dependencies, cyclic dependencies, module resolution errors, and non-object config.
- [x] Replace the old node-list planner with request-driven planning through `GraphResolver`.
- [x] Preserve valid independent placement branches when unrelated branches have missing or cyclic dependencies.
- [x] Generate dependency edges against step ids, with dependent place steps waiting for dependency verify steps.
- [x] Fix resolved transform propagation so module rotations/mirrors affect future adapter-facing step transforms without duplicating translation.
- [x] Add failing API tests for context/result/adapter/policy/material/schema contracts.
- [x] Implement expanded API contracts in `blueprint-api`.
- [x] Run focused API tests and make them pass.
- [x] Run full Gradle test suite.
- [x] Scan `blueprint-core` and `blueprint-api` for Minecraft/NeoForge/NBT/BlockPos/BlockState leakage.
- [x] Scan this slice for out-of-scope packet/render/world/inventory implementation.

## Key Decisions

- `PlacementPlanner` accepts only `PlacementRequest`; the old `plan(List<BlueprintNode>)` API is removed.
- Blueprint/request validity problems are reported through `PlacementPlan.diagnostics()` where possible.
- Unknown root modules use diagnostic code `unknown_root_module`; other module expansion failures use `module_resolution_error`.
- Duplicate resolved node ids stop step generation because subsequent step ids would be ambiguous.
- Missing dependencies and cycles omit invalid nodes and their transitive dependents, but keep independent valid branches in the same diagnostic plan.
- Nodes always receive `PLACE_NODE` and `VERIFY_NODE` steps.
- Nodes with any non-empty config value, including non-object config, receive a `CONFIGURE_NODE` step.
- `PlacementResult` uses record component `isApplied` so the static factory `PlacementResult.applied()` can exist without colliding with a record accessor.
- `NodeSchema.Field` defaults null default values to `BlueprintData.emptyObject()`.

## Verification

Commands run:

```bash
./gradlew :blueprint-core:test --tests dev.vfyjxf.skyprint.core.placement.PlacementPlannerTest
./gradlew :blueprint-core:test --tests dev.vfyjxf.skyprint.core.graph.GraphResolverTest --tests dev.vfyjxf.skyprint.core.placement.PlacementPlannerTest
./gradlew :blueprint-api:test --tests dev.vfyjxf.skyprint.api.placement.PlacementApiContractTest --tests dev.vfyjxf.skyprint.api.schema.NodeSchemaTest
./gradlew test
rg -n "net\\.minecraft|net\\.neoforged|NBT|BlockPos|BlockState" blueprint-core blueprint-api
rg -n "Packet|GameTest|RenderLevelStageEvent|LevelRenderer|setBlock|destroyBlock|removeBlock|Inventory|ServerPlayer" blueprint-core blueprint-api blueprint-neoforge/src/main/java
```

Results:

- Focused core tests passed.
- Focused API tests passed.
- Full Gradle test suite passed.
- Platform-boundary scans returned no matches.
- Out-of-scope implementation scan returned no matches.
