package fr.lapapeterie.casino.client;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.lapapeterie.casino.table.BlackjackTableEntity;
import fr.lapapeterie.casino.table.PokerTableEntity;
import fr.lapapeterie.casino.table.RouletteTableEntity;
import fr.lapapeterie.casino.table.SeatEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderNameTagEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.UUID;

/** Sous le pseudo d'un joueur assis à une table : sa mise, visible par les autres joueurs. */
@Mod.EventBusSubscriber(modid = "lapapeterie_casino", value = Dist.CLIENT)
public final class BetNameTag {
    private BetNameTag() {}

    @SubscribeEvent
    public static void onNameTag(RenderNameTagEvent e) {
        if (!(e.getEntity() instanceof Player p) || !(p.getVehicle() instanceof SeatEntity)) return;
        Minecraft mc = Minecraft.getInstance();
        if (p == mc.getCameraEntity() || p.isInvisible()) return;
        long bet = bet(p);
        if (bet <= 0) return;
        String s = "Mise : " + bet + " €";
        PoseStack ps = e.getPoseStack();
        ps.pushPose();
        ps.translate(0, p.getBbHeight() + 0.5f, 0);
        ps.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
        ps.scale(-0.025f, -0.025f, 0.025f);
        Font f = mc.font;
        int bg = (int) (mc.options.getBackgroundOpacity(0.25f) * 255) << 24;
        f.drawInBatch(s, -f.width(s) / 2f, 10, 0xFFFFC040, false, ps.last().pose(), e.getMultiBufferSource(),
                Font.DisplayMode.NORMAL, bg, e.getPackedLight());
        ps.popPose();
    }

    private static long bet(Player p) {
        UUID id = p.getUUID();
        BlockPos c = p.blockPosition();
        for (BlockPos q : BlockPos.betweenClosed(c.offset(-5, -2, -5), c.offset(5, 1, 5))) {
            BlockEntity be = p.level().getBlockEntity(q);
            if (be instanceof PokerTableEntity t) {
                for (PokerTableEntity.Seat s : t.seats) if (id.equals(s.id)) return s.bet;
            } else if (be instanceof BlackjackTableEntity t) {
                for (BlackjackTableEntity.Seat s : t.seats) if (id.equals(s.id)) return s.bet;
            } else if (be instanceof RouletteTableEntity t && t.seatOf(id) >= 0) {
                return t.staked(id);
            }
        }
        return 0;
    }
}
