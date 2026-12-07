package fr.lapapeterie.casino.client;

import fr.minevegas.casino.CasinoText;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;

import java.lang.reflect.Method;

/** Bouton dessiné comme ceux de MineVegas (cadre doré, texte crème). */
final class CasinoButton extends Button {
    private static Method art;
    private static boolean tried;

    CasinoButton(Builder b) { this(b.build()); }

    private CasinoButton(Button t) {
        super(t.getX(), t.getY(), t.getWidth(), t.getHeight(), t.getMessage(), t.onPress, DEFAULT_NARRATION);
        setTooltip(t.getTooltip());
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
        if (!tried) {
            tried = true;
            try {
                art = Class.forName("fr.minevegas.casino.DerbyUiArt").getDeclaredMethod("button",
                        GuiGraphics.class, int.class, int.class, int.class, int.class, boolean.class, boolean.class);
                art.setAccessible(true);
            } catch (Throwable e) { art = null; }
        }
        if (art == null) { super.renderWidget(g, mx, my, pt); return; }
        try {
            art.invoke(null, g, getX(), getY(), getWidth(), getHeight(), active, isHoveredOrFocused());
        } catch (Throwable e) { art = null; super.renderWidget(g, mx, my, pt); return; }
        CasinoText.fitted(g, Minecraft.getInstance().font, getMessage(), getX() + getWidth() / 2, getY() + (getHeight() - 8) / 2,
                getWidth() - 8, active ? -792641 : -8153987, true, CasinoText.Align.CENTER);
    }
}
