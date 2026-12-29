package com.example.beautymod;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/** Замены внешнего вида: предмет -> как он должен выглядеть. */
public final class ItemSwaps {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("beautymod.json");
    private static final Map<Item, ItemStack> SWAPS = new HashMap<>();

    public static ItemStack visual(ItemStack stack) {
        ItemStack other = SWAPS.get(stack.getItem());
        return other == null || stack.isEmpty() ? stack : other;
    }

    public static boolean has(Item item) { return SWAPS.containsKey(item); }

    public static void set(Item from, Item to) {
        if (from == to) SWAPS.remove(from);
        else SWAPS.put(from, new ItemStack(to));
        save();
    }

    public static void clear() { SWAPS.clear(); save(); }

    public static void load() {
        if (!Files.exists(FILE)) return;
        try {
            Map<String, String> data = new Gson().fromJson(Files.readString(FILE),
                    new TypeToken<Map<String, String>>() {}.getType());
            data.forEach((a, b) -> SWAPS.put(item(a), new ItemStack(item(b))));
        } catch (Exception e) {
            System.err.println("[beautymod] не удалось прочитать настройки: " + e);
        }
    }

    private static Item item(String id) { return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)); }

    private static void save() {
        Map<String, String> data = new HashMap<>();
        SWAPS.forEach((a, b) -> data.put(BuiltInRegistries.ITEM.getKey(a).toString(),
                BuiltInRegistries.ITEM.getKey(b.getItem()).toString()));
        try {
            Files.writeString(FILE, new Gson().toJson(data));
        } catch (Exception e) {
            System.err.println("[beautymod] не удалось сохранить настройки: " + e);
        }
    }
}
