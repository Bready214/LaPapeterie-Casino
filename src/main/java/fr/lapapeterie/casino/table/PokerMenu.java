package fr.lapapeterie.casino.table;

import fr.lapapeterie.casino.CasinoMod;
import fr.lapapeterie.casino.ChipItem;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Menu de la grande table de poker, calqué sur celui de MineVegas : trois cases pour la cave
 * où l'on pose ses jetons, plus l'inventaire. Les cases sont masquées pendant la main.
 */
public class PokerMenu extends AbstractContainerMenu {
    public static final int[] BET_X = {72, 103, 134};
    public static final int BET_Y = 88, INV_X = 31, INV_Y = 176;
    public static final int B_BUY = 0;

    public final BlockPos pos;
    public final SimpleContainer bets = new SimpleContainer(3);
    /** Côté client : vrai quand la fenêtre de mise est affichée (sinon les cases sont cachées). */
    public boolean slotsShown = true;

    public PokerMenu(int id, Inventory inv, BlockPos pos) {
        super(CasinoMod.POKER_MENU.get(), id);
        this.pos = pos;
        for (int i = 0; i < 3; i++) {
            addSlot(new Slot(bets, i, BET_X[i], BET_Y) {
                @Override public boolean mayPlace(ItemStack s) { return s.getItem() instanceof ChipItem; }
                @Override public boolean isActive() { return slotsShown; }
            });
        }
        for (int r = 0; r < 3; r++)
            for (int c = 0; c < 9; c++)
                addSlot(new Slot(inv, c + r * 9 + 9, INV_X + c * 18, INV_Y + r * 18) {
                    @Override public boolean isActive() { return slotsShown; }
                });
        for (int c = 0; c < 9; c++)
            addSlot(new Slot(inv, c, INV_X + c * 18, INV_Y + 58) {
                @Override public boolean isActive() { return slotsShown; }
            });
    }

    public long staged() {
        long v = 0;
        for (int i = 0; i < 3; i++) {
            ItemStack s = bets.getItem(i);
            if (s.getItem() instanceof ChipItem c) v += (long) c.value() * s.getCount();
        }
        return v;
    }

    private PokerTableEntity table(Player p) {
        return p.level().getBlockEntity(pos) instanceof PokerTableEntity t ? t : null;
    }

    @Override
    public boolean clickMenuButton(Player p, int id) {
        PokerTableEntity t = table(p);
        if (t == null || !(p instanceof ServerPlayer sp) || id != B_BUY) return false;
        t.buyInFromMenu(sp, this);
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player p, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack s = slot.getItem(), copy = s.copy();
        if (index < 3) {
            if (!moveItemStackTo(s, 3, slots.size(), true)) return ItemStack.EMPTY;
        } else {
            if (!(s.getItem() instanceof ChipItem) || !moveItemStackTo(s, 0, 3, false)) return ItemStack.EMPTY;
        }
        if (s.isEmpty()) slot.set(ItemStack.EMPTY); else slot.setChanged();
        return copy;
    }

    @Override
    public boolean stillValid(Player p) {
        return table(p) != null && p.distanceToSqr(pos.getCenter()) < 12 * 12;
    }

    @Override
    public void removed(Player p) {
        super.removed(p);
        if (!p.level().isClientSide) clearContainer(p, bets);
    }
}
