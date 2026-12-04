package fr.lapapeterie.casino.table;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Entité commune des grandes tables : propriétaire, sommes dues aux joueurs absents,
 * synchronisation de l'état public (lu par l'écran et le rendu).
 */
public abstract class TableBlockEntity extends BlockEntity {
    protected UUID owner;
    /** Jetons dus aux joueurs partis/déconnectés, rendus à leur prochain passage. */
    protected final Map<UUID, Long> owed = new HashMap<>();
    private boolean dirtySync;

    protected TableBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public void setOwner(UUID id) { owner = id; setChanged(); }

    public boolean isOwner(Player p) { return owner == null || owner.equals(p.getUUID()) || p.hasPermissions(2); }

    public TableKind kind() { return ((BigTableBlock) getBlockState().getBlock()).kind; }

    // ----------------------------------------------------------------- argent

    /** Paie un joueur en jetons, ou garde la somme s'il n'est pas là. */
    protected void pay(UUID id, long euros) {
        if (euros <= 0) return;
        ServerPlayer p = online(id);
        if (p != null && p.distanceToSqr(worldPosition.getCenter()) < 32 * 32) {
            ChipBank.give(p, euros);
        } else {
            owed.merge(id, euros, Long::sum);
            setChanged();
        }
    }

    @Nullable
    protected ServerPlayer online(UUID id) {
        if (level == null || level.getServer() == null) return null;
        return level.getServer().getPlayerList().getPlayer(id);
    }

    protected void settleOwed(ServerPlayer p) {
        Long o = owed.remove(p.getUUID());
        if (o != null && o > 0) {
            ChipBank.give(p, o);
            p.sendSystemMessage(Component.literal("§6Vous récupérez " + o + " € de jetons laissés à la table."));
            setChanged();
        }
    }

    /** Table cassée : tout le monde est remboursé. */
    public abstract void refundAll();

    // ---------------------------------------------------------------- jeu

    public void open(ServerPlayer p) {
        settleOwed(p);
        for (int i = 0; i < seatCount(); i++) if (p.getUUID().equals(seatPlayer(i))) sitOn(p, i);
        sync();
        fr.lapapeterie.casino.Network.openTable(p, worldPosition);
        sendPrivate(p);
    }

    /** Envoie à ce joueur ce qu'il est seul à voir (ses cartes de poker). */
    protected void sendPrivate(ServerPlayer p) {}

    public abstract void action(ServerPlayer p, int action, long amount);

    public abstract void serverTick();

    // ---------------------------------------------------------------- chaises

    protected abstract int seatCount();
    @Nullable protected abstract UUID seatPlayer(int i);
    private UUID[] mountedFor;

    /** Position d'une chaise dans le repère « pixels » de la table (x, z). */
    public static float[] chair(TableKind k, int i) {
        if (k == TableKind.BLACKJACK) {
            double a = Math.toRadians(150 - 40 * i);
            return new float[]{(float) (24 + 1.25 * 24 * Math.cos(a)), (float) (32 - 1.2 * 31 * Math.sin(a))};
        }
        if (k == TableKind.ROULETTE) {
            float[] xs = {26, 36, 46, 56};
            return new float[]{xs[i % 4], i < 4 ? -4 : 36};
        }
        float[][] s = {{14, -4}, {32, -4}, {50, -4}, {50, 36}, {32, 36}, {14, 36}};
        return s[i];
    }

    /** Point du monde correspondant à un point (x, z) en pixels de la table. */
    public net.minecraft.world.phys.Vec3 toWorld(float x, float z) {
        TableKind k = kind();
        net.minecraft.core.Direction f = getBlockState().getValue(BigTableBlock.FACING);
        double lx = x * TableKind.SCALE / 16 - 0.5 - k.masterX, lz = -z * TableKind.SCALE / 16 + 0.5;
        double t = Math.toRadians(180 - f.toYRot()), c = Math.cos(t), sn = Math.sin(t);
        double wx = lx * c + lz * sn, wz = -lx * sn + lz * c;
        return new net.minecraft.world.phys.Vec3(worldPosition.getX() + 0.5 + wx, worldPosition.getY(), worldPosition.getZ() + 0.5 + wz);
    }

