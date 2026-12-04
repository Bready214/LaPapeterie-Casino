package fr.lapapeterie.casino.client;

import fr.lapapeterie.casino.CasinoMod;
import fr.lapapeterie.casino.Network;
import fr.lapapeterie.casino.table.BigTableBlock;
import fr.lapapeterie.casino.table.PokerHands;
import fr.lapapeterie.casino.table.PokerMenu;
import fr.lapapeterie.casino.table.PokerTableEntity;
import fr.lapapeterie.casino.table.PokerTableEntity.Seat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

import static fr.lapapeterie.casino.table.PokerTableEntity.*;

/**
 * Interface de la grande table de poker, reprise de MineVegas : fenêtre de cave (cases à jetons + liste
 * des joueurs), puis panneau latéral pendant la partie, bandeau de résultat et caméra tournée vers la table.
 */
public class PokerTableScreen extends AbstractContainerScreen<PokerMenu> {
    private static final ResourceLocation BET_TEX = new ResourceLocation("roulettecasino", "textures/gui/poker.png");
    private static final ResourceLocation PANEL_TEX = new ResourceLocation("roulettecasino", "textures/gui/poker_panel.png");
    private static final int GOLD = 0xFFFFAA00, YELLOW = 0xFFFFFF55, WHITE = 0xFFFFFFFF, GREEN = 0xFF55FF55, RED = 0xFFFF5555, PALE = 0xFFC8D8C8;
    private static final int PW = 160, PH = 196;

    private Button buy, seat, blinds, fold, call, raise, minus, plus, allin, rebuy, leave;
    private boolean panelMode, wantBuy;
    private int px, py;
    private long raiseTo;
    private int lastHand = -1;
    private boolean aimed;
    private long aimStart = -1;
    private float yaw0, pitch0, yaw1, pitch1;

    public PokerTableScreen(PokerMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 366;
        imageHeight = 266;
    }

    private PokerTableEntity table() {
        var l = Minecraft.getInstance().level;
        return l != null && l.getBlockEntity(menu.pos) instanceof PokerTableEntity t ? t : null;
    }

    private int mySeat(PokerTableEntity t) {
        var me = Minecraft.getInstance().player.getUUID();
        for (int i = 0; i < t.seats.length; i++) if (me.equals(t.seats[i].id)) return i;
        return -1;
    }

    private void send(int action, long amount) {
        Network.CHANNEL.sendToServer(new Network.TableAction(menu.pos, action, amount));
    }

    private static Button btn(String key, int x, int y, int w, Button.OnPress p, String tip) {
        Button.Builder b = Button.builder(Component.literal(key), p).bounds(x, y, w, 16);
        if (tip != null) b.tooltip(Tooltip.create(Component.literal(tip)));
        return b.build(CasinoButton::new);
    }

    @Override
    protected void init() {
        super.init();
        leftPos -= RW / 2 + 3;
        px = width - PW - 8;
        py = (height - PH) / 2;
        buy = addRenderableWidget(new Tile(leftPos + 241, topPos + 163, 115, 44, Component.literal("S'ASSEOIR"), b ->
                { Minecraft.getInstance().gameMode.handleInventoryButtonClick(menu.containerId, PokerMenu.B_BUY); wantBuy = false; }));
        seat = addRenderableWidget(new Tile(leftPos + 241, topPos + 209, 115, 44, Component.literal("SE LEVER"), b -> {
            PokerTableEntity t = table();
            if (t != null && mySeat(t) >= 0) { send(LEAVE, 0); wantBuy = false; }
            else if (t != null && mySeat(t) >= 0) wantBuy = false;
        }));
        blinds = addRenderableWidget(btn("Blinds", leftPos + 74, topPos + 140, 80, b -> {
            PokerTableEntity t = table();
            if (t != null) send(BLINDS, (t.blindLevel + 1) % BLIND_LEVELS.length);
        }, "Changer les blinds (propriétaire de la table, entre deux mains)"));
        fold = addRenderableWidget(btn("SE COUCHER", px + 8, py + 173, 52, b -> send(FOLD, 0), "Abandonner la main (F ou 1)"));
        call = addRenderableWidget(btn("SUIVRE", px + 62, py + 173, 44, b -> send(CALL, 0), "Suivre la mise (S ou 2)"));
        raise = addRenderableWidget(btn("RELANCER", px + 108, py + 173, 44, b -> send(RAISE, raiseTo), "Relancer au montant choisi (R ou 3)"));
        minus = addRenderableWidget(btn("-", px + 8, py + PH + 4, 16, b -> step(-1), null));
        plus = addRenderableWidget(btn("+", px + 90, py + PH + 4, 16, b -> step(1), null));
        allin = addRenderableWidget(btn("TAPIS", px + 108, py + PH + 4, 44, b -> send(ALLIN, 0), "Tout miser"));
        rebuy = addRenderableWidget(btn("Recaver", px + 8, py + PH + 22, 70, b -> wantBuy = true, null));
        leave = addRenderableWidget(btn("Se lever", px + 82, py + PH + 22, 70, b -> send(LEAVE, 0), null));
        refresh();
    }

