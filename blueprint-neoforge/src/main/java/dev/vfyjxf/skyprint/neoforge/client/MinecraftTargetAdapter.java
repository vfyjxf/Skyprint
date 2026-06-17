package dev.vfyjxf.skyprint.neoforge.client;

import dev.vfyjxf.skyprint.core.math.Vec3i;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.Optional;

public final class MinecraftTargetAdapter {
    public Optional<Vec3i> currentPlacementAnchor(Minecraft minecraft) {
        if (minecraft == null || minecraft.hitResult == null || minecraft.hitResult.getType() != HitResult.Type.BLOCK) {
            return Optional.empty();
        }
        BlockHitResult blockHit = (BlockHitResult) minecraft.hitResult;
        BlockPos anchor = blockHit.getBlockPos().relative(blockHit.getDirection());
        return Optional.of(new Vec3i(anchor.getX(), anchor.getY(), anchor.getZ()));
    }

    public Optional<Vec3i> currentBlockTarget(Minecraft minecraft) {
        return currentPlacementAnchor(minecraft);
    }
}
