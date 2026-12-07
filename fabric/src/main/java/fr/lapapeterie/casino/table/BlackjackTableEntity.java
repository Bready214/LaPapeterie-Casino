package fr.lapapeterie.casino.table;

import fr.lapapeterie.casino.CasinoMod;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Blackjack jusqu'à 4 joueurs contre le croupier. Sabot de 6 jeux, le croupier reste sur tous les 17,
 * blackjack payé 3:2, doublement sur les deux premières cartes.
 */
public class BlackjackTableEntity extends TableBlockEntity {
    public static final int SIT = 0, LEAVE = 1, BET = 2, HIT = 3, STAND = 4, DOUBLE = 5;
    public static final int BETTING = 0, PLAYING = 1, DEALER = 2, RESULTS = 3, DEALING = 4;
    public static final long MIN_BET = 1, MAX_BET = 10000;
    private static final int BET_DELAY = 200, TURN_TIME = 600, DEALER_STEP = 18, RESULT_TIME = 120, DEAL_STEP = 12;

    public static final class Seat {
        public UUID id;
        public String name = "";
        public long bet;
        /** Jetons réellement posés, par valeur (pour les afficher sur la table). */
        public int[] chips = new int[8];
        public boolean doubled, done;
        public List<Integer> hand = new ArrayList<>();
        public String result = "";

        public boolean empty() { return id == null; }
        public boolean playing() { return id != null && bet > 0; }
    }

    public final Seat[] seats = new Seat[4];
    public final List<Integer> dealer = new ArrayList<>();
    public int phase = BETTING;
    public int turn = -1;
    /** Heure de jeu à laquelle l'étape en cours se termine (0 = pas de minuterie). */
    public long deadline;
    public boolean dealerHidden = true;
    private List<Integer> shoe = new ArrayList<>();
    /** Cartes restant à distribuer une par une : index de siège, -1 = croupier. */
    private final List<Integer> dealQueue = new ArrayList<>();

    public BlackjackTableEntity(BlockPos pos, BlockState state) {
        super(CasinoMod.BLACKJACK_BE.get(), pos, state);
        for (int i = 0; i < seats.length; i++) seats[i] = new Seat();
    }

    // ------------------------------------------------------------------ règles

    public static int value(List<Integer> hand) {
        int total = 0, aces = 0;
        for (int c : hand) {
            int r = Cards.rank(c);
            if (r == 0) { aces++; total += 11; } else total += Math.min(10, r + 1);
        }
        while (total > 21 && aces-- > 0) total -= 10;
        return total;
    }

    public static boolean blackjack(List<Integer> hand) { return hand.size() == 2 && value(hand) == 21; }

    private int draw() {
        if (shoe.size() < 20) shoe = Cards.shoe(6, level.random);
        return shoe.remove(shoe.size() - 1);
    }

    private int seatOf(UUID id) {
        for (int i = 0; i < seats.length; i++) if (id.equals(seats[i].id)) return i;
        return -1;
    }

    private void say(String msg) {
        for (Seat s : seats) {
            if (s.id != null) {
                ServerPlayer p = online(s.id);
                if (p != null) p.displayClientMessage(Component.literal(msg), true);
            }
        }
    }

    private void sound(net.minecraft.sounds.SoundEvent e) {
        level.playSound(null, worldPosition, e, SoundSource.BLOCKS, 0.6f, 1.2f);
    }

    // ---------------------------------------------------------------- actions

    @Override
    public void open(ServerPlayer p) {
        settleOwed(p);
        sync();
        endTick();
        fr.lapapeterie.casino.forge.NetworkHooks.openScreen(p, new net.minecraft.world.SimpleMenuProvider(
                (id, inv, pl) -> new BlackjackMenu(id, inv, worldPosition), Component.literal("Blackjack")),
                buf -> buf.writeBlockPos(worldPosition));
    }

