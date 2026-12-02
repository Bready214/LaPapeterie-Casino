package fr.lapapeterie.casino;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.List;

/** Jetons de casino + caisse de change (euros de La Papeterie - Économie ⇄ jetons). */
@Mod(CasinoMod.MODID)
public final class CasinoMod {
    public static final String MODID = "lapapeterie_casino";

    /** Valeurs des jetons, en euros. */
    public static final int[] VALUES = {1, 5, 10, 25, 50, 100, 500, 1000};

    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, MODID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MODID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    public static final List<RegistryObject<ChipItem>> CHIPS = new ArrayList<>();

    public static final RegistryObject<Block> CASHIER = BLOCKS.register("caisse_casino",
            () -> new CashierBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED)
                    .strength(2.5f, 6f).sound(SoundType.WOOD).noOcclusion()));

    static {
        for (int v : VALUES) {
            CHIPS.add(ITEMS.register("jeton_" + v, () -> new ChipItem(v, new Item.Properties().stacksTo(64))));
        }
        ITEMS.register("caisse_casino", () -> new BlockItem(CASHIER.get(), new Item.Properties()));
    }

    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("casino", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.lapapeterie_casino"))
            .icon(() -> new ItemStack(CHIPS.get(5).get()))
            .displayItems((params, out) -> {
                out.accept(CASHIER.get());
                CHIPS.forEach(c -> out.accept(c.get()));
            }).build());

    public CasinoMod() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        BLOCKS.register(bus);
        ITEMS.register(bus);
        TABS.register(bus);
        Network.register();
    }
}
