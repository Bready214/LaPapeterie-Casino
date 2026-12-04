package fr.lapapeterie.casino;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;
import java.util.function.Supplier;

public final class Network {
    private static final String VERSION = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(CasinoMod.MODID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

    private Network() {}

    public static void register() {
        CHANNEL.registerMessage(0, Action.class, Action::write, Action::read, Action::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(1, State.class, State::write, State::read, State::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(2, TableAction.class, TableAction::write, TableAction::read, TableAction::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(3, OpenTable.class, OpenTable::write, OpenTable::read, OpenTable::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(4, Hole.class, Hole::write, Hole::read, Hole::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    public static void openTable(ServerPlayer p, BlockPos pos) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new OpenTable(pos));
    }

    public static void sendHole(ServerPlayer p, BlockPos pos, int hand, int c1, int c2) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new Hole(pos, hand, c1, c2));
    }

    /** Coup joué à une grande table. */
    public record TableAction(BlockPos pos, int action, long amount) {
        static void write(TableAction a, FriendlyByteBuf b) { b.writeBlockPos(a.pos); b.writeVarInt(a.action); b.writeVarLong(a.amount); }

        static TableAction read(FriendlyByteBuf b) { return new TableAction(b.readBlockPos(), b.readVarInt(), b.readVarLong()); }

        static void handle(TableAction a, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> {
                ServerPlayer p = ctx.get().getSender();
                if (p == null || p.distanceToSqr(a.pos.getCenter()) > 12 * 12) return;
                if (p.level().getBlockEntity(a.pos) instanceof fr.lapapeterie.casino.table.TableBlockEntity be) {
                    be.action(p, a.action, a.amount);
                }
            });
            ctx.get().setPacketHandled(true);
        }
    }

    public record OpenTable(BlockPos pos) {
        static void write(OpenTable o, FriendlyByteBuf b) { b.writeBlockPos(o.pos); }

        static OpenTable read(FriendlyByteBuf b) { return new OpenTable(b.readBlockPos()); }

        static void handle(OpenTable o, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> () -> fr.lapapeterie.casino.client.ClientHooks.openTable(o.pos)));
            ctx.get().setPacketHandled(true);
        }
    }

    /** Cartes privées d'un joueur de poker. */
    public record Hole(BlockPos pos, int hand, int c1, int c2) {
        static void write(Hole h, FriendlyByteBuf b) { b.writeBlockPos(h.pos); b.writeVarInt(h.hand); b.writeInt(h.c1); b.writeInt(h.c2); }

        static Hole read(FriendlyByteBuf b) { return new Hole(b.readBlockPos(), b.readVarInt(), b.readInt(), b.readInt()); }

        static void handle(Hole h, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> () -> fr.lapapeterie.casino.client.ClientHooks.hole(h)));
            ctx.get().setPacketHandled(true);
        }
    }

    public static void sendState(ServerPlayer p, String message) {
        State s = new State(EcoBridge.balance(p.getUUID()), EcoBridge.countCash(p), CashierService.chipsValue(p), message);
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), s);
    }

    /** type : 0 achat, 1 revente sur le compte, 2 revente en liquide. */
    public record Action(BlockPos pos, int type, int chip, int qty, boolean card, String pin) {
        static void write(Action a, FriendlyByteBuf b) {
            b.writeBlockPos(a.pos); b.writeVarInt(a.type); b.writeVarInt(a.chip); b.writeVarInt(a.qty);
            b.writeBoolean(a.card); b.writeUtf(a.pin, 8);
        }

        static Action read(FriendlyByteBuf b) {
            return new Action(b.readBlockPos(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readBoolean(), b.readUtf(8));
        }

        static void handle(Action a, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> {
                ServerPlayer p = ctx.get().getSender();
                if (p == null) return;
                String msg = switch (a.type) {
                    case 0 -> CashierService.buy(p, a.pos, a.chip, a.qty, a.card, a.pin);
                    case 1 -> CashierService.sell(p, a.pos, true);
                    case 2 -> CashierService.sell(p, a.pos, false);
                    default -> "";
                };
                sendState(p, msg);
            });
            ctx.get().setPacketHandled(true);
        }
    }

    public record State(long balanceCents, long cashCents, long chipsEuros, String message) {
        static void write(State s, FriendlyByteBuf b) {
            b.writeLong(s.balanceCents); b.writeLong(s.cashCents); b.writeLong(s.chipsEuros); b.writeUtf(s.message);
        }

        static State read(FriendlyByteBuf b) {
            return new State(b.readLong(), b.readLong(), b.readLong(), b.readUtf());
        }

        static void handle(State s, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> () -> fr.lapapeterie.casino.client.ClientHooks.state(s)));
            ctx.get().setPacketHandled(true);
        }
    }
}
