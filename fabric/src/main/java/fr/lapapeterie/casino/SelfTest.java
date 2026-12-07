package fr.lapapeterie.casino;

import com.mojang.logging.LogUtils;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Vérification lancée seulement avec -Dlapapeterie_casino.selftest=true. */
public final class SelfTest {
    public static void init() {
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STARTED.register(s -> started());
    }

    static void started() {
        if (!Boolean.getBoolean("lapapeterie_casino.selftest")) return;
        try {
            var m = Class.forName("fr.minevegas.casino.CasinoBets").getMethod("accepts", ItemStack.class);
            LogUtils.getLogger().info("SELFTEST diamant={} jeton={} economie={}",
                    m.invoke(null, new ItemStack(Items.DIAMOND)),
                    m.invoke(null, new ItemStack(CasinoMod.CHIPS.get(2).get())), EcoBridge.present());
        } catch (Throwable t) {
            LogUtils.getLogger().error("SELFTEST échec", t);
        }
    }
}
