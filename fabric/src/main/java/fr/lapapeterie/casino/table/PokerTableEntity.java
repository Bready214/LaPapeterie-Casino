package fr.lapapeterie.casino.table;

import fr.lapapeterie.casino.CasinoMod;
import fr.lapapeterie.casino.Network;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Texas Hold'em no-limit, de 2 à 6 joueurs, joueur contre joueur : pas de croupier, la table
 * ne prélève rien. Les joueurs s'assoient avec une cave (en jetons), le tapis reste sur la table
 * jusqu'à ce qu'ils se lèvent.
 */
public class PokerTableEntity extends TableBlockEntity {
    public static final int SIT = 0, LEAVE = 1, FOLD = 2, CALL = 3, RAISE = 4, ALLIN = 5, REBUY = 6, BLINDS = 7;
    public static final int WAIT = 0, PREFLOP = 1, FLOP = 2, TURN = 3, RIVER = 4, SHOWDOWN = 5;
    public static final long[][] BLIND_LEVELS = {{1, 2}, {5, 10}, {25, 50}, {50, 100}, {250, 500}, {500, 1000}};
    private static final int TURN_TIME = 600, START_DELAY = 100, SHOWDOWN_TIME = 180, RUNOUT_STEP = 30;

    public static final class Seat {
        public UUID id;
        public String name = "";
        public long stack, bet, committed;
        public boolean inHand, folded, allIn, needAct, away, shown;
        public int[] hole = {-1, -1};
        public String last = "";

        public boolean empty() { return id == null; }
        public boolean alive() { return inHand && !folded; }
        public boolean canAct() { return inHand && !folded && !allIn; }
    }

    public final Seat[] seats = new Seat[6];
    public final List<Integer> board = new ArrayList<>();
    public int phase = WAIT, button = -1, toAct = -1, blindLevel = 1, handId;
    public long currentBet, minRaise, deadline;
    public String message = "";
    private List<Integer> deck = new ArrayList<>();

    public PokerTableEntity(BlockPos pos, BlockState state) {
        super(CasinoMod.POKER_BE.get(), pos, state);
        for (int i = 0; i < seats.length; i++) seats[i] = new Seat();
    }

    public long sb() { return BLIND_LEVELS[blindLevel][0]; }
    public long bb() { return BLIND_LEVELS[blindLevel][1]; }
    public long minBuyIn() { return bb() * 20; }
    public long maxBuyIn() { return bb() * 200; }

    public long pot() {
        long p = 0;
        for (Seat s : seats) p += s.committed;
        return p;
    }

    private int seatOf(UUID id) {
        for (int i = 0; i < seats.length; i++) if (id.equals(seats[i].id)) return i;
        return -1;
    }

    private void sound(SoundEvent e) {
        level.playSound(null, worldPosition, e, SoundSource.BLOCKS, 0.6f, 1.1f);
    }

    private void tell(ServerPlayer p, String msg) { p.displayClientMessage(Component.literal(msg), true); }

    // ---------------------------------------------------------------- actions

    @Override
    public void open(ServerPlayer p) {
        settleOwed(p);
        sync();
        endTick();
        fr.lapapeterie.casino.forge.NetworkHooks.openScreen(p, new net.minecraft.world.SimpleMenuProvider(
                (id, inv, pl) -> new PokerMenu(id, inv, worldPosition), Component.literal("Poker")),
                buf -> buf.writeBlockPos(worldPosition));
        sendPrivate(p);
    }

    /** S'asseoir ou recaver avec les jetons posés dans les cases du menu. */
    public void buyInFromMenu(ServerPlayer p, PokerMenu menu) {
        long amount = menu.staged();
        if (amount <= 0) return;
        int idx = seatOf(p.getUUID());
        long room = idx < 0 ? maxBuyIn() : maxBuyIn() - seats[idx].stack;
        if (idx < 0 && amount < minBuyIn()) { tell(p, "§cCave minimale : " + minBuyIn() + " €"); return; }
        if (amount > room) { tell(p, "§cCave maximale : " + maxBuyIn() + " € de tapis"); return; }
        if (idx >= 0 && seats[idx].inHand && phase != WAIT && phase != SHOWDOWN) { tell(p, "§cAttendez la fin de la main."); return; }
        if (idx < 0) {
            int want = -1;
            for (int i = 0; i < seats.length; i++) if (seats[i].empty()) { want = i; break; }
            if (want < 0) { tell(p, "§cLa table est complète."); return; }
            Seat s = new Seat();
            s.id = p.getUUID(); s.name = nameOf(p); s.stack = amount;
            seats[want] = s;
        } else seats[idx].stack += amount;
        menu.bets.clearContent();
        sound(SoundEvents.ARMOR_EQUIP_GOLD);
        sendPrivate(p);
        sync();
    }

