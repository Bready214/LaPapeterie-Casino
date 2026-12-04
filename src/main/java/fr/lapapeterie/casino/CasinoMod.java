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

    public static final DeferredRegister<net.minecraft.world.entity.EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MODID);
    public static final RegistryObject<net.minecraft.world.entity.EntityType<fr.lapapeterie.casino.table.SeatEntity>> SEAT =
            ENTITIES.register("siege", () -> net.minecraft.world.entity.EntityType.Builder
                    .<fr.lapapeterie.casino.table.SeatEntity>of(fr.lapapeterie.casino.table.SeatEntity::new, net.minecraft.world.entity.MobCategory.MISC)
                    .sized(0.01f, 0.01f).noSummon().clientTrackingRange(10).build("siege"));
    public static final DeferredRegister<net.minecraft.world.level.block.entity.BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, MODID);

    public static final List<RegistryObject<ChipItem>> CHIPS = new ArrayList<>();

    private static BlockBehaviour.Properties tableProps() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GREEN).strength(2.5f, 6f)
                .sound(SoundType.WOOD).noOcclusion().dynamicShape();
    }

    public static final RegistryObject<fr.lapapeterie.casino.table.BigTableBlock> BLACKJACK_TABLE = BLOCKS.register("grande_table_blackjack",
            () -> new fr.lapapeterie.casino.table.BigTableBlock(fr.lapapeterie.casino.table.TableKind.BLACKJACK,
                    () -> CasinoMod.BLACKJACK_BE.get(), tableProps()));
    public static final RegistryObject<fr.lapapeterie.casino.table.BigTableBlock> POKER_TABLE = BLOCKS.register("grande_table_poker",
            () -> new fr.lapapeterie.casino.table.BigTableBlock(fr.lapapeterie.casino.table.TableKind.POKER,
                    () -> CasinoMod.POKER_BE.get(), tableProps()));

    public static final RegistryObject<fr.lapapeterie.casino.table.BigTableBlock> ROULETTE_TABLE = BLOCKS.register("grande_table_roulette",
            () -> new fr.lapapeterie.casino.table.BigTableBlock(fr.lapapeterie.casino.table.TableKind.ROULETTE,
                    () -> CasinoMod.ROULETTE_BE.get(), tableProps()));
    public static final RegistryObject<net.minecraft.world.level.block.entity.BlockEntityType<fr.lapapeterie.casino.table.RouletteTableEntity>> ROULETTE_BE =
            BLOCK_ENTITIES.register("grande_table_roulette", () -> net.minecraft.world.level.block.entity.BlockEntityType.Builder
                    .of(fr.lapapeterie.casino.table.RouletteTableEntity::new, ROULETTE_TABLE.get()).build(null));
    public static final RegistryObject<net.minecraft.world.level.block.entity.BlockEntityType<fr.lapapeterie.casino.table.BlackjackTableEntity>> BLACKJACK_BE =
            BLOCK_ENTITIES.register("grande_table_blackjack", () -> net.minecraft.world.level.block.entity.BlockEntityType.Builder
                    .of(fr.lapapeterie.casino.table.BlackjackTableEntity::new, BLACKJACK_TABLE.get()).build(null));
    public static final DeferredRegister<net.minecraft.world.inventory.MenuType<?>> MENUS =
            DeferredRegister.create(ForgeRegistries.MENU_TYPES, MODID);
    public static final RegistryObject<net.minecraft.world.inventory.MenuType<fr.lapapeterie.casino.table.BlackjackMenu>> BLACKJACK_MENU =
            MENUS.register("grande_table_blackjack", () -> net.minecraftforge.common.extensions.IForgeMenuType.create(
                    (id, inv, buf) -> new fr.lapapeterie.casino.table.BlackjackMenu(id, inv, buf.readBlockPos())));
    public static final RegistryObject<net.minecraft.world.inventory.MenuType<fr.lapapeterie.casino.table.RouletteMenu>> ROULETTE_MENU =
            MENUS.register("grande_table_roulette", () -> net.minecraftforge.common.extensions.IForgeMenuType.create(
                    (id, inv, buf) -> new fr.lapapeterie.casino.table.RouletteMenu(id, inv, buf.readBlockPos())));
    public static final RegistryObject<net.minecraft.world.inventory.MenuType<fr.lapapeterie.casino.table.PokerMenu>> POKER_MENU =
            MENUS.register("grande_table_poker", () -> net.minecraftforge.common.extensions.IForgeMenuType.create(
                    (id, inv, buf) -> new fr.lapapeterie.casino.table.PokerMenu(id, inv, buf.readBlockPos())));
    public static final RegistryObject<net.minecraft.world.level.block.entity.BlockEntityType<fr.lapapeterie.casino.table.PokerTableEntity>> POKER_BE =
            BLOCK_ENTITIES.register("grande_table_poker", () -> net.minecraft.world.level.block.entity.BlockEntityType.Builder
                    .of(fr.lapapeterie.casino.table.PokerTableEntity::new, POKER_TABLE.get()).build(null));

    public static final RegistryObject<Block> CASHIER = BLOCKS.register("caisse_casino",
            () -> new CashierBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED)
                    .strength(2.5f, 6f).sound(SoundType.WOOD).noOcclusion()));

    static {
        for (int v : VALUES) {
            CHIPS.add(ITEMS.register("jeton_" + v, () -> new ChipItem(v, new Item.Properties().stacksTo(64))));
        }
        ITEMS.register("caisse_casino", () -> new BlockItem(CASHIER.get(), new Item.Properties()));
        ITEMS.register("grande_table_blackjack", () -> new BlockItem(BLACKJACK_TABLE.get(), new Item.Properties()));
        ITEMS.register("grande_table_poker", () -> new BlockItem(POKER_TABLE.get(), new Item.Properties()));
        ITEMS.register("grande_table_roulette", () -> new BlockItem(ROULETTE_TABLE.get(), new Item.Properties()));
    }

    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("casino", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.lapapeterie_casino"))
            .icon(() -> new ItemStack(CHIPS.get(5).get()))
            .displayItems((params, out) -> {
                out.accept(CASHIER.get());
                out.accept(BLACKJACK_TABLE.get());
                out.accept(POKER_TABLE.get());
                out.accept(ROULETTE_TABLE.get());
                CHIPS.forEach(c -> out.accept(c.get()));
            }).build());

    public CasinoMod() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        BLOCKS.register(bus);
        ITEMS.register(bus);
        TABS.register(bus);
        BLOCK_ENTITIES.register(bus);
        ENTITIES.register(bus);
        MENUS.register(bus);
        Network.register();
    }
}
