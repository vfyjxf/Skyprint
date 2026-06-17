package dev.vfyjxf.skyprint.neoforge;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.interaction.ClipboardMode;
import dev.vfyjxf.skyprint.core.interaction.PlacementIntent;
import dev.vfyjxf.skyprint.core.math.Transform;
import dev.vfyjxf.skyprint.core.math.Vec3i;
import dev.vfyjxf.skyprint.core.model.BlueprintDocument;
import dev.vfyjxf.skyprint.core.model.BlueprintModule;
import dev.vfyjxf.skyprint.core.model.BlueprintNode;
import dev.vfyjxf.skyprint.core.model.PlacementStrategy;
import dev.vfyjxf.skyprint.core.placement.PlacementExecutionMode;
import dev.vfyjxf.skyprint.core.placement.PlacementPlanner;
import dev.vfyjxf.skyprint.core.placement.PlacementRequest;
import dev.vfyjxf.skyprint.core.placement.PlacementStep;
import dev.vfyjxf.skyprint.core.placement.PlacementStepType;
import dev.vfyjxf.skyprint.neoforge.placement.NeoForgePlacementExecutor;
import dev.vfyjxf.skyprint.neoforge.placement.NeoForgePlacementSummary;
import dev.vfyjxf.skyprint.neoforge.placement.NeoForgePlacementTarget;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.EmptyTemplate;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

final class NeoForgeTestFrameworkIntegrationTest {
    @Test
    void junitCanInspectNeoForgeGameTestDeclarations() throws NoSuchMethodException {
        ForEachTest defaults = DeclaredGameTests.class.getAnnotation(ForEachTest.class);
        Method method = DeclaredGameTests.class.getDeclaredMethod("placementSessionContracts", GameTestHelper.class);
        Method blueprintMethod = DeclaredGameTests.class.getDeclaredMethod("developmentBlueprintPreviewContracts",
                GameTestHelper.class);
        Method survivalMethod = DeclaredGameTests.class.getDeclaredMethod("survivalOrderingContracts",
                GameTestHelper.class);
        Method railMethod = DeclaredGameTests.class.getDeclaredMethod("playerItemRailPlacementContracts",
                GameTestHelper.class);
        TestHolder holder = method.getAnnotation(TestHolder.class);
        TestHolder blueprintHolder = blueprintMethod.getAnnotation(TestHolder.class);
        TestHolder survivalHolder = survivalMethod.getAnnotation(TestHolder.class);
        TestHolder railHolder = railMethod.getAnnotation(TestHolder.class);
        EmptyTemplate template = method.getAnnotation(EmptyTemplate.class);

        assertEquals("blueprint.", defaults.idPrefix());
        assertArrayEquals(new String[]{"blueprint"}, defaults.groups());
        assertTrue(Arrays.asList(defaults.side()).contains(Dist.DEDICATED_SERVER));
        assertEquals("placement_session_contracts", holder.value());
        assertArrayEquals(new String[]{"placement", "api"}, holder.groups());
        assertEquals("5x4x5", template.value());
        assertTrue(template.floor());
        assertEquals(new EmptyTemplate.Size(5, 4, 5), EmptyTemplate.Size.parse(template.value()));
        assertEquals("development_blueprint_preview_contracts", blueprintHolder.value());
        assertArrayEquals(new String[]{"placement", "preview", "blueprint"}, blueprintHolder.groups());
        assertEquals("survival_ordering_contracts", survivalHolder.value());
        assertArrayEquals(new String[]{"placement", "survival", "blueprint"}, survivalHolder.groups());
        assertEquals("player_item_rail_placement_contracts", railHolder.value());
        assertArrayEquals(new String[]{"placement", "survival", "blueprint"}, railHolder.groups());
    }

    @Test
    void junitRunsDevelopmentBlueprintOperationContract() {
        DeclaredGameTests.assertDevelopmentBlueprintPreviewContracts();
    }

    @Test
    void junitRunsSurvivalOrderingContract() {
        DeclaredGameTests.assertSurvivalOrderingContracts();
    }

    @ForEachTest(idPrefix = "blueprint.", groups = "blueprint", side = Dist.DEDICATED_SERVER)
    private static final class DeclaredGameTests {
        @TestHolder(value = "placement_session_contracts", groups = {"placement",
                "api"}, title = "Placement session contracts", description = "Validates the platform test framework can discover placement session contracts.", enabledByDefault = true, side = Dist.DEDICATED_SERVER)
        @EmptyTemplate(value = "5x4x5", floor = true)
        private static void placementSessionContracts(GameTestHelper helper) {
            helper.succeed();
        }

        @TestHolder(value = "development_blueprint_preview_contracts", groups = {"placement", "preview",
                "blueprint"}, title = "Development blueprint preview contracts", description = "Validates built-in configured blueprints generate place/configure/verify operations.", enabledByDefault = true, side = Dist.DEDICATED_SERVER)
        @EmptyTemplate(value = "5x4x5", floor = true)
        private static void developmentBlueprintPreviewContracts(GameTestHelper helper) {
            assertDevelopmentBlueprintPreviewContracts();
            helper.succeed();
        }

        @TestHolder(value = "survival_ordering_contracts", groups = {"placement", "survival",
                "blueprint"}, title = "Survival ordering contracts", description = "Validates support-dependent development blueprints plan support blocks before floor-attached elements.", enabledByDefault = true, side = Dist.DEDICATED_SERVER)
        @EmptyTemplate(value = "7x4x5", floor = true)
        private static void survivalOrderingContracts(GameTestHelper helper) {
            assertSurvivalOrderingContracts();
            helper.succeed();
        }

