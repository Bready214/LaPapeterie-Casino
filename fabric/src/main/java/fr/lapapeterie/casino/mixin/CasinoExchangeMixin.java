package fr.lapapeterie.casino.mixin;

import fr.lapapeterie.casino.CasinoMod;
import fr.lapapeterie.casino.ChipItem;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;

/**
 * MineVegas paie un gain en copiant le jeton misé (25 € x2 = deux jetons de 25 €).
 * On regroupe la somme en jetons les plus gros possibles (un jeton de 50 €).
 */
@Pseudo
@Mixin(targets = "fr.minevegas.casino.CasinoExchange", remap = false)
public abstract class CasinoExchangeMixin {
    /**
     * Gain en jetons du casino : calculé en euros (100 € x0,25 = 25 €), et non en nombre de
     * jetons misés (1 jeton x0,25 = 0 jeton), puis rendu avec les plus gros jetons possibles.
     */
    @Inject(method = "payout", at = @At("HEAD"), cancellable = true, remap = false)
    private static void lapapeterie$euros(ItemStack stake, int num, int den, int roll,
                                          fr.minevegas.casino.CasinoExchange.Rule rule, boolean refund,
                                          CallbackInfoReturnable<List<ItemStack>> cir) {
        if (refund || stake == null || stake.isEmpty() || !(stake.getItem() instanceof ChipItem c) || num < 0 || den <= 0) return;
        if (rule != null) {
            var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stake.getItem());
            boolean applies = id.toString().equals(rule.stake()) || id.equals(net.minecraft.resources.ResourceLocation.tryParse(rule.stake()));
            boolean identity = !rule.profit() && rule.count() == 1 && rule.stake().equals(rule.item());
            if (applies && !identity) return; // règle d'échange vers un autre objet : on laisse MineVegas
        }
        long total = (long) c.value() * stake.getCount() * num;
        long euros = fr.minevegas.casino.FairPayout.share(total, den, roll);
        cir.setReturnValue(greedy(euros, new ArrayList<>()));
    }

    private static List<ItemStack> greedy(long total, List<ItemStack> out) {
        int[] v = CasinoMod.VALUES;
        for (int i = v.length - 1; i >= 0 && total > 0; i--) {
            long n = total / v[i];
            total -= n * v[i];
            while (n > 0) {
                int k = (int) Math.min(n, 64);
                out.add(new ItemStack(CasinoMod.CHIPS.get(i).get(), k));
                n -= k;
            }
        }
        return out;
    }

    @Inject(method = "payout", at = @At("RETURN"), cancellable = true, remap = false)
    private static void lapapeterie$regroup(CallbackInfoReturnable<List<ItemStack>> cir) {
        List<ItemStack> in = cir.getReturnValue();
        if (in == null || in.isEmpty()) return;
        long total = 0;
        List<ItemStack> out = new ArrayList<>();
        for (ItemStack s : in) {
            if (s.getItem() instanceof ChipItem c) total += (long) c.value() * s.getCount();
            else out.add(s);
        }
        if (total == 0) return;
        int[] v = CasinoMod.VALUES;
        for (int i = v.length - 1; i >= 0 && total > 0; i--) {
            long n = total / v[i];
            total -= n * v[i];
            while (n > 0) {
                int k = (int) Math.min(n, 64);
                out.add(new ItemStack(CasinoMod.CHIPS.get(i).get(), k));
                n -= k;
            }
        }
        cir.setReturnValue(out);
    }
}
