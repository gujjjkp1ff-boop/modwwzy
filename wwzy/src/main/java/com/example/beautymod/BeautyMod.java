package com.example.beautymod;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;

public class BeautyMod implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ItemSwaps.load();
        Modrinth.downloadStarter();
        KeyMapping open = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.beautymod.open", InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_SHIFT, "category.beautymod"));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (open.consumeClick()) {
                if (mc.screen == null) mc.setScreen(new BeautyScreen());
            }
        });
    }
}