    @Override
    public void action(ServerPlayer p, int action, long amount) {
        int idx = seatOf(p.getUUID());
        switch (action) {
            case SIT, REBUY -> {
                if (action == SIT && idx >= 0) return;
                if (action == REBUY && (idx < 0 || seats[idx].inHand && phase != WAIT && phase != SHOWDOWN)) return;
                long buy = Math.max(minBuyIn(), Math.min(maxBuyIn(), amount));
                if (action == REBUY) buy = Math.min(buy, maxBuyIn() - seats[idx].stack);
                if (buy <= 0) return;
                if (!ChipBank.take(p, buy)) { tell(p, "§cIl faut " + buy + " € de jetons pour s'asseoir."); return; }
                if (action == SIT) {
                    int want = -1;
                    for (int i = 0; i < seats.length; i++) if (seats[i].empty()) { want = i; break; }
                    if (want < 0) { ChipBank.give(p, buy); tell(p, "§cLa table est complète."); return; }
                    Seat s = new Seat();
                    s.id = p.getUUID(); s.name = nameOf(p); s.stack = buy;
                    seats[want] = s;
                    sendPrivate(p);
                } else {
                    seats[idx].stack += buy;
                }
                sound(SoundEvents.ARMOR_EQUIP_GOLD);
            }
            case LEAVE -> {
                if (idx < 0) return;
                leave(idx);
            }
            case BLINDS -> {
                if (!isOwner(p) || (phase != WAIT && phase != SHOWDOWN)) return;
                blindLevel = (int) Math.max(0, Math.min(BLIND_LEVELS.length - 1, amount));
                message = "Blinds : " + sb() + " / " + bb() + " €";
            }
            case FOLD, CALL, RAISE, ALLIN -> {
                if (idx < 0 || idx != toAct || phase < PREFLOP || phase > RIVER) return;
                if (!play(idx, action, amount)) return;
                progress();
            }
            default -> { return; }
        }
        sync();
    }

    /** Applique un coup. Faux si le coup est refusé. */
    private boolean play(int idx, int action, long amount) {
        Seat s = seats[idx];
        long toCall = currentBet - s.bet;
        switch (action) {
            case FOLD -> { s.folded = true; s.last = "Se couche"; }
            case CALL -> {
                long put = Math.min(toCall, s.stack);
                put(s, put);
                s.last = toCall <= 0 ? "Parole" : (s.allIn ? "Tapis" : "Suit " + s.bet);
            }
            case RAISE, ALLIN -> {
                long target = action == ALLIN ? s.bet + s.stack : amount;
                target = Math.min(target, s.bet + s.stack);
                if (target <= currentBet) return play(idx, CALL, 0);
                boolean allin = target == s.bet + s.stack;
                if (!allin && target - currentBet < minRaise) return false;
                put(s, target - s.bet);
                if (target - currentBet >= minRaise) minRaise = target - currentBet;
                currentBet = target;
                for (Seat o : seats) if (o != s && o.canAct()) o.needAct = true;
                s.last = s.allIn ? "Tapis " + target : "Relance à " + target;
            }
            default -> { return false; }
        }
        s.needAct = false;
        sound(action == FOLD ? SoundEvents.BOOK_PAGE_TURN : SoundEvents.ARMOR_EQUIP_GOLD);
        return true;
    }

    private void put(Seat s, long amount) {
        amount = Math.min(amount, s.stack);
        s.stack -= amount;
        s.bet += amount;
        s.committed += amount;
        if (s.stack == 0) s.allIn = true;
    }

