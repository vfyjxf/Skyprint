package dev.vfyjxf.skyprint.neoforge.data;

import dev.vfyjxf.skyprint.core.data.BlueprintData;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;

public final class BlueprintNbtData {
    private BlueprintNbtData() {
    }

    public static BlueprintData fromCompound(CompoundTag tag) {
        JsonElement json = NbtOps.INSTANCE.convertTo(JsonOps.INSTANCE, tag.copy());
        return BlueprintData.fromJson(json.toString());
    }

    public static CompoundTag toCompound(BlueprintData data) {
        JsonElement json = JsonParser.parseString(data.toJson());
        Tag tag = JsonOps.INSTANCE.convertTo(NbtOps.INSTANCE, json);
        if (tag instanceof CompoundTag compoundTag) {
            return compoundTag.copy();
        }
        throw new IllegalArgumentException("Blueprint NBT data must be a compound object");
    }
}
