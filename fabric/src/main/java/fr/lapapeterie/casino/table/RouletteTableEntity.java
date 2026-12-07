package fr.lapapeterie.casino.table;

import fr.lapapeterie.casino.CasinoMod;
import fr.lapapeterie.casino.ChipItem;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

import java.util.*;

/**
 * Grande table de roulette européenne, jusqu'à 8 joueurs. 30 s pour miser (moins si tout le monde est prêt),
 * puis la roue MineVegas tourne en direct sur la table et les gains réels sont payés (plein 35:1 … simple 1:1).
 */
public class RouletteTableEntity extends TableBlockEntity {
    public static final int BETTING = 0, SPINNING = 1, RESULTS = 2;
    public static final int SIT = 1, LEAVE = 2, PLACE = 3, REMOVE = 4, CLEAR = 5, READY = 6;
    public static final int BET_TIME = 600, RESULT_TIME = 120, SEATS = 8;

    public static final class Seat {
        public UUID id;
        public String name = "";
        public boolean ready;
        public boolean empty() { return id == null; }
    }

    public static final class Bet {
        public UUID id;
        public long mask, amount;
        public float x, y;
        public int[] chips = new int[8];
    }

    public final Seat[] seats = new Seat[SEATS];
    public final List<Bet> bets = new ArrayList<>();
    public final List<Integer> history = new ArrayList<>();
    public int phase = BETTING, number = -1;
    /** Angle de repos de la roue avant le lancer en cours (radians). */
    public float rest;
    public long deadline, spinStart, resultsAt;

    public RouletteTableEntity(BlockPos pos, BlockState state) {
        super(CasinoMod.ROULETTE_BE.get(), pos, state);
        for (int i = 0; i < SEATS; i++) seats[i] = new Seat();
    }

    public int seatOf(UUID id) {
        for (int i = 0; i < SEATS; i++) if (id.equals(seats[i].id)) return i;
        return -1;
    }

    public long staked(UUID id) {
        long s = 0;
        for (Bet b : bets) if (id.equals(b.id)) s += b.amount;
        return s;
    }

    @Override
    public void open(ServerPlayer p) {
        settleOwed(p);
        for (int i = 0; i < SEATS; i++) if (p.getUUID().equals(seats[i].id)) sitOn(p, i);
        sync();
        endTick();
        fr.lapapeterie.casino.forge.NetworkHooks.openScreen(p, new net.minecraft.world.SimpleMenuProvider(
                (id, inv, pl) -> new RouletteMenu(id, inv, worldPosition), Component.literal("Roulette")),
                buf -> buf.writeBlockPos(worldPosition));
    }

    // ------------------------------------------------------------------ actions

    @Override
    public void action(ServerPlayer p, int action, long amount) {
        int idx = seatOf(p.getUUID());
        switch (action) {
            case SIT -> { if (idx < 0) sit(p); }
            case LEAVE -> {
                if (idx < 0) return;
                if (phase == BETTING) refundAll(p.getUUID());
                seats[idx] = new Seat();
            }
            case READY -> {
                if (idx < 0 || phase != BETTING) return;
                seats[idx].ready = !seats[idx].ready;
            }
            case CLEAR -> { if (phase == BETTING) refundAll(p.getUUID()); }
            case PLACE, REMOVE -> {
                if (phase != BETTING) { p.displayClientMessage(Component.literal("§cRien ne va plus !"), true); return; }
                int chip = (int) (amount & 15);
                float x = (amount >>> 4 & 0xFFFF) / 1000f, y = (amount >>> 20 & 0xFFFF) / 1000f;
                RouletteLayout.Spot spot = RouletteLayout.hit(x, y);
                if (spot == null) return;
                if (action == REMOVE) { remove(p, spot.mask()); break; }
                if (idx < 0 && (idx = sit(p)) < 0) return;
                if (chip >= CasinoMod.VALUES.length || !takeChip(p, chip)) {
                    p.displayClientMessage(Component.literal("§cVous n'avez pas de jeton de " + CasinoMod.VALUES[Math.min(chip, 7)] + " €."), true);
                    return;
                }
                Bet b = null;
                for (Bet e : bets) if (e.id.equals(p.getUUID()) && e.mask == spot.mask()) b = e;
                if (b == null) {
                    b = new Bet();
                    b.id = p.getUUID(); b.mask = spot.mask(); b.x = spot.x(); b.y = spot.y();
                    bets.add(b);
                }
                b.chips[chip]++;
                b.amount += CasinoMod.VALUES[chip];
                seats[idx].ready = false;
                if (deadline == 0) deadline = now() + BET_TIME;
            }
            default -> { return; }
        }
        sync();
    }