    private void leave(int idx) {
        Seat s = seats[idx];
        if (s.inHand && phase >= PREFLOP && phase <= RIVER) {
            s.away = true;
            if (!s.folded) {
                s.folded = true;
                s.needAct = false;
                s.last = "Parti";
                if (toAct == idx) progress();
                else if (aliveCount() == 1) progress();
            }
            return;
        }
        pay(s.id, s.stack);
        seats[idx] = new Seat();
    }

    private int aliveCount() {
        int n = 0;
        for (Seat s : seats) if (s.alive()) n++;
        return n;
    }

    // ------------------------------------------------------------- déroulé

    private int next(int from, java.util.function.Predicate<Seat> ok) {
        for (int k = 1; k <= seats.length; k++) {
            int i = Math.floorMod(from + k, seats.length);
            if (ok.test(seats[i])) return i;
        }
        return -1;
    }

    private int ready() {
        int n = 0;
        for (Seat s : seats) if (s.id != null && !s.away && s.stack > 0) n++;
        return n;
    }

    private void startHand() {
        for (int i = 0; i < seats.length; i++) {
            Seat s = seats[i];
            if (s.away) { pay(s.id, s.stack); seats[i] = new Seat(); }
        }
        board.clear();
        for (Seat s : seats) {
            s.bet = 0; s.committed = 0; s.folded = false; s.allIn = false; s.needAct = false; s.shown = false;
            s.hole = new int[]{-1, -1}; s.last = "";
            s.inHand = s.id != null && s.stack > 0;
        }
        if (ready() < 2) { phase = WAIT; toAct = -1; deadline = 0; message = "En attente de joueurs…"; return; }
        handId++;
        deck = Cards.shoe(1, level.random);
        button = next(button, Seat::alive);
        int count = aliveCount();
        int sbSeat = count == 2 ? button : next(button, Seat::alive);
        int bbSeat = next(sbSeat, Seat::alive);
        put(seats[sbSeat], sb()); seats[sbSeat].last = "Petite blind";
        put(seats[bbSeat], bb()); seats[bbSeat].last = "Grosse blind";
        currentBet = bb();
        minRaise = bb();
        for (int round = 0; round < 2; round++) {
            for (int k = 1; k <= seats.length; k++) {
                Seat s = seats[Math.floorMod(button + k, seats.length)];
                if (s.inHand) s.hole[round] = deck.remove(deck.size() - 1);
            }
        }
        for (Seat s : seats) s.needAct = s.canAct();
        phase = PREFLOP;
        message = "Nouvelle main — blinds " + sb() + " / " + bb() + " €";
        toAct = bbSeat;
        for (Seat s : seats) {
            if (s.id != null) {
                ServerPlayer p = online(s.id);
                if (p != null) sendPrivate(p);
            }
        }
        sound(SoundEvents.BOOK_PAGE_TURN);
        progress();
    }

    /** Passe au joueur suivant, à la rue suivante ou à l'abattage. */
    private void progress() {
        if (aliveCount() <= 1) { showdown(); return; }
        int n = next(toAct, s -> s.canAct() && (s.needAct || s.bet < currentBet));
        if (n >= 0) {
            toAct = n;
            deadline = now() + TURN_TIME;
            ServerPlayer p = online(seats[n].id);
            if (p != null) tell(p, "§eÀ vous de parler !");
            return;
        }
        // tour d'enchères terminé
        for (Seat s : seats) s.bet = 0;
        currentBet = 0;
        minRaise = bb();
        if (phase == RIVER) { showdown(); return; }
        nextStreet();
        int canAct = 0;
        for (Seat s : seats) if (s.canAct()) canAct++;
        if (canAct < 2) {
            // plus personne ne peut miser : on retourne les cartes une à une
            toAct = -1;
            deadline = now() + RUNOUT_STEP;
            return;
        }
        for (Seat s : seats) { s.needAct = s.canAct(); if (s.alive() && !s.allIn) s.last = ""; }
        toAct = button;
        progress();
    }

    private void nextStreet() {
        deck.remove(deck.size() - 1); // carte brûlée
        int n = phase == PREFLOP ? 3 : 1;
        for (int i = 0; i < n; i++) board.add(deck.remove(deck.size() - 1));
        phase++;
        sound(SoundEvents.BOOK_PAGE_TURN);
    }

