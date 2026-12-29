package com.example.beautymod.mixin;

import com.example.beautymod.ItemSwaps;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ItemRenderer.class)
public class ItemRendererMixin {
    // Подменяем только модель при отрисовке, сам предмет не меняется
    @ModifyVariable(method = "getModel", at = @At("HEAD"), argsOnly = true)
    private ItemStack beautymod$swap(ItemStack stack) {
        return ItemSwaps.visual(stack);
    }
}