    private int sit(ServerPlayer p) {
        for (int i = 0; i < SEATS; i++) {
            if (seats[i].empty()) {
                seats[i].id = p.getUUID(); seats[i].name = nameOf(p); seats[i].ready = false;
                return i;
            }
        }
        p.displayClientMessage(Component.literal("§cLa table est complète."), true);
        return -1;
    }

    private static boolean takeChip(ServerPlayer p, int chip) {
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.getItem() instanceof ChipItem c && c.value() == CasinoMod.VALUES[chip]) { s.shrink(1); return true; }
        }
        return false;
    }

    /** Rend les jetons exacts d'une mise (ou leur valeur si le joueur est parti). */
    private void refund(Bet b) {
        ServerPlayer p = online(b.id);
        if (p == null) { pay(b.id, b.amount); return; }
        for (int i = 0; i < b.chips.length; i++) {
            int n = b.chips[i];
            while (n > 0) {
                int k = Math.min(64, n);
                ItemStack st = new ItemStack(CasinoMod.CHIPS.get(i).get(), k);
                if (!p.getInventory().add(st)) p.drop(st, false);
                n -= k;
            }
        }
    }

    private void remove(ServerPlayer p, long mask) {
        for (Iterator<Bet> it = bets.iterator(); it.hasNext(); ) {
            Bet b = it.next();
            if (b.id.equals(p.getUUID()) && b.mask == mask) { refund(b); it.remove(); }
        }
    }

    private void refundAll(UUID id) {
        for (Iterator<Bet> it = bets.iterator(); it.hasNext(); ) {
            Bet b = it.next();
            if (b.id.equals(id)) { refund(b); it.remove(); }
        }
    }

    @Override
    public void refundAll() {
        if (phase == RESULTS) { bets.clear(); return; }
        for (Bet b : bets) pay(b.id, b.amount);
        bets.clear();
    }

    // ---------------------------------------------------------------------- jeu

    @Override
    public void serverTick() {
        if (level == null) return;
        switch (phase) {
            case BETTING -> {
                if (bets.isEmpty()) { deadline = 0; break; }
                boolean all = true, any = false;
                for (Seat s : seats) if (!s.empty()) { any = true; all &= s.ready; }
                if (now() >= deadline || (any && all)) spin();
            }
            case SPINNING -> { if (now() >= spinStart + RouletteWheel.SPIN + 15) settle(); }
            case RESULTS -> {
                if (now() >= resultsAt + RESULT_TIME) {
                    bets.clear();
                    for (Seat s : seats) s.ready = false;
                    deadline = 0;
                    phase = BETTING;
                    sync();
                }
            }
        }
        endTick();
    }

    private void spin() {
        var rnd = level.getRandom();
        if (number >= 0) rest = (float) ((rest + RouletteWheel.turn(number)) % (2 * Math.PI));
        number = rnd.nextInt(37);
        spinStart = now();
        phase = SPINNING;
        for (Seat s : seats) {
            ServerPlayer p = s.empty() ? null : online(s.id);
            if (p != null && p.containerMenu instanceof RouletteMenu m && m.pos.equals(worldPosition)) p.closeContainer();
        }
        sync();
    }

    private void settle() {
        Map<UUID, long[]> sum = new HashMap<>();
        for (Iterator<Bet> it = bets.iterator(); it.hasNext(); ) {
            Bet b = it.next();
            long[] s = sum.computeIfAbsent(b.id, k -> new long[2]);
            s[0] += b.amount;
            if (RouletteLayout.covers(b.mask, number)) {
                long win = b.amount * RouletteLayout.multiplier(b.mask);
                pay(b.id, win);
                s[1] += win;
            } else it.remove();
        }
        String col = number == 0 ? "§avert" : RouletteLayout.red(number) ? "§crouge" : "§8noir";
        sum.forEach((id, s) -> {
            ServerPlayer p = online(id);
            if (p == null) return;
            long net = s[1] - s[0];
            p.sendSystemMessage(Component.literal("§6Roulette : §f" + number + " " + col + "§f — "
                    + (s[1] > 0 ? "§avous gagnez " + s[1] + " € (" + (net >= 0 ? "+" : "") + net + " €)" : "§cperdu (" + s[0] + " €)")));
        });
        history.add(0, number);
        while (history.size() > 12) history.remove(history.size() - 1);
        phase = RESULTS;
        resultsAt = now();
        sync();
    }

    // ------------------------------------------------------------------ chaises

    @Override protected int seatCount() { return SEATS; }
    @Override protected UUID seatPlayer(int i) { return seats[i].id; }
    /** La « partie » qui rouvre l'interface, c'est la phase de mise. */
    @Override protected boolean inPlay() { return phase == BETTING; }

    // --------------------------------------------------------------- sauvegarde

    @Override
    protected void writeGame(CompoundTag tag, boolean full) {
        tag.putInt("phase", phase);
        tag.putFloat("rest", rest);
        tag.putInt("number", number);
        tag.putLong("deadline", deadline);
        tag.putLong("spinStart", spinStart);
        tag.putLong("resultsAt", resultsAt);
        tag.putIntArray("history", history.stream().mapToInt(Integer::intValue).toArray());
        ListTag sl = new ListTag();
        for (Seat s : seats) {
            CompoundTag t = new CompoundTag();
            if (s.id != null) t.putUUID("id", s.id);
            t.putString("name", s.name);
            t.putBoolean("ready", s.ready);
            sl.add(t);
        }
        tag.put("seats", sl);
        ListTag bl = new ListTag();
        for (Bet b : bets) {
            CompoundTag t = new CompoundTag();
            t.putUUID("id", b.id);
            t.putLong("mask", b.mask);
            t.putLong("amount", b.amount);
            t.putFloat("x", b.x);
            t.putFloat("y", b.y);
            t.putIntArray("chips", b.chips);
            bl.add(t);
        }
        tag.put("bets", bl);
    }

    @Override
    protected void readGame(CompoundTag tag) {
        phase = tag.getInt("phase");
        rest = tag.getFloat("rest");
        number = tag.contains("number") ? tag.getInt("number") : -1;
        deadline = tag.getLong("deadline");
        spinStart = tag.getLong("spinStart");
        resultsAt = tag.getLong("resultsAt");
        history.clear();
        for (int n : tag.getIntArray("history")) history.add(n);
        ListTag sl = tag.getList("seats", Tag.TAG_COMPOUND);
        for (int i = 0; i < SEATS; i++) {
            Seat s = new Seat();
            if (i < sl.size()) {
                CompoundTag t = sl.getCompound(i);
                s.id = t.hasUUID("id") ? t.getUUID("id") : null;
                s.name = t.getString("name");
                s.ready = t.getBoolean("ready");
            }
            seats[i] = s;
        }
        bets.clear();
        for (Tag e : tag.getList("bets", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) e;
            Bet b = new Bet();
            b.id = t.getUUID("id");
            b.mask = t.getLong("mask");
            b.amount = t.getLong("amount");
            b.x = t.getFloat("x");
            b.y = t.getFloat("y");
            int[] c = t.getIntArray("chips");
            System.arraycopy(c, 0, b.chips, 0, Math.min(c.length, 8));
            bets.add(b);
        }
    }
}
