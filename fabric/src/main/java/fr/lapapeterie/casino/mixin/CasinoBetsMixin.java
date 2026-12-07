package fr.lapapeterie.casino.mixin;

import fr.lapapeterie.casino.ChipItem;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * MineVegas Casino : toutes les machines demandent à CasinoBets si un objet peut être misé.
 * On remplace la réponse : seuls les jetons de La Papeterie sont acceptés (plus les minerais).
 */
@Pseudo
@Mixin(targets = "fr.minevegas.casino.CasinoBets", remap = false)
public abstract class CasinoBetsMixin {
    @Inject(method = "accepts", at = @At("HEAD"), cancellable = true, remap = false)
    private static void lapapeterie$accepts(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(!stack.isEmpty() && stack.getItem() instanceof ChipItem);
    }

    @Inject(method = "acceptsByTags", at = @At("HEAD"), cancellable = true, remap = false)
    private static void lapapeterie$acceptsByTags(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(!stack.isEmpty() && stack.getItem() instanceof ChipItem);
    }
}