    private long minRaiseTo(PokerTableEntity t) { return t.currentBet + Math.max(t.minRaise, t.bb()); }

    private void step(int dir) {
        PokerTableEntity t = table();
        if (t == null) return;
        long st = Math.max(1, t.bb());
        if (Screen_hasShift()) st *= 10;
        raiseTo = Math.max(minRaiseTo(t), raiseTo + dir * st);
        int me = mySeat(t);
        if (me >= 0) raiseTo = Math.min(raiseTo, t.seats[me].bet + t.seats[me].stack);
    }

    private static boolean Screen_hasShift() { return net.minecraft.client.gui.screens.Screen.hasShiftDown(); }

    private void refresh() {
        PokerTableEntity t = table();
        if (t == null || buy == null) return;
        int me = mySeat(t);
        boolean between = t.phase == WAIT || t.phase == SHOWDOWN;
        panelMode = me >= 0 && !wantBuy;
        menu.slotsShown = !panelMode;
        buy.visible = seat.visible = blinds.visible = !panelMode;
        buy.setMessage(Component.literal(me >= 0 ? "RECAVER" : "S'ASSEOIR"));
        buy.active = menu.staged() > 0;
        seat.setMessage(Component.literal(me >= 0 ? "SE LEVER" : "—"));
        seat.active = me >= 0;
        blinds.setMessage(Component.literal("Blinds " + t.sb() + "/" + t.bb()));
        blinds.active = between;
        boolean turn = me >= 0 && t.toAct == me && t.phase >= PREFLOP && t.phase <= RIVER;
        fold.visible = call.visible = raise.visible = minus.visible = plus.visible = allin.visible = rebuy.visible = leave.visible = panelMode;
        fold.active = call.active = allin.active = turn;
        raise.active = minus.active = plus.active = turn && t.seats[me].stack > t.currentBet - t.seats[me].bet;
        rebuy.active = between;
        if (me >= 0) {
            long toCall = t.currentBet - t.seats[me].bet;
            call.setMessage(Component.literal(toCall <= 0 ? "PAROLE" : "SUIVRE"));
            if (t.handId != lastHand || raiseTo < minRaiseTo(t)) {
                lastHand = t.handId;
                raiseTo = Math.min(minRaiseTo(t), t.seats[me].bet + t.seats[me].stack);
            }
        }
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        refresh();
        PokerTableEntity t = table();
        if (t == null) return;
        boolean inHand = t.phase >= PREFLOP && t.phase <= RIVER;
        if (inHand && panelMode && !aimed) startAim(t);
        if (!inHand && t.phase != SHOWDOWN) aimed = false;
    }

    private void startAim(PokerTableEntity t) {
        aimed = true;
        if (!(t.getBlockState().getBlock() instanceof BigTableBlock b)) return;
        var p = Minecraft.getInstance().player;
        Direction f = t.getBlockState().getValue(BigTableBlock.FACING);
        Vec3 c1 = Vec3.atLowerCornerOf(b.cell(t.getBlockPos(), f, b.kind.width / 2 - 1, b.kind.depth / 2 - 1)), c2 = Vec3.atLowerCornerOf(b.cell(t.getBlockPos(), f, b.kind.width / 2, b.kind.depth / 2));
        Vec3 target = c1.add(c2).scale(0.5).add(0.5, 0.85, 0.5);
        Vec3 d = target.subtract(p.getEyePosition());
        yaw0 = p.getYRot();
        pitch0 = p.getXRot();
        yaw1 = yaw0 + Mth.wrapDegrees((float) (Mth.atan2(d.z, d.x) * 180 / Math.PI) - 90 - yaw0);
        pitch1 = (float) (-(Mth.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * 180 / Math.PI));
        aimStart = System.currentTimeMillis();
    }

