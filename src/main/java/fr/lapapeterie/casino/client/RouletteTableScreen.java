package fr.lapapeterie.casino.client;

import fr.lapapeterie.casino.CasinoMod;
import fr.lapapeterie.casino.ChipItem;
import fr.lapapeterie.casino.Network;
import fr.lapapeterie.casino.table.RouletteLayout;
import fr.lapapeterie.casino.table.RouletteMenu;
import fr.lapapeterie.casino.table.RouletteTableEntity;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/** Interface de mise de la grande table de roulette : le tapis européen complet, clic gauche pour miser, clic droit pour retirer. */
public class RouletteTableScreen extends AbstractContainerScreen<RouletteMenu> {
    private static final int BX = 15, BY = 26, BW = 400;
    private static final float U = BW / RouletteLayout.W;
    private static final int BH = Math.round(RouletteLayout.H * U);
    private static final int GOLD = 0xFFE7C35A, CREAM = 0xFFF3E7BF;

    private int chip = -1;
    private Button ready, clear, seat;

    public RouletteTableScreen(RouletteMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 430;
        imageHeight = 258;
    }

    private RouletteTableEntity table() {
        return minecraft != null && minecraft.level != null && minecraft.level.getBlockEntity(menu.pos) instanceof RouletteTableEntity t ? t : null;
    }

    private void send(int action, long amount) {
        Network.CHANNEL.sendToServer(new Network.TableAction(menu.pos, action, amount));
    }

    private static Button btn(String s, int x, int y, int w, Button.OnPress p) {
        return Button.builder(Component.literal(s), p).bounds(x, y, w, 18).build(CasinoButton::new);
    }

    @Override
    protected void init() {
        super.init();
        int y = topPos + BY + BH + 22;
        ready = addRenderableWidget(btn("PRÊT", leftPos + 215, y, 66, b -> send(RouletteTableEntity.READY, 0)));
        clear = addRenderableWidget(btn("EFFACER", leftPos + 284, y, 62, b -> send(RouletteTableEntity.CLEAR, 0)));
        seat = addRenderableWidget(btn("S'ASSEOIR", leftPos + 349, y, 66, b -> {
            RouletteTableEntity t = table();
            boolean seated = t != null && minecraft.player != null && t.seatOf(minecraft.player.getUUID()) >= 0;
            send(seated ? RouletteTableEntity.LEAVE : RouletteTableEntity.SIT, 0);
        }));
    }

    private int owned(int i) {
        if (minecraft == null || minecraft.player == null) return 0;
        int n = 0;
        Inventory inv = minecraft.player.getInventory();
        for (int k = 0; k < inv.getContainerSize(); k++) {
            ItemStack s = inv.getItem(k);
            if (s.getItem() instanceof ChipItem c && c.value() == CasinoMod.VALUES[i]) n += s.getCount();
        }
        return n;
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        RouletteTableEntity t = table();
        if (t == null || minecraft.player == null) { onClose(); return; }
        if (chip < 0 || owned(chip) == 0) {
            chip = -1;
            for (int i = 0; i < 8; i++) if (owned(i) > 0 && (chip < 0 || CasinoMod.VALUES[i] <= 25)) chip = i;
        }
        boolean betting = t.phase == RouletteTableEntity.BETTING;
        int idx = t.seatOf(minecraft.player.getUUID());
        ready.active = betting && idx >= 0;
        ready.setMessage(Component.literal(idx >= 0 && t.seats[idx].ready ? "✔ PRÊT" : "PRÊT"));
        clear.active = betting && t.staked(minecraft.player.getUUID()) > 0;
        seat.setMessage(Component.literal(idx >= 0 ? "SE LEVER" : "S'ASSEOIR"));
    }

