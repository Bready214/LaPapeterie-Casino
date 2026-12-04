package fr.lapapeterie.casino.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import fr.minevegas.casino.BlackjackDealerModel;
import fr.minevegas.casino.DealerPlayAnimation;
import fr.minevegas.casino.LayerOffset;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * Le croupier villageois de MineVegas (même modèle, mêmes textures et mêmes gestes que sur sa table),
 * posé derrière la grande table de blackjack.
 */
final class DealerDraw {
    private static final ResourceLocation[] LAYERS = {
            tex("textures/entity/blackjack_dealer_base.png"),
            tex("textures/entity/blackjack_dealer_clothes.png"),
            tex("textures/entity/villager/profession/croupier.png"),
            tex("textures/entity/blackjack_dealer_badge.png"),
            tex("textures/entity/blackjack_dealer.png")};
    private static final int[] OFFSET = {0, 1, 2, 3, 0};

    private static BlackjackDealerModel model;
    private static final BlackjackDealerModel.State STATE = new BlackjackDealerModel.State();

    private DealerDraw() {}

    private static ResourceLocation tex(String p) { return new ResourceLocation("roulettecasino", p); }

    /** Durée du geste de distribution, en ticks. */
    static float dealDuration() { return DealerPlayAnimation.duration(DealerPlayAnimation.Kind.DEAL); }

    static float flipDuration() { return DealerPlayAnimation.duration(DealerPlayAnimation.Kind.FLIP); }

    /**
     * @param gesture 0 = aucun, 1 = distribue, 2 = retourne une carte, 3 = paie, 4 = ramasse
     * @param time    ticks écoulés depuis le début du geste
     * @param bearing direction visée (radians, 0 = droit devant)
     */
    static void render(PoseStack ps, MultiBufferSource buf, int light, float ticks, int gesture, float time, float bearing) {
        if (model == null) model = new BlackjackDealerModel(BlackjackDealerModel.createLayer().bakeRoot(), RenderType::entityCutoutNoCull);
        STATE.ticks = ticks;
        DealerPlayAnimation.Input in = STATE.play;
        in.clear();
        DealerPlayAnimation.Kind kind = switch (gesture) {
            case 1 -> DealerPlayAnimation.Kind.DEAL;
            case 2 -> DealerPlayAnimation.Kind.FLIP;
            case 3 -> DealerPlayAnimation.Kind.PAY;
            case 4 -> DealerPlayAnimation.Kind.COLLECT;
            default -> DealerPlayAnimation.Kind.NONE;
        };
        if (kind != DealerPlayAnimation.Kind.NONE && time >= 0 && time < DealerPlayAnimation.duration(kind)) {
            in.kind = kind;
            in.time = time;
            in.bearing = bearing;
        }
        model.setupAnim(STATE);
        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(180));
        ps.scale(0.9375f, 0.9375f, 0.9375f);
        ps.scale(-1, -1, 1);
        ps.translate(0, -1.501f, 0);
        for (int i = 0; i < LAYERS.length; i++) {
            model.renderToBuffer(LayerOffset.of(ps, OFFSET[i]), buf.getBuffer(RenderType.entityCutoutNoCull(LAYERS[i])),
                    light, OverlayTexture.NO_OVERLAY, 1, 1, 1, 1);
        }
        ps.popPose();
    }
}