    private void stepAim() {
        if (aimStart < 0) return;
        float k = Math.min(1, (System.currentTimeMillis() - aimStart) / 600f);
        float e = k * k * (3 - 2 * k);
        var p = Minecraft.getInstance().player;
        p.setYRot(yaw0 + (yaw1 - yaw0) * e);
        p.setXRot(pitch0 + (pitch1 - pitch0) * e);
        p.yRotO = p.getYRot();
        p.xRotO = p.getXRot();
        if (k >= 1) aimStart = -1;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (panelMode) {
            if ((key == GLFW.GLFW_KEY_F || key == GLFW.GLFW_KEY_1) && fold.active) { send(FOLD, 0); return true; }
            if ((key == GLFW.GLFW_KEY_S || key == GLFW.GLFW_KEY_2) && call.active) { send(CALL, 0); return true; }
            if ((key == GLFW.GLFW_KEY_R || key == GLFW.GLFW_KEY_3) && raise.active) { send(RAISE, raiseTo); return true; }
        }
        return super.keyPressed(key, scan, mods);
    }

    // ------------------------------------------------------------------ rendu

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        stepAim();
        if (!panelMode) renderBackground(g);
        super.render(g, mx, my, pt);
        if (!panelMode) renderTooltip(g, mx, my);
    }

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        PokerTableEntity t = table();
        if (t == null) return;
        if (mySeat(t) < 0 && panelMode) { panelMode = false; menu.slotsShown = true; refresh(); }
        if (panelMode) panel(g, t);
        else buyWindow(g, t);
        banner(g, t);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mx, int my) {}

    private static final int RW = 160, RH = 222;
    private static final String[] RANKS = {"Quinte flush royale", "Quinte flush", "Carré", "Full", "Couleur",
            "Quinte", "Brelan", "Deux paires", "Paire", "Carte haute"};
    /** Exemple de main pour chaque combinaison (cartes 0..51 : couleur*13 + rang, 0 = As). */
    private static final int[][] HANDS = {
            {13, 25, 24, 23, 22}, {8, 7, 6, 5, 4}, {12, 25, 38, 51, 28}, {11, 24, 50, 32, 6}, {26, 36, 33, 29, 27},
            {48, 34, 7, 19, 44}, {7, 20, 33, 51, 2}, {23, 49, 3, 29, 13}, {9, 35, 25, 45, 1}, {0, 36, 46, 17, 28}};
    /** Nombre de cartes qui forment la combinaison ; les suivantes sont assombries. */
    private static final int[] KEY = {5, 5, 4, 5, 5, 5, 3, 4, 2, 1};

    /** Tableau des combinaisons, de la plus forte à la plus faible, illustré par de vraies cartes. */
    private void ranks(GuiGraphics g, int x, int y) {
        g.fill(x, y, x + RW, y + RH, 0xFF8B7748);
        g.fill(x + 1, y + 1, x + RW - 1, y + RH - 1, 0xFF20483B);
        g.fill(x + 3, y + 3, x + RW - 3, y + RH - 3, 0xFF1C4331);
        centered(g, Component.literal("Combinaisons"), x + RW / 2, y + 8, GOLD);
        g.fill(x + 10, y + 19, x + RW - 10, y + 20, 0xFF8B7748);
        int yy = y + 24;
        for (int i = 0; i < RANKS.length; i++) {
            g.pose().pushPose();
            g.pose().translate(x + 7, yy + 6, 0);
            g.pose().scale(0.75f, 0.75f, 1);
            g.drawString(font, (i + 1) + ". " + RANKS[i], 0, 0, PALE, false);
            g.pose().popPose();
            for (int k = 0; k < 5; k++) {
                int cx = x + RW - 7 - (5 - k) * 13;
                g.pose().pushPose();
                g.pose().translate(cx, yy, 0);
                g.pose().scale(0.5f, 0.5f, 1);
                card(g, HANDS[i][k], 0, 0);
                g.pose().popPose();
                if (k >= KEY[i]) g.fill(cx, yy, cx + 13, yy + 16, 0x99000000);
            }
            yy += 19;
        }
        g.pose().pushPose();
        g.pose().translate(x + RW / 2f, y + RH - 10, 0);
        g.pose().scale(0.7f, 0.7f, 1);
        centered(g, Component.literal("§eLe meilleur jeu remporte le pot"), 0, 0, WHITE);
        g.pose().popPose();
    }

    private void buyWindow(GuiGraphics g, PokerTableEntity t) {
        g.blit(BET_TEX, leftPos, topPos, 0, 0, imageWidth, imageHeight, 366, 266);
        int cx = leftPos + 114, me = mySeat(t);
        centered(g, Component.literal(me >= 0 ? "Recaver" : "Posez votre cave"), cx, topPos + 12, GOLD);
        centered(g, Component.literal("§7Cave : §f" + t.minBuyIn() + " – " + t.maxBuyIn() + " €"), cx, topPos + 118, WHITE);
        if (menu.staged() > 0) centered(g, Component.literal("§7Jetons posés : §e" + menu.staged() + " €"), cx, topPos + 128, WHITE);
        // colonne de droite : les joueurs
        centered(g, Component.translatable("gui.roulettecasino.poker.header_top"), leftPos + 297, topPos + 17, GOLD);
        centered(g, Component.literal("§7Texas Hold'em"), leftPos + 297, topPos + 29, WHITE);
        int y = topPos + 62;
        for (Seat s : t.seats) {
            if (s.id == null) { g.drawString(font, "§8Place libre", leftPos + 246, y, WHITE, false); }
            else {
                String n = s.name.length() > 11 ? s.name.substring(0, 10) + "…" : s.name;
                g.drawString(font, n, leftPos + 246, y, PALE, false);
                String st = s.stack + " €";
                g.drawString(font, st, leftPos + 351 - font.width(st), y, YELLOW, false);
            }
            y += 16;
        }
        ranks(g, leftPos + imageWidth + 6, topPos + 35);
    }

    private void panel(GuiGraphics g, PokerTableEntity t) {
        ranks(g, px - RW - 6, py);
        g.blit(PANEL_TEX, px, py, 0, 0, PW, PH, PW, PH);
        centered(g, Component.translatable("gui.roulettecasino.poker.title"), px + PW / 2, py + 8, GOLD);
        int me = mySeat(t);
        Seat s = t.seats[me];
        int[] mine = ClientHooks.holeFor(menu.pos, t.handId);
        int[] hole = s.hole[0] >= 0 ? s.hole : mine != null ? mine : s.hole;
        // gauche : vos cartes
        g.drawString(font, Component.translatable("gui.roulettecasino.blackjack.you"), px + 10, py + 28, PALE, false);
        if (s.inHand && !s.folded) {
            for (int i = 0; i < 2; i++) if (hole[i] != -1) card(g, hole[i], px + 13 + i * 28, py + 39);
        }
        // droite : le pot
        g.drawString(font, "POT", px + 86, py + 28, PALE, false);
        String pot = t.pot() + " €";
        g.drawString(font, pot, px + 120 - font.width(pot) / 2, py + 44, YELLOW, false);
        long toCall = Math.max(0, t.currentBet - s.bet);
        if (t.phase >= PREFLOP && t.phase <= RIVER) {
            String c = toCall > 0 ? "À suivre " + toCall : "Parole";
            g.drawString(font, c, px + 120 - font.width(c) / 2, py + 58, WHITE, false);
        }
        // ligne des noms : votre combinaison et les blinds
        if (hole[0] >= 0 && t.board.size() >= 3) {
            List<Integer> seven = new ArrayList<>(t.board);
            seven.add(hole[0]); seven.add(hole[1]);
            String h = PokerHands.name(PokerHands.best(seven));
            g.drawString(font, h, px + 44 - font.width(h) / 2, py + 75, GOLD, false);
        }
        String bl = t.sb() + "/" + t.bb();
        g.drawString(font, bl, px + 120 - font.width(bl) / 2, py + 75, PALE, false);
        // tableau
        for (int i = 0; i < t.board.size(); i++) card(g, t.board.get(i), px + 12 + i * 27, py + 96);
        // tapis et mise
        g.drawString(font, "TAPIS", px + 10, py + 135, PALE, false);
        g.renderItem(chipFor(s.stack), px + 40, py + 130);
        g.drawString(font, s.stack + " €", px + 58, py + 135, YELLOW, false);
        if (s.bet > 0) {
            String b = "Mise " + s.bet;
            g.drawString(font, b, px + 150 - font.width(b), py + 135, WHITE, false);
        }
        // état
        long left = t.deadline == 0 ? -1 : Math.max(0, t.deadline - t.getLevel().getGameTime());
        String status;
        int col = WHITE;
        if (t.phase == WAIT) { status = "En attente de joueurs…"; col = PALE; }
        else if (t.phase == SHOWDOWN) status = Component.translatable("gui.roulettecasino.poker.status_5").getString();
        else if (t.toAct == me) { status = "À vous ! Relance : " + raiseTo; col = GOLD; }
        else status = "Au tour de " + (t.toAct >= 0 ? t.seats[t.toAct].name : "…");
        if (s.folded && t.phase != SHOWDOWN && t.phase != WAIT) { status = "Couché"; col = PALE; }
        centered(g, Component.literal(status), px + PW / 2, py + 152, col);
        if (t.phase >= PREFLOP && t.phase <= RIVER && left >= 0 && t.toAct >= 0) {
            int w = (int) (136 * Math.min(1, left / 600f));
            g.fill(px + 12, py + 166, px + 12 + w, py + 169, 0xFFE0A020);
        }
        // montant de relance sous le panneau
        String r = raiseTo + " €";
        g.fill(px + 26, py + PH + 4, px + 88, py + PH + 20, 0xC0000000);
        g.drawString(font, r, px + 57 - font.width(r) / 2, py + PH + 8, YELLOW, false);
    }

    /** Bandeau en haut de l'écran à l'abattage. */
    private void banner(GuiGraphics g, PokerTableEntity t) {
        int me = mySeat(t);
        if (t.phase != SHOWDOWN || me < 0 || t.message.isEmpty()) return;
        Seat s = t.seats[me];
        boolean won = t.message.contains(s.name + " gagne") || t.message.contains(s.name + " remporte") || t.message.contains(s.name + " &");
        String big;
        int col;
        if (won) { big = Component.translatable("gui.roulettecasino.poker.result_1").getString(); col = GREEN; }
        else if (s.folded) { big = Component.translatable("gui.roulettecasino.poker.result_5").getString(); col = PALE; }
        else if (!s.inHand) { big = "ABATTAGE"; col = GOLD; }
        else { big = Component.translatable("gui.roulettecasino.poker.result_4").getString(); col = RED; }
        int w = Math.max(240, font.width(t.message) + 16), h = 40, x = (width - w) / 2, y = 4;
        g.fill(x - 3, y - 3, x + w + 3, y + h + 3, 0xFF5A4520);
        g.fill(x - 2, y - 2, x + w + 2, y + h + 2, 0xFFB08A40);
        g.fill(x, y, x + w, y + h, 0xFF14402C);
        g.pose().pushPose();
        g.pose().translate(width / 2f, y + 8, 0);
        g.pose().scale(2, 2, 1);
        g.drawString(font, big, -font.width(big) / 2, 0, col, true);
        g.pose().popPose();
        centered(g, Component.literal(t.message), width / 2, y + 28, WHITE);
    }

    private void card(GuiGraphics g, int card, int x, int y) {
        if (card == -1) return;
        int col = card < 0 ? 13 : card % 13, row = card < 0 ? 0 : card / 13;
        g.blit(BigTableRenderer.CARDS, x, y, col * 25, row * 32, 25, 32, 350, 128);
    }

    private static ItemStack chipFor(long amount) {
        int k = 0;
        for (int i = 0; i < CasinoMod.VALUES.length; i++) if (CasinoMod.VALUES[i] <= amount) k = i;
        return new ItemStack(CasinoMod.CHIPS.get(k).get());
    }

    private void centered(GuiGraphics g, Component c, int x, int y, int color) {
        g.drawString(font, c, x - font.width(c) / 2, y, color, true);
    }

    @Override
    public boolean isPauseScreen() { return false; }

    private static final class Tile extends Button {
        Tile(int x, int y, int w, int h, Component label, OnPress press) {
            super(x, y, w, h, label, press, DEFAULT_NARRATION);
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            if (isHoveredOrFocused() && active) g.fill(getX() + 1, getY() + 1, getX() + width - 1, getY() + height - 1, 0x30FFFFFF);
            int col = active ? 0xFFFFD24A : 0xFF7F8F7F;
            g.drawString(Minecraft.getInstance().font, getMessage(), getX() + 48, getY() + height / 2 - 4, col, true);
        }
    }
}