    /** Mise avec les jetons posés dans les cases du menu (s'ajoute à la mise déjà placée). */
    public void betFromMenu(ServerPlayer p, BlackjackMenu menu) {
        int idx = seatOf(p.getUUID());
        if (idx < 0) {
            action(p, SIT, -1);
            idx = seatOf(p.getUUID());
            if (idx < 0) return;
        }
        if (phase != BETTING) return;
        Seat s = seats[idx];
        long add = menu.staged();
        if (add <= 0) return;
        if (s.bet + add > MAX_BET) { p.displayClientMessage(Component.literal("§cMise maximale : " + MAX_BET + " €"), true); return; }
        for (int i = 0; i < 3; i++) {
            var st = menu.bets.getItem(i);
            if (st.getItem() instanceof fr.lapapeterie.casino.ChipItem c) {
                for (int k = 0; k < CasinoMod.VALUES.length; k++) if (CasinoMod.VALUES[k] == c.value()) s.chips[k] += st.getCount();
            }
        }
        menu.bets.clearContent();
        s.bet += add;
        sound(SoundEvents.ARMOR_EQUIP_GOLD);
        if (deadline == 0) deadline = now() + BET_DELAY;
        else if (allBet()) deadline = Math.min(deadline, now() + 40);
        sync();
    }

    @Override
    public void action(ServerPlayer p, int action, long amount) {
        int idx = seatOf(p.getUUID());
        switch (action) {
            case SIT -> {
                if (idx >= 0) return;
                int want = (int) amount;
                if (want < 0 || want >= seats.length || !seats[want].empty()) {
                    want = -1;
                    for (int i = 0; i < seats.length; i++) if (seats[i].empty()) { want = i; break; }
                }
                if (want < 0) { p.displayClientMessage(Component.literal("§cLa table est complète."), true); return; }
                Seat s = seats[want];
                s.id = p.getUUID(); s.name = nameOf(p); s.bet = 0; s.hand.clear(); s.result = ""; s.done = true;
            }
            case LEAVE -> {
                if (idx < 0) return;
                leave(idx);
            }
            case BET -> {
                if (idx < 0 || phase != BETTING) return;
                Seat s = seats[idx];
                long bet = Math.max(0, Math.min(MAX_BET, amount));
                if (s.bet > 0) { ChipBank.give(p, s.bet); s.bet = 0; s.chips = new int[8]; }
                if (bet >= MIN_BET) {
                    if (!ChipBank.take(p, bet)) { p.displayClientMessage(Component.literal("§cPas assez de jetons."), true); return; }
                    s.bet = bet;
                    sound(SoundEvents.ARMOR_EQUIP_GOLD);
                    if (deadline == 0) deadline = now() + BET_DELAY;
                    else if (allBet()) deadline = Math.min(deadline, now() + 40);
                }
                if (!anyBet()) deadline = 0;
            }
            case HIT, STAND, DOUBLE -> {
                if (phase != PLAYING || idx != turn) return;
                Seat s = seats[idx];
                if (action == DOUBLE) {
                    if (s.hand.size() != 2) return;
                    if (!ChipBank.take(p, s.bet)) { p.displayClientMessage(Component.literal("§cPas assez de jetons pour doubler."), true); return; }
                    s.bet *= 2; s.doubled = true;
                    for (int k = 0; k < s.chips.length; k++) s.chips[k] *= 2;
                    s.hand.add(draw());
                    s.done = true;
                } else if (action == HIT) {
                    s.hand.add(draw());
                    if (value(s.hand) >= 21) s.done = true;
                } else {
                    s.done = true;
                }
                sound(SoundEvents.BOOK_PAGE_TURN);
                if (s.done) nextTurn();
                else deadline = now() + TURN_TIME;
            }
            default -> { return; }
        }
        sync();
    }

    private boolean anyBet() {
        for (Seat s : seats) if (s.playing()) return true;
        return false;
    }

    private boolean allBet() {
        for (Seat s : seats) if (s.id != null && s.bet <= 0) return false;
        return true;
    }

