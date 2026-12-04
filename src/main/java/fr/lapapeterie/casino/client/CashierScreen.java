package fr.lapapeterie.casino.client;

import fr.lapapeterie.casino.CasinoMod;
import fr.lapapeterie.casino.CashierService;
import fr.lapapeterie.casino.Network;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Écran de la caisse : acheter des jetons (liquide ou carte + code) ou les revendre. */
public class CashierScreen extends Screen {
    private static final int W = 260, H = 204;
    private final BlockPos pos;
    private int chip = 0;
    private EditBox qty, pin;
    private final List<Button> chipButtons = new ArrayList<>();
    private Network.State state;

    public CashierScreen(BlockPos pos) {
        super(Component.literal("Caisse du casino"));
        this.pos = pos;
    }

    public void update(Network.State s) {
        this.state = s;
    }

    @Override
    protected void init() {
        int x = (width - W) / 2, y = (height - H) / 2;
        chipButtons.clear();
        for (int i = 0; i < CasinoMod.VALUES.length; i++) {
            final int idx = i;
            Button b = Button.builder(Component.literal(CasinoMod.VALUES[i] + " €"), btn -> chip = idx)
                    .bounds(x + 10 + (i % 4) * 60, y + 46 + (i / 4) * 21, 56, 19).build(CasinoButton::new);
            chipButtons.add(addRenderableWidget(b));
        }
        qty = new EditBox(font, x + 66, y + 102, 50, 16, Component.literal("Quantité"));
        qty.setMaxLength(3);
        qty.setFilter(s -> s.chars().allMatch(Character::isDigit));
        qty.setValue("10");
        addRenderableWidget(qty);
        pin = new EditBox(font, x + 196, y + 102, 50, 16, Component.literal("Code"));
        pin.setMaxLength(4);
        pin.setFilter(s -> s.chars().allMatch(Character::isDigit));
        pin.setFormatter((t, start) -> FormattedCharSequence.forward("•".repeat(t.length()), Style.EMPTY));
        pin.setHint(Component.literal("Code"));
        addRenderableWidget(pin);

        addRenderableWidget(Button.builder(Component.literal("Payer en liquide"), b -> buy(false))
                .bounds(x + 10, y + 124, 118, 19).build(CasinoButton::new));
        addRenderableWidget(Button.builder(Component.literal("Payer par carte"), b -> buy(true))
                .bounds(x + 132, y + 124, 118, 19).build(CasinoButton::new));
        addRenderableWidget(Button.builder(Component.literal("Revendre → compte"), b -> send(1, 0, false, ""))
                .bounds(x + 10, y + 158, 118, 19).build(CasinoButton::new));
        addRenderableWidget(Button.builder(Component.literal("Revendre → liquide"), b -> send(2, 0, false, ""))
                .bounds(x + 132, y + 158, 118, 19).build(CasinoButton::new));
    }

    private void buy(boolean card) {
        int n;
        try {
            n = Integer.parseInt(qty.getValue());
        } catch (NumberFormatException e) {
            n = 0;
        }
        n = Math.max(1, Math.min(CashierService.MAX_QTY, n));
        send(0, n, card, card ? pin.getValue() : "");
        pin.setValue("");
    }

    private void send(int type, int n, boolean card, String code) {
        Network.CHANNEL.sendToServer(new Network.Action(pos, type, chip, n, card, code));
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        int x = (width - W) / 2, y = (height - H) / 2;
        int GOLD = 0xFFE7C35A, CREAM = 0xFFF3E7BF;
        g.fill(x, y, x + W, y + H, 0xFF6B4F1D);
        g.fill(x + 2, y + 2, x + W - 2, y + H - 2, GOLD);
        g.fill(x + 4, y + 4, x + W - 4, y + H - 4, 0xFF123A22);
        g.fill(x + 6, y + 6, x + W - 6, y + H - 6, 0xFF17482A);
        g.drawCenteredString(font, "§lCAISSE DU CASINO", x + W / 2, y + 10, GOLD);
        g.fill(x + 10, y + 21, x + W - 10, y + 22, 0xFF6B4F1D);
        if (state != null) {
            g.drawString(font, "Compte : §a" + euros(state.balanceCents()) + "  §fLiquide : §a" + euros(state.cashCents()), x + 10, y + 26, CREAM);
            g.drawString(font, "Jetons sur vous : §6" + state.chipsEuros() + " €", x + 10, y + 36, CREAM);
        }
        for (int i = 0; i < chipButtons.size(); i++) {
            Button b = chipButtons.get(i);
            if (i == chip) g.fill(b.getX() - 2, b.getY() - 2, b.getX() + b.getWidth() + 2, b.getY() + b.getHeight() + 2, 0xFFE7C35A);
        }
        g.drawString(font, "Quantité :", x + 10, y + 106, 0xFFF3E7BF);
        g.drawString(font, "Code carte :", x + 134, y + 106, 0xFFF3E7BF);
        int q;
        try { q = Integer.parseInt(qty.getValue()); } catch (NumberFormatException e) { q = 0; }
        g.drawString(font, "Total : §e" + (long) q * CasinoMod.VALUES[chip] + " €", x + 10, y + 91, 0xFFF3E7BF);
        g.renderItem(new ItemStack(CasinoMod.CHIPS.get(chip).get()), x + W - 28, y + 25);
        super.render(g, mx, my, pt);
        g.drawString(font, "Revendre convertit TOUS vos jetons.", x + 10, y + 147, 0xFF9DB89F);
        if (state != null && !state.message().isEmpty()) {
            g.drawCenteredString(font, state.message(), x + W / 2, y + 186, 0xFFF3E7BF);
        }
    }

    private static String euros(long cents) {
        return String.format("%d,%02d €", cents / 100, Math.abs(cents % 100));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
