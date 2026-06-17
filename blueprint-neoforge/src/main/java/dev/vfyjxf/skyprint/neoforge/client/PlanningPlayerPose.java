package dev.vfyjxf.skyprint.neoforge.client;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

final class PlanningPlayerPose {
    private float yaw;
    private float pitch;
    private float yawOld;
    private float pitchOld;
    private float headYaw;
    private float headYawOld;
    private float bodyYaw;
    private float bodyYawOld;
    private boolean captured;

    void capture(LocalPlayer player) {
        yaw = player.getYRot();
        pitch = player.getXRot();
        yawOld = player.yRotO;
        pitchOld = player.xRotO;
        headYaw = player.yHeadRot;
        headYawOld = player.yHeadRotO;
        bodyYaw = player.yBodyRot;
        bodyYawOld = player.yBodyRotO;
        captured = true;
    }

    void restore(LocalPlayer player) {
        if (!captured) {
            capture(player);
        }
        player.setYRot(yaw);
        player.setXRot(pitch);
        player.yRotO = yawOld;
        player.xRotO = pitchOld;
        player.yHeadRot = headYaw;
        player.yHeadRotO = headYawOld;
        player.yBodyRot = bodyYaw;
        player.yBodyRotO = bodyYawOld;
        player.setDeltaMovement(Vec3.ZERO);
    }

    void reset() {
        captured = false;
    }
}