    /** Assoit le joueur sur la chaise de sa place, tourné vers la table. */
    public void sitOn(ServerPlayer p, int i) {
        if (level == null || p.getVehicle() instanceof SeatEntity) return;
        float[] c = chair(kind(), i);
        var pos = toWorld(c[0], c[1]);
        float[] cm = kind() == TableKind.ROULETTE ? new float[]{c[0], 16} : new float[]{kind() == TableKind.BLACKJACK ? 24 : 32, 16};
        var mid = toWorld(cm[0], cm[1]);
        float yaw = (float) Math.toDegrees(Math.atan2(-(mid.x - pos.x), mid.z - pos.z));
        p.stopRiding();
        SeatEntity e = new SeatEntity(level, pos.x, pos.y + 0.22, pos.z, yaw);
        level.addFreshEntity(e);
        p.startRiding(e, true);
        p.setYRot(yaw); p.setYHeadRot(yaw);
        p.connection.teleport(pos.x, pos.y + 0.22, pos.z, yaw, p.getXRot());
    }

    /** Vrai quand une main est en cours (l'interface se rouvre seule au début de la partie). */
    protected abstract boolean inPlay();
    private boolean wasInPlay;

    private boolean viewing(ServerPlayer p) {
        var m = p.containerMenu;
        return m instanceof BlackjackMenu b && b.pos.equals(worldPosition) || m instanceof PokerMenu k && k.pos.equals(worldPosition)
                || m instanceof RouletteMenu r && r.pos.equals(worldPosition);
    }

    private void reopenTick() {
        boolean play = inPlay(), start = play && !wasInPlay;
        wasInPlay = play;
        if (start) {
            for (int i = 0; i < seatCount(); i++) {
                UUID id = seatPlayer(i);
                ServerPlayer p = id == null ? null : online(id);
                if (p != null && !viewing(p) && p.distanceToSqr(worldPosition.getCenter()) < 16 * 16) open(p);
            }
        }
    }

    private void chairTick() {
        if (level == null || level.isClientSide || level.getGameTime() % 5 != 0) return;
        int n = seatCount();
        if (mountedFor == null || mountedFor.length != n) mountedFor = new UUID[n];
        for (int i = 0; i < n; i++) {
            UUID id = seatPlayer(i);
            if (java.util.Objects.equals(id, mountedFor[i])) continue;
            if (mountedFor[i] != null) {
                ServerPlayer old = online(mountedFor[i]);
                if (old != null && old.getVehicle() instanceof SeatEntity se) { se.locked = false; old.stopRiding(); }
            }
            mountedFor[i] = id;
            if (id != null) {
                ServerPlayer p = online(id);
                if (p != null && p.distanceToSqr(worldPosition.getCenter()) < 16 * 16) sitOn(p, i);
            }
        }
    }

    protected void endTick() {
        if (level != null && !level.isClientSide) reopenTick();
        chairTick();
        if (dirtySync) {
            dirtySync = false;
            setChanged();
            if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    /** Demande l'envoi de l'état public aux joueurs proches (fin de tick). */
    protected void sync() { dirtySync = true; }

    protected long now() { return level == null ? 0 : level.getGameTime(); }

    protected static String nameOf(ServerPlayer p) { return p.getGameProfile().getName(); }

    // ------------------------------------------------------------ sauvegarde

    /** État public du jeu (envoyé aux clients). */
    /** full : sauvegarde complète (cartes cachées comprises) ; sinon seulement ce que tout le monde voit. */
    protected abstract void writeGame(CompoundTag tag, boolean full);

    protected abstract void readGame(CompoundTag tag);

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (owner != null) tag.putUUID("owner", owner);
        ListTag l = new ListTag();
        owed.forEach((k, v) -> {
            CompoundTag t = new CompoundTag();
            t.putUUID("id", k);
            t.putLong("v", v);
            l.add(t);
        });
        tag.put("owed", l);
        writeGame(tag, true);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        owner = tag.hasUUID("owner") ? tag.getUUID("owner") : null;
        owed.clear();
        for (Tag t : tag.getList("owed", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            owed.put(c.getUUID("id"), c.getLong("v"));
        }
        readGame(tag);
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = new CompoundTag();
        if (owner != null) tag.putUUID("owner", owner);
        writeGame(tag, false);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        owner = tag.hasUUID("owner") ? tag.getUUID("owner") : null;
        readGame(tag);
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(worldPosition).inflate(9);
    }
}