    private void showdown() {
        toAct = -1;
        List<Seat> alive = new ArrayList<>();
        for (Seat s : seats) if (s.alive()) alive.add(s);
        StringBuilder msg = new StringBuilder();
        if (alive.size() == 1) {
            Seat w = alive.get(0);
            long pot = 0;
            for (Seat s : seats) {
                long part = Math.min(s.committed, w.committed);
                pot += part;
                s.stack += s.committed - part; // mise non suivie rendue
            }
            w.stack += pot;
            msg.append(w.name).append(" remporte ").append(pot).append(" €");
        } else {
            while (board.size() < 5) { deck.remove(deck.size() - 1); board.add(deck.remove(deck.size() - 1)); }
            long[] score = new long[seats.length];
            for (int i = 0; i < seats.length; i++) {
                Seat s = seats[i];
                if (!s.alive()) continue;
                s.shown = true;
                List<Integer> seven = new ArrayList<>(board);
                seven.add(s.hole[0]); seven.add(s.hole[1]);
                score[i] = PokerHands.best(seven);
            }
            // pots annexes : un niveau par montant engagé différent
            List<Long> levels = new ArrayList<>();
            for (Seat s : seats) if (s.committed > 0 && !levels.contains(s.committed)) levels.add(s.committed);
            levels.sort(Long::compare);
            long prev = 0;
            for (long lv : levels) {
                long amount = 0;
                for (Seat s : seats) amount += Math.max(0, Math.min(s.committed, lv) - prev);
                long bestScore = -1;
                for (int i = 0; i < seats.length; i++) {
                    if (seats[i].alive() && seats[i].committed >= lv) bestScore = Math.max(bestScore, score[i]);
                }
                List<Integer> winners = new ArrayList<>();
                for (int k = 1; k <= seats.length; k++) {
                    int i = Math.floorMod(button + k, seats.length);
                    if (seats[i].alive() && seats[i].committed >= lv && score[i] == bestScore) winners.add(i);
                }
                if (winners.isEmpty()) {
                    // personne d'éligible (tous couchés à ce niveau) : rendu à ceux qui ont mis
                    for (Seat s : seats) s.stack += Math.max(0, Math.min(s.committed, lv) - prev);
                } else {
                    long share = amount / winners.size(), rest = amount % winners.size();
                    for (int w : winners) {
                        seats[w].stack += share + (rest-- > 0 ? 1 : 0);
                    }
                    if (msg.length() > 0) msg.append(" · ");
                    for (int j = 0; j < winners.size(); j++) {
                        if (j > 0) msg.append(" & ");
                        msg.append(seats[winners.get(j)].name);
                    }
                    msg.append(" gagne ").append(amount).append(" € (").append(PokerHands.name(bestScore)).append(")");
                }
                prev = lv;
            }
        }
        for (Seat s : seats) { s.bet = 0; }
        message = msg.toString();
        phase = SHOWDOWN;
        deadline = now() + SHOWDOWN_TIME;
        sound(SoundEvents.EXPERIENCE_ORB_PICKUP);
    }

    @Override protected boolean inPlay() { return phase != WAIT && phase != SHOWDOWN; }
    @Override protected int seatCount() { return seats.length; }
    @Override protected java.util.UUID seatPlayer(int i) { return seats[i] == null ? null : seats[i].id; }

    @Override
    public void serverTick() {
        long t = now();
        for (int i = 0; i < seats.length; i++) {
            Seat s = seats[i];
            if (s.id == null || s.away) continue;
            ServerPlayer p = online(s.id);
            if (p == null || p.distanceToSqr(worldPosition.getCenter()) > 24 * 24) { leave(i); sync(); }
        }
        switch (phase) {
            case WAIT -> {
                if (ready() >= 2) {
                    if (deadline == 0) { deadline = t + START_DELAY; message = "La main commence…"; sync(); }
                    else if (t >= deadline) { startHand(); sync(); }
                } else if (deadline != 0) { deadline = 0; message = "En attente de joueurs…"; sync(); }
            }
            case PREFLOP, FLOP, TURN, RIVER -> {
                if (t >= deadline) {
                    if (toAct >= 0) {
                        Seat s = seats[toAct];
                        play(toAct, s.bet >= currentBet ? CALL : FOLD, 0);
                        progress();
                    } else if (phase == RIVER) {
                        showdown();
                    } else {
                        nextStreet();
                        deadline = t + RUNOUT_STEP;
                    }
                    sync();
                }
            }
            case SHOWDOWN -> {
                if (t >= deadline) {
                    phase = WAIT;
                    deadline = 0;
                    startHand();
                    if (phase == WAIT) deadline = 0;
                    sync();
                }
            }
        }
        endTick();
    }

