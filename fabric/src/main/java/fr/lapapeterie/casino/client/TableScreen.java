package fr.lapapeterie.casino.client;

import fr.lapapeterie.casino.Network;
import fr.lapapeterie.casino.table.TableBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import java.util.UUID;

/** Base des écrans de grande table : lit l'état synchronisé de l'entité côté client. */
public abstract class TableScreen<T extends TableBlockEntity> extends Screen {
    protected static final int W = 340, H = 250;
    protected final BlockPos pos;
    protected int left, top;

    protected TableScreen(BlockPos pos, String title) {
        super(Component.literal(title));
        this.pos = pos;
    }

    @SuppressWarnings("unchecked")
    protected T table() {
        var level = Minecraft.getInstance().level;
        if (level == null) return null;
        try {
            return (T) level.getBlockEntity(pos);
        } catch (ClassCastException e) {
            return null;
        }
    }

    protected UUID me() { return Minecraft.getInstance().player.getUUID(); }

    protected void send(int action, long amount) {
        Network.CHANNEL.sendToServer(new Network.TableAction(pos, action, amount));
    }

    protected long ticksLeft(long deadline) {
        var level = Minecraft.getInstance().level;
        return deadline == 0 || level == null ? -1 : Math.max(0, deadline - level.getGameTime());
    }

    protected Button button(String label, int x, int y, int w, Button.OnPress press) {
        return addRenderableWidget(Button.builder(Component.literal(label), press).bounds(left + x, top + y, w, 18).build());
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
    }

    @Override
    public void tick() {
        if (table() == null || Minecraft.getInstance().player.distanceToSqr(pos.getCenter()) > 12 * 12) onClose();
        refresh();
    }

    /** Active/désactive les boutons selon l'état. */
    protected abstract void refresh();

    protected void panel(GuiGraphics g, int felt, int border) {
        g.fill(left - 2, top - 2, left + W + 2, top + H + 2, border);
        g.fill(left, top, left + W, top + H, felt);
    }

    /** Dessine une carte (code 0..51, -2 = dos) en (x, y), 25×32 px. */
    protected void card(GuiGraphics g, int card, int x, int y) {
        if (card == -1) return;
        int col = card < 0 ? 13 : card % 13, row = card < 0 ? 0 : card / 13;
        g.blit(BigTableRenderer.CARDS, x, y, col * 25, row * 32, 25, 32, 350, 128);
    }

    protected static String eur(long v) { return v + " €"; }

    @Override
    public boolean isPauseScreen() { return false; }
}
