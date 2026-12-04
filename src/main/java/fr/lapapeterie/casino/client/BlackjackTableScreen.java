package fr.lapapeterie.casino.client;

import fr.lapapeterie.casino.CasinoMod;
import fr.lapapeterie.casino.table.BigTableBlock;
import fr.lapapeterie.casino.table.BlackjackMenu;
import fr.lapapeterie.casino.table.BlackjackTableEntity;
import fr.lapapeterie.casino.table.BlackjackTableEntity.Seat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

import java.util.List;

import static fr.lapapeterie.casino.table.BlackjackTableEntity.*;

/**
 * Interface de la grande table de blackjack, reprise de MineVegas : fenêtre de mise avec cases à jetons,
 * puis panneau latéral pendant la main (la caméra se tourne vers la table), bandeau de résultat en haut.
 */
public class BlackjackTableScreen extends AbstractContainerScreen<BlackjackMenu> {
    private static final ResourceLocation BET_TEX = new ResourceLocation("roulettecasino", "textures/gui/blackjack.png");
    private static final ResourceLocation PANEL_TEX = new ResourceLocation("roulettecasino", "textures/gui/blackjack_panel.png");
    private static final int GOLD = 0xFFFFAA00, YELLOW = 0xFFFFFF55, WHITE = 0xFFFFFFFF, GREEN = 0xFF55FF55, RED = 0xFFFF5555, PALE = 0xFFC8D8C8;
    private static final int PW = 160, PH = 196;

    private Button play, seat, takeBack, hit, stand, dbl, leave;
    private boolean panelMode;
    private int px, py;
    // visée de la caméra
    private boolean aimed;
    private long aimStart = -1;
    private float yaw0, pitch0, yaw1, pitch1;

    public BlackjackTableScreen(BlackjackMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 366;
        imageHeight = 266;
    }

    private BlackjackTableEntity table() {
        var l = Minecraft.getInstance().level;
        return l != null && l.getBlockEntity(menu.pos) instanceof BlackjackTableEntity t ? t : null;
    }

    private int mySeat(BlackjackTableEntity t) {
        var me = Minecraft.getInstance().player.getUUID();
        for (int i = 0; i < t.seats.length; i++) if (me.equals(t.seats[i].id)) return i;
        return -1;
    }

    private void press(int id) {
        Minecraft.getInstance().gameMode.handleInventoryButtonClick(menu.containerId, id);
    }