        @TestHolder(value = "player_item_rail_placement_contracts", groups = {"placement", "survival",
                "blueprint"}, title = "Player item rail placement contracts", description = "Validates server placement uses Minecraft item placement context for floor-attached rail nodes.", enabledByDefault = true, side = Dist.DEDICATED_SERVER)
        @EmptyTemplate(value = "5x4x5", floor = true)
        private static void playerItemRailPlacementContracts(GameTestHelper helper) {
            ServerPlayer player = helper.makeMockServerPlayerInLevel();
            player.setGameMode(GameType.CREATIVE);
            BlockPos anchor = helper.absolutePos(new BlockPos(1, 1, 1));
            BlueprintNode floor = blockNode("floor", 0, 0, 0, "minecraft:smooth_stone");
            BlueprintNode rail = stateNode("rail", 0, 1, 0,
                    "minecraft:rail[shape=east_west,waterlogged=false]");
            BlueprintDocument document = document(List.of(floor, rail));

            NeoForgePlacementSummary summary = new NeoForgePlacementExecutor().execute(
                    new NeoForgePlacementTarget(helper.getLevel(), player),
                    new PlacementIntent(document, new Vec3i(anchor.getX(), anchor.getY(), anchor.getZ()),
                            Transform.identity, ClipboardMode.copy));

            helper.assertTrue(summary.successful(), summary.message());
            helper.assertBlockPresent(Blocks.SMOOTH_STONE, new BlockPos(1, 1, 1));
            helper.assertBlockPresent(Blocks.RAIL, new BlockPos(1, 2, 1));
            helper.assertBlockProperty(new BlockPos(1, 2, 1), RailBlock.SHAPE, RailShape.EAST_WEST);
            helper.succeed();
        }

        private static void assertDevelopmentBlueprintPreviewContracts() {
            BlueprintDocument document = BlueprintDevelopmentLibrary
                    .find(ResourceKey.parse("blueprint:dev_storage_with_data"))
                    .orElseThrow();
            var plan = new PlacementPlanner().plan(new PlacementRequest(
                    document,
                    "root",
                    new Vec3i(1, 2, 1),
                    Transform.identity,
                    PlacementExecutionMode.preview));

            assertTrue(plan.diagnostics().diagnostics().isEmpty());
            assertEquals(3, plan.steps().stream().filter(step -> step.type() == PlacementStepType.placeNode).count());
            assertTrue(plan.steps().stream().anyMatch(step -> step.id().equals("named_barrel#configure")));
            assertTrue(plan.steps().stream().anyMatch(step -> step.id().equals("named_chest#configure")));
        }

        private static void assertSurvivalOrderingContracts() {
            BlueprintDocument document = BlueprintDevelopmentLibrary
                    .find(ResourceKey.parse("blueprint:dev_survival_ordering_lab"))
                    .orElseThrow();
            var plan = new PlacementPlanner().plan(new PlacementRequest(
                    document,
                    "root",
                    new Vec3i(1, 2, 1),
                    Transform.identity,
                    PlacementExecutionMode.batchSurvival));

            assertTrue(plan.diagnostics().diagnostics().isEmpty());
            assertStepBefore(plan.steps(), "support_0#verify", "redstone_line_0#place");
            assertStepBefore(plan.steps(), "support_2#verify", "rail_path#place");
            assertStepBefore(plan.steps(), "support_3#verify", "carpet_marker#place");
            assertStepBefore(plan.steps(), "support_4#verify", "repeater#place");
        }

        private static void assertStepBefore(List<PlacementStep> steps, String before, String after) {
            assertTrue(stepIndex(steps, before) < stepIndex(steps, after), before + " should be before " + after);
        }

        private static int stepIndex(List<PlacementStep> steps, String id) {
            for (int index = 0; index < steps.size(); index++) {
                if (steps.get(index).id().equals(id)) {
                    return index;
                }
            }
            throw new AssertionError("Missing step: " + id);
        }

        private static BlueprintDocument document(List<BlueprintNode> nodes) {
            return new BlueprintDocument(
                    ResourceKey.parse("blueprint:gametest"),
                    "GameTest",
                    "1",
                    "1.21.1",
                    "0.1.0",
                    List.of(new BlueprintModule(
                            "root",
                            "Root",
                            nodes,
                            List.of(),
                            List.of(),
                            Map.of())),
                    Map.of("blueprint:block", "1"));
        }

        private static BlueprintNode blockNode(String id, int x, int y, int z, String blockId) {
            return statefulNode(id, x, y, z, BlueprintData.object(Map.of(
                    "block",
                    BlueprintData.string(blockId))));
        }

        private static BlueprintNode stateNode(String id, int x, int y, int z, String state) {
            return statefulNode(id, x, y, z, BlueprintData.object(Map.of(
                    "state",
                    BlueprintData.string(state))));
        }

        private static BlueprintNode statefulNode(String id, int x, int y, int z, BlueprintData config) {
            return new BlueprintNode(
                    id,
                    ResourceKey.parse("blueprint:block"),
                    new Vec3i(x, y, z),
                    Transform.identity,
                    config,
                    null,
                    PlacementStrategy.requireEmpty,
                    List.of());
        }
    }
}