    @Override
    protected void sendPrivate(ServerPlayer p) {
        int i = seatOf(p.getUUID());
        int[] hole = i >= 0 ? seats[i].hole : new int[]{-1, -1};
        Network.sendHole(p, worldPosition, handId, hole[0], hole[1]);
    }

    @Override
    public void refundAll() {
        for (Seat s : seats) if (s.id != null) pay(s.id, s.stack + s.committed - (phase == SHOWDOWN ? s.committed : 0));
        owed.forEach((id, v) -> {
            ServerPlayer p = online(id);
            if (p != null) ChipBank.give(p, v);
        });
        owed.clear();
    }

    // ------------------------------------------------------------ sauvegarde

    @Override
    protected void writeGame(CompoundTag tag, boolean full) {
        tag.putInt("phase", phase);
        tag.putInt("button", button);
        tag.putInt("toAct", toAct);
        tag.putInt("blinds", blindLevel);
        tag.putInt("hand", handId);
        tag.putLong("cur", currentBet);
        tag.putLong("minr", minRaise);
        tag.putLong("deadline", deadline);
        tag.putString("msg", message);
        tag.put("board", new IntArrayTag(board));
        ListTag l = new ListTag();
        for (Seat s : seats) {
            CompoundTag c = new CompoundTag();
            if (s.id != null) c.putUUID("id", s.id);
            c.putString("name", s.name);
            c.putLong("stack", s.stack);
            c.putLong("bet", s.bet);
            c.putLong("com", s.committed);
            c.putBoolean("in", s.inHand);
            c.putBoolean("fold", s.folded);
            c.putBoolean("allin", s.allIn);
            c.putBoolean("need", s.needAct);
            c.putBoolean("away", s.away);
            c.putBoolean("shown", s.shown);
            c.putString("last", s.last);
            boolean visible = full || s.shown;
            c.putIntArray("hole", visible ? s.hole : new int[]{s.hole[0] < 0 ? -1 : -2, s.hole[1] < 0 ? -1 : -2});
            l.add(c);
        }
        tag.put("seats", l);
        if (full) tag.put("deck", new IntArrayTag(deck));
    }

    @Override
    protected void readGame(CompoundTag tag) {
        phase = tag.getInt("phase");
        button = tag.getInt("button");
        toAct = tag.getInt("toAct");
        blindLevel = Math.max(0, Math.min(BLIND_LEVELS.length - 1, tag.getInt("blinds")));
        handId = tag.getInt("hand");
        currentBet = tag.getLong("cur");
        minRaise = tag.getLong("minr");
        deadline = tag.getLong("deadline");
        message = tag.getString("msg");
        board.clear();
        for (int c : tag.getIntArray("board")) board.add(c);
        ListTag l = tag.getList("seats", Tag.TAG_COMPOUND);
        for (int i = 0; i < seats.length; i++) {
            Seat s = new Seat();
            if (i < l.size()) {
                CompoundTag c = l.getCompound(i);
                s.id = c.hasUUID("id") ? c.getUUID("id") : null;
                s.name = c.getString("name");
                s.stack = c.getLong("stack");
                s.bet = c.getLong("bet");
                s.committed = c.getLong("com");
                s.inHand = c.getBoolean("in");
                s.folded = c.getBoolean("fold");
                s.allIn = c.getBoolean("allin");
                s.needAct = c.getBoolean("need");
                s.away = c.getBoolean("away");
                s.shown = c.getBoolean("shown");
                s.last = c.getString("last");
                int[] h = c.getIntArray("hole");
                if (h.length == 2) s.hole = h;
            }
            seats[i] = s;
        }
        if (tag.contains("deck")) {
            deck = new ArrayList<>();
            for (int c : tag.getIntArray("deck")) deck.add(c);
        }
    }
}