    private void leave(int idx) {
        Seat s = seats[idx];
        if (phase != BETTING && s.playing()) {
            // la main en cours va jusqu'au bout (le joueur « reste ») ; les gains lui seront gardés
            if (!s.name.endsWith("(parti)")) s.name += " (parti)";
            if (!s.done) {
                s.done = true;
                if (turn == idx) nextTurn();
            }
            return;
        }
        if (s.bet > 0) pay(s.id, s.bet);
        seats[idx] = new Seat();
        if (!anyBet()) deadline = 0;
    }

    // ------------------------------------------------------------------- tour

    @Override protected boolean inPlay() { return phase != BETTING; }
    @Override protected int seatCount() { return seats.length; }
    @Override protected java.util.UUID seatPlayer(int i) { return seats[i].empty() ? null : seats[i].id; }

    @Override
    public void serverTick() {
        long t = now();
        // joueurs déconnectés ou partis loin
        for (int i = 0; i < seats.length; i++) {
            Seat s = seats[i];
            if (s.id == null || s.name.endsWith("(parti)")) continue;
            ServerPlayer p = online(s.id);
            if (p == null || p.distanceToSqr(worldPosition.getCenter()) > 24 * 24) { leave(i); sync(); }
        }
        switch (phase) {
            case BETTING -> { if (deadline != 0 && t >= deadline && anyBet()) deal(); }
            case DEALING -> {
                if (t >= deadline) {
                    if (dealQueue.isEmpty()) afterDeal();
                    else {
                        int who = dealQueue.remove(0);
                        if (who < 0) dealer.add(draw()); else seats[who].hand.add(draw());
                        sound(SoundEvents.BOOK_PAGE_TURN);
                        deadline = t + DEAL_STEP;
                        sync();
                    }
                }
            }
            case PLAYING -> { if (t >= deadline) { seats[turn].done = true; nextTurn(); sync(); } }
            case DEALER -> {
                if (t >= deadline) {
                    if (dealerHidden) dealerHidden = false;
                    else if (value(dealer) < 17 && anyLive()) dealer.add(draw());
                    else { results(); return; }
                    sound(SoundEvents.BOOK_PAGE_TURN);
                    deadline = t + DEALER_STEP;
                    sync();
                }
            }
            case RESULTS -> { if (t >= deadline) reset(); }
        }
        endTick();
    }

    private boolean anyLive() {
        for (Seat s : seats) if (s.playing() && value(s.hand) <= 21 && !blackjack(s.hand)) return true;
        return false;
    }

    private void deal() {
        dealer.clear();
        dealerHidden = true;
        for (Seat s : seats) {
            s.hand.clear(); s.result = ""; s.doubled = false;
            s.done = !s.playing();
        }
        dealQueue.clear();
        for (int round = 0; round < 2; round++) {
            for (int i = 0; i < seats.length; i++) if (seats[i].playing()) dealQueue.add(i);
            dealQueue.add(-1);
        }
        phase = DEALING;
        turn = -1;
        deadline = now() + 10;
        sync();
    }

    private void afterDeal() {
        for (Seat s : seats) if (s.playing() && blackjack(s.hand)) s.done = true;
        if (blackjack(dealer)) {
            say("§cLe croupier a un blackjack !");
            for (Seat s : seats) s.done = true;
            phase = DEALER; dealerHidden = false; deadline = now() + DEALER_STEP;
        } else {
            phase = PLAYING;
            turn = -1;
            nextTurn();
        }
        sync();
    }

    private void nextTurn() {
        for (int i = turn + 1; i < seats.length; i++) {
            if (seats[i].playing() && !seats[i].done) {
                turn = i;
                deadline = now() + TURN_TIME;
                ServerPlayer p = online(seats[i].id);
                if (p != null) p.displayClientMessage(Component.literal("§eÀ vous de jouer !"), true);
                return;
            }
        }
        turn = -1;
        phase = DEALER;
        deadline = now() + DEALER_STEP;
    }

