package fr.lapapeterie.casino.client;

import fr.lapapeterie.casino.CasinoMod;
import fr.lapapeterie.casino.table.BigTableBlock;
import fr.lapapeterie.casino.table.RouletteTableEntity;
import fr.lapapeterie.casino.table.RouletteWheel;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;

import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.Set;

/** Pendant le lancer, la caméra des joueurs assis à la table monte au-dessus de la roue, puis redescend. */
@Mod.EventBusSubscriber(modid = CasinoMod.MODID, value = Dist.CLIENT)
public final class RouletteCamera {
    private RouletteCamera() {}

    private static final Set<BlockPos> TABLES = new HashSet<>();
    private static final int IN = 25, OUT = 25, END = RouletteWheel.SPIN + 45;
    private static Method setPosition;
    private static boolean active;

    static void seen(BlockPos pos) { TABLES.add(pos.immutable()); }

    private static double ease(double x) { x = Math.max(0, Math.min(1, x)); return x * x * (3 - 2 * x); }

    @SubscribeEvent
    public static void angles(ViewportEvent.ComputeCameraAngles e) {
        active = false;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || !mc.options.getCameraType().isFirstPerson()) return;
        for (var it = TABLES.iterator(); it.hasNext(); ) {
            BlockPos pos = it.next();
            if (!(mc.level.getBlockEntity(pos) instanceof RouletteTableEntity t)) { it.remove(); continue; }
            if (t.number < 0 || t.seatOf(mc.player.getUUID()) < 0) continue;
            double el = mc.level.getGameTime() + e.getPartialTick() - t.spinStart;
            if (el < 0 || el > END || (t.phase == RouletteTableEntity.BETTING && el > END)) continue;
            double k = ease(Math.min(el / IN, (END - el) / OUT));
            if (k <= 0) continue;
            Vec3 c = t.toWorld(RouletteDraw.WX, RouletteDraw.WZ).add(0, 1.0 + 2.4, 0);
            Camera cam = e.getCamera();
            Vec3 from = cam.getPosition();
            Vec3 at = from.lerp(c, k);
            float yaw = t.getBlockState().getValue(BigTableBlock.FACING).toYRot();
            float dy = ((yaw - e.getYaw()) % 360 + 540) % 360 - 180;
            e.setYaw((float) (e.getYaw() + dy * k));
            e.setPitch((float) (e.getPitch() + (89.9f - e.getPitch()) * k));
            try {
                if (setPosition == null) setPosition = ObfuscationReflectionHelper.findMethod(Camera.class, "m_90584_", Vec3.class);
                setPosition.invoke(cam, at);
            } catch (Throwable ignored) {}
            active = k > 0.3;
            return;
        }
    }

    @SubscribeEvent
    public static void hand(RenderHandEvent e) {
        if (active) e.setCanceled(true);
    }
}
