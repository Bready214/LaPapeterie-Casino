package fr.lapapeterie.casino;

import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/** Logique serveur de la caisse. */
public final class CashierService {
    /** Nombre maximum de jetons achetés en une fois. */
    public static final int MAX_QTY = 64 * 9;

    private CashierService() {}

    private static boolean near(ServerPlayer p, BlockPos pos) {
        return p.level().getBlockState(pos).is(CasinoMod.CASHIER.get())
                && p.distanceToSqr(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5) < 64;
    }

    public static String buy(ServerPlayer p, BlockPos pos, int chipIndex, int qty, boolean card, String pin) {
        if (!near(p, pos)) return "Approchez-vous de la caisse.";
        if (!EcoBridge.present()) return "La banque (La Papeterie - Économie) n'est pas installée.";
        if (chipIndex < 0 || chipIndex >= CasinoMod.VALUES.length) return "Jeton inconnu.";
        if (qty < 1 || qty > MAX_QTY) return "Quantité entre 1 et " + MAX_QTY + ".";
        int value = CasinoMod.VALUES[chipIndex];
        long cents = (long) value * qty * 100L;
        try {
            String err = card ? EcoBridge.payByCard(p, cents, "Casino : achat de " + qty + " jeton(s) de " + value + " €", pin)
                    : EcoBridge.payInCash(p, cents);
            if (err != null) return "§c" + err;
        } catch (Exception e) {
            LogUtils.getLogger().error("Caisse casino : paiement impossible", e);
            return "§cErreur de la banque.";
        }
        ChipItem chip = CasinoMod.CHIPS.get(chipIndex).get();
        int left = qty;
        while (left > 0) {
            int n = Math.min(64, left);
            ItemStack s = new ItemStack(chip, n);
            if (!p.getInventory().add(s)) p.drop(s, false);
            left -= n;
        }
        return "§a" + qty + " jeton(s) de " + value + " € achetés (" + (cents / 100) + " €).";
    }

    /** Revend tous les jetons de l'inventaire. toBank : crédit sur le compte, sinon en liquide. */
    public static String sell(ServerPlayer p, BlockPos pos, boolean toBank) {
        if (!near(p, pos)) return "Approchez-vous de la caisse.";
        if (!EcoBridge.present()) return "La banque (La Papeterie - Économie) n'est pas installée.";
        Inventory inv = p.getInventory();
        long euros = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (inv.getItem(i).getItem() instanceof ChipItem c) euros += (long) c.value() * inv.getItem(i).getCount();
        }
        if (euros == 0) return "Vous n'avez aucun jeton.";
        long cents = euros * 100L;
        try {
            if (toBank) EcoBridge.deposit(p.getUUID(), p.getGameProfile().getName(), cents, "Casino : revente de jetons");
            else EcoBridge.giveCash(p, cents);
        } catch (Exception e) {
            LogUtils.getLogger().error("Caisse casino : versement impossible", e);
            return "§cErreur de la banque.";
        }
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (inv.getItem(i).getItem() instanceof ChipItem) inv.setItem(i, ItemStack.EMPTY);
        }
        return "§a" + euros + " € de jetons " + (toBank ? "versés sur votre compte." : "rendus en liquide.");
    }

    public static long chipsValue(ServerPlayer p) {
        long euros = 0;
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (inv.getItem(i).getItem() instanceof ChipItem c) euros += (long) c.value() * inv.getItem(i).getCount();
        }
        return euros;
    }
}
