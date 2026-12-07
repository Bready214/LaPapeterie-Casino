package fr.lapapeterie.casino.mixin;

import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Caméra au-dessus du cylindre pendant le tirage de la roulette. */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow protected abstract void setRotation(float yaw, float pitch);
    @Shadow protected abstract void setPosition(Vec3 pos);

    @Inject(method = "setup", at = @At("TAIL"))
    private void casino$roulette(BlockGetter level, Entity e, boolean detached, boolean mirror, float pt, CallbackInfo ci) {
        double[] r = fr.lapapeterie.casino.client.RouletteCamera.angles((Camera) (Object) this, pt);
        if (r == null) return;
        setRotation((float) r[0], (float) r[1]);
        setPosition(new Vec3(r[2], r[3], r[4]));
    }
}
