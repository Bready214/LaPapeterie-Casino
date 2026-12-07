package fr.lapapeterie.casino.client;

import fr.lapapeterie.casino.CasinoMod;

public final class ClientSetup implements net.fabricmc.api.ClientModInitializer {

    @Override
    public void onInitializeClient() {
            net.minecraft.client.gui.screens.MenuScreens.register(CasinoMod.BLACKJACK_MENU.get(), BlackjackTableScreen::new);
            net.minecraft.client.gui.screens.MenuScreens.register(CasinoMod.POKER_MENU.get(), PokerTableScreen::new);
            net.minecraft.client.gui.screens.MenuScreens.register(CasinoMod.ROULETTE_MENU.get(), RouletteTableScreen::new);
        net.minecraft.client.renderer.blockentity.BlockEntityRenderers.register(CasinoMod.BLACKJACK_BE.get(), BigTableRenderer::new);
        net.minecraft.client.renderer.blockentity.BlockEntityRenderers.register(CasinoMod.POKER_BE.get(), BigTableRenderer::new);
        net.minecraft.client.renderer.blockentity.BlockEntityRenderers.register(CasinoMod.ROULETTE_BE.get(), BigTableRenderer::new);
        net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(CasinoMod.SEAT.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);
    }
}
