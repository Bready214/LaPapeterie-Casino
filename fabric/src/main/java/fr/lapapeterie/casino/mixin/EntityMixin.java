package fr.lapapeterie.casino.mixin;

import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** On ne quitte pas un siège verrouillé en s'accroupissant (équivalent d'EntityMountEvent). */
@Mixin(Entity.class)
public abstract class EntityMixin {
    @Shadow public abstract Entity getVehicle();

    @Inject(method = "removeVehicle", at = @At("HEAD"), cancellable = true)
    private void casino$seat(CallbackInfo ci) {
        Entity v = getVehicle();
        if (v != null && fr.lapapeterie.casino.table.SeatEntity.keepSeated((Entity) (Object) this, v)) ci.cancel();
    }
}
