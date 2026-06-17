package dev.vfyjxf.skyprint.neoforge;

import dev.vfyjxf.skyprint.neoforge.item.BlueprintItems;
import dev.vfyjxf.skyprint.neoforge.network.BlueprintNetwork;
import dev.vfyjxf.skyprint.neoforge.placement.NeoForgePlacementScheduler;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;

@Mod(BlueprintMod.modId)
public final class BlueprintMod {
    public static final String modId = "blueprint";

    public BlueprintMod(IEventBus modBus, ModContainer modContainer) {
        BlueprintItems.register(modBus);
        modBus.register(BlueprintNetwork.class);
        modBus.addListener(BlueprintItems::addCreativeTabContents);
        modContainer.registerConfig(ModConfig.Type.CLIENT, BlueprintClientConfig.spec);
        NeoForge.EVENT_BUS.register(NeoForgePlacementScheduler.class);
    }
}
