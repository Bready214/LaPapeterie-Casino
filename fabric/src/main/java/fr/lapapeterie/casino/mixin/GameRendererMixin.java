package fr.lapapeterie.casino.mixin;

import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public class GameRendererMixin {
    @Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true)
    private void casino$hand(com.mojang.blaze3d.vertex.PoseStack ps, net.minecraft.client.Camera cam, float pt, CallbackInfo ci) {
        if (fr.lapapeterie.casino.client.RouletteCamera.hideHand()) ci.cancel();
    }
}