    private void results() {
        int d = value(dealer);
        boolean dbj = blackjack(dealer);
        for (Seat s : seats) {
            if (!s.playing()) continue;
            int v = value(s.hand);
            long win;
            if (v > 21) { win = 0; s.result = "Perdu"; }
            else if (blackjack(s.hand) && !dbj) { win = s.bet + s.bet * 3 / 2; s.result = "Blackjack !"; }
            else if (dbj && !blackjack(s.hand)) { win = 0; s.result = "Perdu"; }
            else if (d > 21 || v > d) { win = s.bet * 2; s.result = "Gagné"; }
            else if (v == d) { win = s.bet; s.result = "Égalité"; }
            else { win = 0; s.result = "Perdu"; }
            pay(s.id, win);
            s.result += win > 0 ? " (+" + win + " €)" : " (-" + s.bet + " €)";
        }
        sound(SoundEvents.EXPERIENCE_ORB_PICKUP);
        phase = RESULTS;
        deadline = now() + RESULT_TIME;
        sync();
        endTick();
    }

    private void reset() {
        for (int i = 0; i < seats.length; i++) {
            Seat s = seats[i];
            if (s.name.endsWith("(parti)")) { seats[i] = new Seat(); continue; }
            s.bet = 0; s.chips = new int[8]; s.doubled = false; s.done = true;
        }
        phase = BETTING;
        turn = -1;
        deadline = 0;
        sync();
    }

    @Override
    public void refundAll() {
        for (Seat s : seats) {
            if (s.id != null && s.bet > 0 && phase != RESULTS) pay(s.id, s.bet);
        }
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
        tag.putInt("turn", turn);
        tag.putLong("deadline", deadline);
        tag.putBoolean("hidden", dealerHidden);
        List<Integer> shown = dealer;
        if (!full && dealerHidden && dealer.size() > 1) {
            shown = new ArrayList<>(dealer);
            shown.set(1, -1);
        }
        tag.put("dealer", new IntArrayTag(shown));
        ListTag l = new ListTag();
        for (Seat s : seats) {
            CompoundTag c = new CompoundTag();
            if (s.id != null) c.putUUID("id", s.id);
            c.putString("name", s.name);
            c.putLong("bet", s.bet);
            c.putIntArray("chips", s.chips);
            c.putBoolean("dbl", s.doubled);
            c.putBoolean("done", s.done);
            c.put("hand", new IntArrayTag(s.hand));
            c.putString("res", s.result);
            l.add(c);
        }
        tag.put("seats", l);
        if (full) {
            tag.put("shoe", new IntArrayTag(shoe));
            tag.put("queue", new IntArrayTag(dealQueue));
        }
    }

    @Override
    protected void readGame(CompoundTag tag) {
        phase = tag.getInt("phase");
        turn = tag.getInt("turn");
        deadline = tag.getLong("deadline");
        dealerHidden = tag.getBoolean("hidden");
        dealer.clear();
        for (int c : tag.getIntArray("dealer")) dealer.add(c);
        ListTag l = tag.getList("seats", Tag.TAG_COMPOUND);
        for (int i = 0; i < seats.length; i++) {
            Seat s = new Seat();
            if (i < l.size()) {
                CompoundTag c = l.getCompound(i);
                s.id = c.hasUUID("id") ? c.getUUID("id") : null;
                s.name = c.getString("name");
                s.bet = c.getLong("bet");
                int[] ch = c.getIntArray("chips");
                if (ch.length == 8) s.chips = ch;
                s.doubled = c.getBoolean("dbl");
                s.done = c.getBoolean("done");
                for (int k : c.getIntArray("hand")) s.hand.add(k);
                s.result = c.getString("res");
            }
            seats[i] = s;
        }
        dealQueue.clear();
        for (int c : tag.getIntArray("queue")) dealQueue.add(c);
        if (tag.contains("shoe")) {
            shoe = new ArrayList<>();
            for (int c : tag.getIntArray("shoe")) shoe.add(c);
        }
    }
}
