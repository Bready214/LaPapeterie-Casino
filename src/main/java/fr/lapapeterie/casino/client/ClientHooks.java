package fr.lapapeterie.casino.client;

import fr.lapapeterie.casino.Network;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

public final class ClientHooks {
    private ClientHooks() {}

    public static void openCashier(BlockPos pos) {
        Minecraft.getInstance().setScreen(new CashierScreen(pos));
    }

    public static void state(Network.State s) {
        if (Minecraft.getInstance().screen instanceof CashierScreen screen) screen.update(s);
    }
}
