package fr.lapapeterie.casino.client;

import fr.lapapeterie.casino.Network;
import fr.lapapeterie.casino.table.BlackjackTableEntity;
import fr.lapapeterie.casino.table.PokerTableEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

import java.util.HashMap;
import java.util.Map;

public final class ClientHooks {
    private ClientHooks() {}

    private record HoleCards(int hand, int c1, int c2) {}

    private static final Map<BlockPos, HoleCards> HOLES = new HashMap<>();

    public static void openCashier(BlockPos pos) {
        Minecraft.getInstance().setScreen(new CashierScreen(pos));
    }

    public static void state(Network.State s) {
        if (Minecraft.getInstance().screen instanceof CashierScreen screen) screen.update(s);
    }

    public static void openTable(BlockPos pos) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        var be = level.getBlockEntity(pos);
    }

    public static void hole(Network.Hole h) {
        HOLES.put(h.pos(), new HoleCards(h.hand(), h.c1(), h.c2()));
    }

    /** Mes cartes à cette table pour la main en cours, ou null. */
    public static int[] holeFor(BlockPos pos, int hand) {
        HoleCards c = HOLES.get(pos);
        return c == null || c.hand() != hand || c.c1() < 0 ? null : new int[]{c.c1(), c.c2()};
    }
}
