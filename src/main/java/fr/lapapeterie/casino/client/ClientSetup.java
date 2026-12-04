package fr.lapapeterie.casino.client;

import fr.lapapeterie.casino.CasinoMod;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = CasinoMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    private ClientSetup() {}

    @SubscribeEvent
    public static void setup(net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent e) {
        e.enqueueWork(() -> {
            net.minecraft.client.gui.screens.MenuScreens.register(CasinoMod.BLACKJACK_MENU.get(), BlackjackTableScreen::new);
            net.minecraft.client.gui.screens.MenuScreens.register(CasinoMod.POKER_MENU.get(), PokerTableScreen::new);
            net.minecraft.client.gui.screens.MenuScreens.register(CasinoMod.ROULETTE_MENU.get(), RouletteTableScreen::new);
        });
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerBlockEntityRenderer(CasinoMod.BLACKJACK_BE.get(), BigTableRenderer::new);
        e.registerBlockEntityRenderer(CasinoMod.POKER_BE.get(), BigTableRenderer::new);
        e.registerBlockEntityRenderer(CasinoMod.ROULETTE_BE.get(), BigTableRenderer::new);
        e.registerEntityRenderer(CasinoMod.SEAT.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);
    }
}
