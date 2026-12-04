package fr.lapapeterie.casino.table;

import fr.lapapeterie.casino.CasinoMod;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

/** Menu (sans cases) de la grande table de roulette : les jetons sont pris directement dans l'inventaire. */
public class RouletteMenu extends AbstractContainerMenu {
    public final BlockPos pos;

    public RouletteMenu(int id, Inventory inv, BlockPos pos) {
        super(CasinoMod.ROULETTE_MENU.get(), id);
        this.pos = pos;
    }

    @Override public ItemStack quickMoveStack(Player p, int i) { return ItemStack.EMPTY; }

    @Override
    public boolean stillValid(Player p) {
        return p.level().getBlockEntity(pos) instanceof RouletteTableEntity && p.distanceToSqr(pos.getCenter()) < 12 * 12;
    }
}
