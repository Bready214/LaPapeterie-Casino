package fr.lapapeterie.casino;

import com.mojang.logging.LogUtils;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Vérification lancée seulement avec -Dlapapeterie_casino.selftest=true. */
@Mod.EventBusSubscriber(modid = CasinoMod.MODID)
public final class SelfTest {
    @SubscribeEvent
    public static void started(ServerStartedEvent e) {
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
