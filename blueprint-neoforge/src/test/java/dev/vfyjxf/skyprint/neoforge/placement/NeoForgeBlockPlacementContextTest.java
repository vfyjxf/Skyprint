package dev.vfyjxf.skyprint.neoforge.placement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.phys.BlockHitResult;

import org.junit.jupiter.api.Test;

import java.util.Map;

final class NeoForgeBlockPlacementContextTest {
    @Test
    void railPlacementTargetsSupportTopFaceWhenTargetIsEmpty() {
        BlockPos target = new BlockPos(4, 65, 4);
        BlockState rail = Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.EAST_WEST);
        Map<BlockPos, BlockState> states = Map.of(target.below(), Blocks.SMOOTH_STONE.defaultBlockState());

        BlockHitResult hit = NeoForgeBlockPlacementContext.hitFor(
                position -> states.getOrDefault(position, Blocks.AIR.defaultBlockState()),
                target,
                rail);

        assertEquals(target.below(), hit.getBlockPos());
        assertEquals(Direction.UP, hit.getDirection());
        assertEquals(target, NeoForgeBlockPlacementContext.placementPosition(
                position -> states.getOrDefault(position, Blocks.AIR.defaultBlockState()),
                hit));
    }

    @Test
    void placementStackCarriesTargetBlockStateProperties() {
        BlockState rail = Blocks.RAIL.defaultBlockState()
                .setValue(RailBlock.SHAPE, RailShape.EAST_WEST)
                .setValue(RailBlock.WATERLOGGED, true);

        BlockItemStateProperties properties = NeoForgeBlockPlacementContext.stackFor(Items.RAIL, rail)
                .getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY);

        assertEquals(RailShape.EAST_WEST, properties.get(RailBlock.SHAPE));
        assertEquals(true, properties.get(RailBlock.WATERLOGGED));
        assertTrue(properties.properties().containsKey("shape"));
        assertTrue(properties.properties().containsKey("waterlogged"));
    }
}
