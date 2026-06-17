package dev.vfyjxf.skyprint.neoforge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.vfyjxf.skyprint.neoforge.item.BlueprintItems;

import net.minecraft.core.BlockPos;

import org.junit.jupiter.api.Test;

final class NeoForgeUnitSmokeTest {
    @Test
    void minecraftClassesAreAvailableInUnitTests() {
        BlockPos pos = new BlockPos(1, 2, 3);
        assertEquals(2, pos.getY());
    }

    @Test
    void blueprintToolRegistrationHolderHasStableId() {
        assertEquals("blueprint:blueprint_tool", BlueprintItems.blueprintTool.getId().toString());
    }

    @Test
    void clientConfigHasSafeDefaultsBeforeConfigFileLoads() {
        assertTrue(BlueprintClientConfig.toolEntersTopDownMode());
        assertTrue(BlueprintClientConfig.selectFirstBlueprintOnToolUse());
        assertEquals(32.0D, BlueprintClientConfig.topDownCameraDistance());
        assertEquals(72.0D, BlueprintClientConfig.topDownCameraPitch());
        assertEquals(50.0D, BlueprintClientConfig.topDownCameraMinPitch());
        assertEquals(88.0D, BlueprintClientConfig.topDownCameraMaxPitch());
        assertEquals(0.75D, BlueprintClientConfig.topDownCameraPanSpeed());
        assertEquals(0.35D, BlueprintClientConfig.topDownMouseYawScale());
        assertEquals(0.25D, BlueprintClientConfig.topDownMousePitchScale());
        assertEquals(1.0D / 6.0D, BlueprintClientConfig.topDownMousePanScale());
        assertEquals(6.0D, BlueprintClientConfig.topDownTrackpadYawStep());
        assertEquals(4.0D, BlueprintClientConfig.topDownTrackpadPitchStep());
        assertEquals(18.0D, BlueprintClientConfig.followCameraDistance());
        assertEquals(72.0D, BlueprintClientConfig.followCameraPitch());
        assertEquals(4.0D, BlueprintClientConfig.topDownScrollStep());
        assertEquals(4, BlueprintClientConfig.blueprintCursorFastStep());
        assertEquals(4, BlueprintClientConfig.topDownMoveRepeatTicks());
    }
}
