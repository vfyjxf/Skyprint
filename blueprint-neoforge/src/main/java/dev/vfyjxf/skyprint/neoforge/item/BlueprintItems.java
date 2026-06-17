package dev.vfyjxf.skyprint.neoforge.item;

import dev.vfyjxf.skyprint.neoforge.BlueprintMod;

import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class BlueprintItems {
    private static final DeferredRegister.Items items = DeferredRegister.createItems(BlueprintMod.modId);

    public static final DeferredItem<BlueprintToolItem> blueprintTool = items.registerItem("blueprint_tool",
            BlueprintToolItem::new, new Item.Properties().stacksTo(1));

    private BlueprintItems() {
    }

    public static void register(IEventBus modBus) {
        items.register(modBus);
    }

    public static void addCreativeTabContents(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().equals(CreativeModeTabs.TOOLS_AND_UTILITIES)) {
            event.accept(blueprintTool.toStack());
        }
    }
}
