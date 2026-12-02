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
    private static final int W = 260, H = 196;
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
                    .bounds(x + 10 + (i % 4) * 60, y + 44 + (i / 4) * 21, 56, 20).build();
            chipButtons.add(addRenderableWidget(b));
        }
        qty = new EditBox(font, x + 80, y + 96, 50, 16, Component.literal("Quantité"));
        qty.setMaxLength(3);
        qty.setFilter(s -> s.chars().allMatch(Character::isDigit));
        qty.setValue("10");
        addRenderableWidget(qty);
        pin = new EditBox(font, x + 196, y + 96, 50, 16, Component.literal("Code"));
        pin.setMaxLength(4);
        pin.setFilter(s -> s.chars().allMatch(Character::isDigit));
        pin.setFormatter((t, start) -> FormattedCharSequence.forward("•".repeat(t.length()), Style.EMPTY));
        pin.setHint(Component.literal("Code"));
        addRenderableWidget(pin);

        addRenderableWidget(Button.builder(Component.literal("Payer en liquide"), b -> buy(false))
                .bounds(x + 10, y + 118, 118, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Payer par carte"), b -> buy(true))
                .bounds(x + 132, y + 118, 118, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Revendre → compte"), b -> send(1, 0, false, ""))
                .bounds(x + 10, y + 148, 118, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Revendre → liquide"), b -> send(2, 0, false, ""))
                .bounds(x + 132, y + 148, 118, 20).build());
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
        g.fill(x, y, x + W, y + H, 0xEE1B1B1B);
        g.fill(x, y, x + W, y + 18, 0xFF8B0000);
        g.drawCenteredString(font, "§6§lCaisse du casino", x + W / 2, y + 5, 0xFFFFFF);
        if (state != null) {
            g.drawString(font, "Compte : §a" + euros(state.balanceCents()) + "  §fLiquide : §a" + euros(state.cashCents()), x + 10, y + 23, 0xFFFFFF);
            g.drawString(font, "Jetons sur vous : §6" + state.chipsEuros() + " €", x + 10, y + 34, 0xFFFFFF);
        }
        for (int i = 0; i < chipButtons.size(); i++) {
            Button b = chipButtons.get(i);
            if (i == chip) g.fill(b.getX() - 2, b.getY() - 2, b.getX() + b.getWidth() + 2, b.getY() + b.getHeight() + 2, 0xFFFFD700);
        }
        g.drawString(font, "Quantité :", x + 10, y + 100, 0xFFFFFF);
        g.drawString(font, "Code carte :", x + 136, y + 100, 0xFFFFFF);
        int q;
        try { q = Integer.parseInt(qty.getValue()); } catch (NumberFormatException e) { q = 0; }
        g.drawString(font, "Total : §e" + (long) q * CasinoMod.VALUES[chip] + " €", x + 10, y + 88, 0xFFFFFF);
        g.renderItem(new ItemStack(CasinoMod.CHIPS.get(chip).get()), x + W - 26, y + 22);
        super.render(g, mx, my, pt);
        g.drawString(font, "Revendre convertit TOUS vos jetons.", x + 10, y + 138, 0x999999);
        if (state != null && !state.message().isEmpty()) {
            g.drawCenteredString(font, state.message(), x + W / 2, y + 178, 0xFFFFFF);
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
