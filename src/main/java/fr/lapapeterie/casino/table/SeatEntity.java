package fr.lapapeterie.casino.table;

import fr.lapapeterie.casino.CasinoMod;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/** Siège invisible sur lequel s'assoit un joueur placé à une grande table. Disparaît dès qu'il est vide. */
@net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid = CasinoMod.MODID)
public class SeatEntity extends Entity {
    /** Tant que vrai, on ne descend pas de la chaise en s'accroupissant : seul « Se lever » libère. */
    public boolean locked = true;

    @net.minecraftforge.eventbus.api.SubscribeEvent
    public static void onDismount(net.minecraftforge.event.entity.EntityMountEvent e) {
        if (e.isDismounting() && !e.getLevel().isClientSide && e.getEntityBeingMounted() instanceof SeatEntity s && s.locked
                && !s.isRemoved() && e.getEntityMounting() instanceof net.minecraft.world.entity.player.Player p
                && p.isAlive() && p.isShiftKeyDown()) e.setCanceled(true);
    }

    public SeatEntity(EntityType<?> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    public SeatEntity(Level level, double x, double y, double z, float yaw) {
        this(CasinoMod.SEAT.get(), level);
        setPos(x, y, z);
        setYRot(yaw);
    }

    @Override protected void defineSynchedData() {}
    @Override protected void readAdditionalSaveData(CompoundTag t) {}
    @Override protected void addAdditionalSaveData(CompoundTag t) {}
    @Override public boolean shouldBeSaved() { return false; }
    @Override public double getPassengersRidingOffset() { return 0; }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && tickCount > 2 && getPassengers().isEmpty()) discard();
    }
}