    @Override
    protected void init() {
        super.init();
        px = width - PW - 8;
        py = (height - PH) / 2;
        // fenêtre de mise : les trois tuiles de la colonne de droite
        play = addRenderableWidget(new Tile(leftPos + 241, topPos + 44, 115, 46, Component.translatable("gui.roulettecasino.blackjack.deal"), b -> press(BlackjackMenu.B_BET)));
        seat = addRenderableWidget(new Tile(leftPos + 241, topPos + 97, 115, 46, Component.literal("S'ASSEOIR"), b -> {
            BlackjackTableEntity t = table();
            press(t != null && mySeat(t) >= 0 ? BlackjackMenu.B_LEAVE : BlackjackMenu.B_SIT);
        }));
        takeBack = addRenderableWidget(new Tile(leftPos + 241, topPos + 150, 115, 46, Component.literal("REPRENDRE"), b -> press(BlackjackMenu.B_TAKE_BACK)));
        // panneau de jeu
        hit = addRenderableWidget(Button.builder(Component.translatable("gui.roulettecasino.blackjack.hit"), b -> press(BlackjackMenu.B_HIT))
                .bounds(px + 10, py + 173, 44, 16).tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("gui.roulettecasino.blackjack.hit_tip"))).build(CasinoButton::new));
        stand = addRenderableWidget(Button.builder(Component.translatable("gui.roulettecasino.blackjack.stand"), b -> press(BlackjackMenu.B_STAND))
                .bounds(px + 56, py + 173, 46, 16).tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("gui.roulettecasino.blackjack.stand_tip"))).build(CasinoButton::new));
        dbl = addRenderableWidget(Button.builder(Component.translatable("gui.roulettecasino.blackjack.double"), b -> press(BlackjackMenu.B_DOUBLE))
                .bounds(px + 104, py + 173, 46, 16).tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("gui.roulettecasino.blackjack.double_tip"))).build(CasinoButton::new));
        leave = addRenderableWidget(Button.builder(Component.literal("Se lever"), b -> press(BlackjackMenu.B_LEAVE))
                .bounds(px + 40, py + PH + 4, 80, 16).build(CasinoButton::new));
        refresh();
    }

    private void refresh() {
        BlackjackTableEntity t = table();
        if (t == null || play == null) return;
        int me = mySeat(t);
        boolean betting = t.phase == BETTING;
        panelMode = !betting;
        menu.slotsShown = !panelMode;
        play.visible = seat.visible = takeBack.visible = !panelMode;
        play.active = betting && (menu.staged() > 0);
        seat.setMessage(Component.literal(me >= 0 ? "SE LEVER" : "S'ASSEOIR"));
        takeBack.active = betting && me >= 0 && t.seats[me].bet > 0;
        boolean myTurn = me >= 0 && t.phase == PLAYING && t.turn == me;
        hit.visible = stand.visible = dbl.visible = panelMode;
        hit.active = stand.active = myTurn;
        dbl.active = myTurn && t.seats[me].hand.size() == 2;
        leave.visible = panelMode && me >= 0;
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        refresh();
        BlackjackTableEntity t = table();
        if (t == null) return;
        // la caméra se tourne vers la table au début de la main
        boolean inHand = t.phase == DEALING || t.phase == PLAYING || t.phase == DEALER;
        if (inHand && mySeat(t) >= 0 && !aimed) startAim(t);
        if (t.phase == BETTING) aimed = false;
    }

    private void startAim(BlackjackTableEntity t) {
        aimed = true;
        var p = Minecraft.getInstance().player;
        if (!(t.getBlockState().getBlock() instanceof BigTableBlock b)) return;
        Direction f = t.getBlockState().getValue(BigTableBlock.FACING);
        Vec3 target = Vec3.atBottomCenterOf(b.cell(t.getBlockPos(), f, b.kind.width / 2, b.kind.depth / 2)).add(0, 0.85, 0)
                .add(Vec3.atLowerCornerOf(f.getNormal()).scale(0.2));
        Vec3 eye = p.getEyePosition();
        Vec3 d = target.subtract(eye);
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
        BlackjackTableEntity t = table();
        if (t != null && panelMode) {
            if ((key == GLFW.GLFW_KEY_T || key == GLFW.GLFW_KEY_H || key == GLFW.GLFW_KEY_1) && hit.active) { press(BlackjackMenu.B_HIT); return true; }
            if ((key == GLFW.GLFW_KEY_R || key == GLFW.GLFW_KEY_S || key == GLFW.GLFW_KEY_2) && stand.active) { press(BlackjackMenu.B_STAND); return true; }
            if ((key == GLFW.GLFW_KEY_D || key == GLFW.GLFW_KEY_3) && dbl.active) { press(BlackjackMenu.B_DOUBLE); return true; }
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
        BlackjackTableEntity t = table();
        if (t == null) return;
        if (panelMode) panel(g, t);
        else betWindow(g, t);
        banner(g, t);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mx, int my) {}

    private void betWindow(GuiGraphics g, BlackjackTableEntity t) {
        g.blit(BET_TEX, leftPos, topPos, 0, 0, imageWidth, imageHeight, 366, 266);
        int cx = leftPos + 114;
        centered(g, Component.translatable("gui.roulettecasino.blackjack.place_bet"), cx, topPos + 12, GOLD);
        int me = mySeat(t);
        long left = t.deadline == 0 ? -1 : Math.max(0, t.deadline - t.getLevel().getGameTime());
        String status;
        if (t.phase != BETTING) status = "§7Une main est en cours…";
        else if (me < 0) status = "§7Asseyez-vous pour jouer";
        else if (left >= 0) status = "§eDistribution dans " + (left / 20 + 1) + " s";
        else status = "§7Posez vos jetons puis JOUER";
        centered(g, Component.literal(status), cx, topPos + 122, WHITE);
        if (me >= 0 && t.seats[me].bet > 0) centered(g, Component.literal("Mise placée : §6" + t.seats[me].bet + " €"), cx, topPos + 136, WHITE);
        if (menu.staged() > 0) centered(g, Component.literal("§7À miser : §e" + menu.staged() + " €"), cx, topPos + 150, WHITE);
        // en-tête de la colonne de droite : joueurs assis
        int y = topPos + 206;
        int n = 0;
        for (Seat s : t.seats) if (s.id != null) n++;
        centered(g, Component.literal("§7Joueurs : §f" + n + "/4"), leftPos + 297, y, WHITE);
        centered(g, Component.translatable("gui.roulettecasino.blackjack.header_top"), leftPos + 297, topPos + 17, GOLD);
    }

    private void panel(GuiGraphics g, BlackjackTableEntity t) {
        g.blit(PANEL_TEX, px, py, 0, 0, PW, PH, PW, PH);
        centered(g, Component.translatable("gui.roulettecasino.blackjack.title"), px + PW / 2, py + 8, GOLD);
        int me = mySeat(t);
        // croupier
        List<Integer> d = t.dealer;
        int dv = BlackjackTableEntity.value(d.stream().filter(c -> c >= 0).toList());
        g.drawString(font, Component.translatable("gui.roulettecasino.blackjack.dealer"), px + 10, py + 27, PALE, false);
        if (!d.isEmpty()) total(g, dv, px + 150, py + 25);
        for (int i = 0; i < d.size() && i < 5; i++) card(g, d.get(i) < 0 ? -2 : d.get(i), px + 10 + i * 27, py + 39);
        // vous
        Seat s = me >= 0 ? t.seats[me] : null;
        g.drawString(font, Component.translatable("gui.roulettecasino.blackjack.you"), px + 10, py + 77, PALE, false);
        if (s != null && !s.hand.isEmpty()) {
            total(g, BlackjackTableEntity.value(s.hand), px + 150, py + 75);
            int n = s.hand.size(), step = n > 5 ? 108 / (n - 1) : 27;
            for (int i = 0; i < n; i++) card(g, s.hand.get(i), px + 10 + i * step, py + 89);
        }
        // mise
        g.drawString(font, Component.translatable("gui.roulettecasino.blackjack.stake"), px + 10, py + 134, PALE, false);
        if (s != null && s.bet > 0) {
            g.renderItem(chipFor(s.bet), px + 44, py + 129);
            g.drawString(font, s.bet + " €" + (s.doubled ? " ×2" : ""), px + 64, py + 134, YELLOW, false);
        }
        // état
        long left = t.deadline == 0 ? -1 : Math.max(0, t.deadline - t.getLevel().getGameTime());
        String status;
        int col = WHITE;
        if (s != null && !s.result.isEmpty()) {
            status = s.result;
            col = s.result.startsWith("Perdu") ? RED : s.result.startsWith("Égalité") ? PALE : GREEN;
        } else status = switch (t.phase) {
            case DEALING -> Component.translatable("gui.roulettecasino.blackjack.status_1").getString();
            case PLAYING -> t.turn == me ? Component.translatable("gui.roulettecasino.blackjack.status_2").getString()
                    : "Au tour de " + (t.turn >= 0 ? t.seats[t.turn].name : "?");
            case DEALER -> Component.translatable("gui.roulettecasino.blackjack.status_4").getString();
            case RESULTS -> Component.translatable("gui.roulettecasino.blackjack.status_5").getString();
            default -> left >= 0 ? "Distribution dans " + (left / 20 + 1) + " s" : "Faites vos jeux";
        };
        if (t.phase == PLAYING && t.turn == me) col = GOLD;
        centered(g, Component.literal(status), px + PW / 2, py + 153, col);
        // barre de temps du tour
        if (t.phase == PLAYING && left >= 0) {
            int w = (int) (136 * Math.min(1, left / 600f));
            g.fill(px + 12, py + 166, px + 12 + w, py + 169, 0xFFE0A020);
        }
    }

    /** Bandeau en haut de l'écran pendant les résultats, comme sur la table de MineVegas. */
    private void banner(GuiGraphics g, BlackjackTableEntity t) {
        int me = mySeat(t);
        if (t.phase != RESULTS || me < 0 || t.seats[me].result.isEmpty()) return;
        String r = t.seats[me].result;
        String big;
        int col;
        if (r.startsWith("Blackjack")) { big = Component.translatable("gui.roulettecasino.blackjack.result_3").getString(); col = GOLD; }
        else if (r.startsWith("Gagné")) {
            big = BlackjackTableEntity.value(t.dealer) > 21 ? Component.translatable("gui.roulettecasino.blackjack.result_2").getString()
                    : Component.translatable("gui.roulettecasino.blackjack.result_1").getString();
            col = GREEN;
        } else if (r.startsWith("Égalité")) { big = Component.translatable("gui.roulettecasino.blackjack.result_7").getString(); col = PALE; }
        else {
            big = BlackjackTableEntity.value(t.seats[me].hand) > 21 ? Component.translatable("gui.roulettecasino.blackjack.result_5").getString()
                    : BlackjackTableEntity.blackjack(t.dealer) ? Component.translatable("gui.roulettecasino.blackjack.result_6").getString()
                    : Component.translatable("gui.roulettecasino.blackjack.result_4").getString();
            col = RED;
        }
        int w = 240, h = 40, x = (width - w) / 2, y = 4;
        g.fill(x - 3, y - 3, x + w + 3, y + h + 3, 0xFF5A4520);
        g.fill(x - 2, y - 2, x + w + 2, y + h + 2, 0xFFB08A40);
        g.fill(x, y, x + w, y + h, 0xFF14402C);
        g.pose().pushPose();
        g.pose().translate(width / 2f, y + 8, 0);
        g.pose().scale(2, 2, 1);
        g.drawString(font, big, -font.width(big) / 2, 0, col, true);
        g.pose().popPose();
        String sub = r.contains("(") ? r.substring(r.indexOf('(') + 1, r.lastIndexOf(')')) : "";
        centered(g, Component.literal(sub), width / 2, y + 28, WHITE);
    }

    private void total(GuiGraphics g, int v, int right, int y) {
        String s = String.valueOf(v);
        int w = Math.max(18, font.width(s) + 6);
        g.fill(right - w, y, right, y + 11, 0xFFB08A40);
        g.fill(right - w + 1, y + 1, right - 1, y + 10, 0xFF1C2A1C);
        g.drawString(font, s, right - w / 2 - font.width(s) / 2, y + 2, v > 21 ? RED : YELLOW, false);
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

    /** Tuile cliquable de la colonne de droite (l'icône est déjà dans la texture). */
    private static final class Tile extends Button {
        Tile(int x, int y, int w, int h, Component label, OnPress press) {
            super(x, y, w, h, label, press, DEFAULT_NARRATION);
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            if (isHoveredOrFocused() && active) g.fill(getX() + 1, getY() + 1, getX() + width - 1, getY() + height - 1, 0x30FFFFFF);
            var font = Minecraft.getInstance().font;
            int col = active ? 0xFFFFD24A : 0xFF7F8F7F;
            g.drawString(font, getMessage(), getX() + 48, getY() + height / 2 - 4, col, true);
        }
    }
}