    // ------------------------------------------------------------------ dessin

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        int x = leftPos, y = topPos;
        g.fill(x, y, x + imageWidth, y + imageHeight, 0xFF6B4F1D);
        g.fill(x + 2, y + 2, x + imageWidth - 2, y + imageHeight - 2, GOLD);
        g.fill(x + 4, y + 4, x + imageWidth - 4, y + imageHeight - 4, 0xFF123A22);
        g.fill(x + 6, y + 6, x + imageWidth - 6, y + imageHeight - 6, 0xFF17482A);
        g.blit(RouletteDraw.BOARD, x + BX, y + BY, BW, BH, 0, 0, 1120, 432, 1120, 432);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mx, int my) {}

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        super.render(g, mx, my, pt);
        RouletteTableEntity t = table();
        if (t == null || minecraft.player == null) return;
        int x = leftPos, y = topPos;
        long gt = minecraft.level.getGameTime();
        g.drawCenteredString(font, "§lROULETTE", x + imageWidth / 2, y + 9, GOLD);
        // minuteur
        String status = switch (t.phase) {
            case RouletteTableEntity.BETTING -> t.deadline > 0 ? "Faites vos jeux : " + Math.max(0, (t.deadline - gt + 19) / 20) + " s" : "Faites vos jeux";
            case RouletteTableEntity.SPINNING -> "Rien ne va plus";
            default -> "Résultat : " + t.number;
        };
        g.drawString(font, status, x + BX, y + 9, CREAM);
        int ready = 0, seated = 0;
        for (RouletteTableEntity.Seat s : t.seats) if (!s.empty()) { seated++; if (s.ready) ready++; }
        String rs = "Prêts " + ready + "/" + seated;
        g.drawString(font, rs, x + BX + BW - font.width(rs), y + 9, CREAM);
        g.fill(x + BX, y + 19, x + BX + BW, y + 22, 0xFF0B2414);
        if (t.phase == RouletteTableEntity.BETTING && t.deadline > 0) {
            float f = Math.max(0, Math.min(1, (t.deadline - gt - pt) / RouletteTableEntity.BET_TIME));
            g.fill(x + BX, y + 19, x + BX + (int) (BW * f), y + 22, f < 0.25f ? 0xFFE04040 : GOLD);
        }
        // case survolée
        int bx = x + BX, by = y + BY;
        RouletteLayout.Spot hover = null;
        if (mx >= bx && my >= by && mx < bx + BW && my < by + BH) hover = RouletteLayout.hit((mx - bx) / U, (my - by) / U);
        if (hover != null && t.phase == RouletteTableEntity.BETTING) {
            for (int n = 0; n <= 36; n++) {
                if (!RouletteLayout.covers(hover.mask(), n)) continue;
                float[] c = RouletteLayout.cell(n);
                g.fill(bx + Math.round(c[0] * U), by + Math.round(c[1] * U), bx + Math.round(c[2] * U), by + Math.round(c[3] * U), 0x55FFFFFF);
            }
        }
        // jetons posés
        Map<Long, int[]> spots = new LinkedHashMap<>();
        Map<Long, float[]> pos = new HashMap<>();
        Map<Long, Long> mine = new HashMap<>();
        for (RouletteTableEntity.Bet b : t.bets) {
            int[] c = spots.computeIfAbsent(b.mask, k -> new int[8]);
            for (int i = 0; i < 8; i++) c[i] += b.chips[i];
            pos.put(b.mask, new float[]{b.x, b.y});
            if (b.id.equals(minecraft.player.getUUID())) mine.merge(b.mask, b.amount, Long::sum);
        }
        for (var e : spots.entrySet()) {
            float[] p = pos.get(e.getKey());
            int cx = bx + Math.round(p[0] * U), cy = by + Math.round(p[1] * U);
            int top = 7;
            while (top > 0 && e.getValue()[top] == 0) top--;
            g.pose().pushPose();
            g.pose().translate(cx - 7, cy - 7, 200);
            g.pose().scale(0.875f, 0.875f, 1);
            g.renderItem(new ItemStack(CasinoMod.CHIPS.get(top).get()), 0, 0);
            g.pose().popPose();
            Long m = mine.get(e.getKey());
            if (m != null) {
                String s = m + "€";
                g.pose().pushPose();
                g.pose().translate(cx, cy + 6, 300);
                g.pose().scale(0.6f, 0.6f, 1);
                g.drawCenteredString(font, s, 0, 0, 0xFFFFFF55);
                g.pose().popPose();
            }
        }
        if (t.phase != RouletteTableEntity.BETTING) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 400);
            g.fill(bx, by, bx + BW, by + BH, 0x99000000);
            g.drawCenteredString(font, "§lRIEN NE VA PLUS", bx + BW / 2, by + BH / 2 - 4, GOLD);
            g.pose().popPose();
        }
        // historique
        int hy = by + BH + 5;
        g.drawString(font, "Derniers :", bx, hy + 1, CREAM);
        int hx = bx + font.width("Derniers :") + 4;
        for (int n : t.history) {
            int col = n == 0 ? 0xFF1E8C3A : RouletteLayout.red(n) ? 0xFFD02020 : 0xFF151515;
            g.fill(hx, hy - 1, hx + 16, hy + 10, 0xFFE0D8C0);
            g.fill(hx + 1, hy, hx + 15, hy + 9, col);
            g.drawCenteredString(font, String.valueOf(n), hx + 8, hy + 1, 0xFFFFFFFF);
            hx += 18;
        }
        // jetons à poser
        int cy0 = by + BH + 21;
        for (int i = 0; i < 8; i++) {
            int cx = bx + i * 24, n = owned(i);
            if (i == chip) g.fill(cx - 2, cy0 - 2, cx + 20, cy0 + 20, GOLD);
            g.fill(cx - 1, cy0 - 1, cx + 19, cy0 + 19, n > 0 ? 0xFF0B2414 : 0xFF2A2A2A);
            g.renderItem(new ItemStack(CasinoMod.CHIPS.get(i).get()), cx + 1, cy0 + 1);
            g.pose().pushPose();
            g.pose().translate(0, 0, 300);
            g.drawCenteredString(font, n > 99 ? "99+" : String.valueOf(n), cx + 9, cy0 + 21, n > 0 ? CREAM : 0xFF777777);
            g.pose().popPose();
        }
        // ligne d'infos
        long staked = t.staked(minecraft.player.getUUID());
        String info = "Votre mise : §e" + staked + " €";
        if (hover != null && t.phase == RouletteTableEntity.BETTING) {
            info += "   §f" + RouletteLayout.name(hover.mask()) + " §7— paie §a" + (RouletteLayout.multiplier(hover.mask()) - 1) + " pour 1";
        }
        g.drawString(font, info, bx, y + imageHeight - 14, CREAM);
        if (hover == null || t.phase != RouletteTableEntity.BETTING) {
            String hint = "Clic gauche : miser  •  Clic droit : retirer";
            g.drawString(font, hint, bx + BW - font.width(hint), y + imageHeight - 14, 0xFF9DB89F);
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        RouletteTableEntity t = table();
        int bx = leftPos + BX, by = topPos + BY;
        // choix du jeton
        int cy0 = by + BH + 21;
        if (my >= cy0 - 2 && my < cy0 + 20) {
            for (int i = 0; i < 8; i++) {
                int cx = bx + i * 24;
                if (mx >= cx - 2 && mx < cx + 20) { if (owned(i) > 0) chip = i; return true; }
            }
        }
        if (t != null && mx >= bx && my >= by && mx < bx + BW && my < by + BH && (button == 0 || button == 1)) {
            float ux = (float) ((mx - bx) / U), uy = (float) ((my - by) / U);
            if (RouletteLayout.hit(ux, uy) == null) return true;
            if (button == 0 && chip < 0) {
                minecraft.player.displayClientMessage(Component.literal("§cVous n'avez pas de jetons."), true);
                return true;
            }
            long packed = Math.max(0, chip) | (long) Math.round(ux * 1000) << 4 | (long) Math.round(uy * 1000) << 20;
            send(button == 0 ? RouletteTableEntity.PLACE : RouletteTableEntity.REMOVE, packed);
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }
}
