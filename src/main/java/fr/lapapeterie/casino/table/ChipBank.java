package fr.lapapeterie.casino.table;

import fr.lapapeterie.casino.CasinoMod;
import fr.lapapeterie.casino.ChipItem;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Jetons de l'inventaire vus comme un porte-monnaie (en euros). */
public final class ChipBank {
    private ChipBank() {}

    public static long count(Player p) {
        long euros = 0;
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (inv.getItem(i).getItem() instanceof ChipItem c) euros += (long) c.value() * inv.getItem(i).getCount();
        }
        return euros;
    }

    /** Retire {@code euros} de jetons (la monnaie est rendue en jetons). Faux si pas assez. */
    public static boolean take(Player p, long euros) {
        if (euros <= 0) return true;
        long total = count(p);
        if (total < euros) return false;
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (inv.getItem(i).getItem() instanceof ChipItem) inv.setItem(i, ItemStack.EMPTY);
        }
        give(p, total - euros);
        return true;
    }

    /** Donne {@code euros} en jetons (grosses coupures d'abord). */
    public static void give(Player p, long euros) {
        int[] v = CasinoMod.VALUES;
        for (int k = v.length - 1; k >= 0 && euros > 0; k--) {
            long n = euros / v[k];
            euros -= n * v[k];
            while (n > 0) {
                int s = (int) Math.min(64, n);
                ItemStack st = new ItemStack(CasinoMod.CHIPS.get(k).get(), s);
                if (!p.getInventory().add(st)) p.drop(st, false);
                n -= s;
            }
        }
    }
}
