package fr.lapapeterie.casino.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import fr.lapapeterie.casino.CasinoMod;
import fr.lapapeterie.casino.table.RouletteLayout;
import fr.lapapeterie.casino.table.RouletteTableEntity;
import fr.lapapeterie.casino.table.TableKind;
import fr.minevegas.casino.RouletteRenderGeometry;
import fr.lapapeterie.casino.table.RouletteWheel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraftforge.registries.ForgeRegistries;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;

/** Rendu de la grande table de roulette : tapis de mise, jetons posés et roue MineVegas qui tourne en direct. */
final class RouletteDraw {
    private RouletteDraw() {}

    static final ResourceLocation BOARD = new ResourceLocation(CasinoMod.MODID, "textures/gui/roulette_board.png");
    private static final ResourceLocation BOARD_TABLE = new ResourceLocation(CasinoMod.MODID, "textures/gui/roulette_board_table.png");
    private static final ResourceLocation WHEEL = new ResourceLocation("roulettecasino", "textures/entity/roulette_wheel.png");
    private static final float S = TableKind.SCALE;
    /** Centre de la roue sur la table (pixels) et agrandissement de la roue MineVegas. */
    static final float WX = 10, WZ = 16, WS = 1.45f;

    static void table(BigTableRenderer r, RouletteTableEntity t, PoseStack ps, MultiBufferSource buf, int light, float pt) {
        board(ps, buf, light);
        RouletteCamera.seen(t.getBlockPos());
        // jetons, regroupés par case
        java.util.Map<Long, int[]> spots = new java.util.LinkedHashMap<>();
        java.util.Map<Long, float[]> pos = new java.util.HashMap<>();
        for (RouletteTableEntity.Bet b : t.bets) {
            int[] c = spots.computeIfAbsent(b.mask, k -> new int[8]);
            for (int i = 0; i < 8; i++) c[i] += b.chips[i];
            pos.put(b.mask, new float[]{b.x, b.y});
        }
        spots.forEach((mask, c) -> {
            float[] p = pos.get(mask);
            float x = RouletteLayout.TX0 + p[0] * RouletteLayout.K, z = RouletteLayout.TZ0 - p[1] * RouletteLayout.K;
            float y = 13.06f;
            for (int i = 7; i >= 0; i--) {
                if (c[i] <= 0) continue;
                int n = Math.min(c[i], 10);
                r.chipStack(ps, buf, i, n, x, y, z, 0.95f, light);
                y += n * 0.4f;
            }
        });
        // roue
        long gt = t.getLevel() == null ? 0 : t.getLevel().getGameTime();
        double el = t.phase == RouletteTableEntity.SPINNING ? gt + pt - t.spinStart : RouletteWheel.SPIN + 40;
        ps.pushPose();
        ps.translate(WX, 13, -WZ);
        ps.scale(1 / S, 1, 1 / S);
        ps.scale(16 * WS, 16 * WS, 16 * WS);
        ps.translate(0, -11.5f / 16, 0);
        wheel(ps, buf, light, t.rest, t.number, el);
        ps.popPose();
    }

    private static void board(PoseStack ps, MultiBufferSource buf, int light) {
        VertexConsumer vc = buf.getBuffer(RenderType.entityTranslucent(BOARD_TABLE));
        Matrix4f m = ps.last().pose();
        Matrix3f n = ps.last().normal();
        float x0 = RouletteLayout.TX0, x1 = x0 + RouletteLayout.W * RouletteLayout.K;
        float zb = RouletteLayout.TZ0, zf = zb - RouletteLayout.H * RouletteLayout.K, y = 13.03f;
        float[][] v = {{x0, zb, 0, 0}, {x0, zf, 0, 1}, {x1, zf, 1, 1}, {x1, zb, 1, 0}};
        for (float[] p : v)
            vc.vertex(m, p[0], y, -p[1]).color(255, 255, 255, 255).uv(p[2], p[3]).overlayCoords(OverlayTexture.NO_OVERLAY)
                    .uv2(light).normal(n, 0, 1, 0).endVertex();
    }

    // -------------------------------------------------------------------- roue

    private static List<BakedQuad>[] bowl;
    private static int[][] bowlOffset;
    private static boolean bowlTried;

    private static final ResourceLocation DISC = new ResourceLocation(CasinoMod.MODID, "textures/gui/roulette_wheel.png");
    private static final ResourceLocation GOLD = new ResourceLocation("minecraft", "textures/block/gold_block.png");
    private static final float DR = 9.4f, DY = 13.4f;

    /** Repère : 1 unité = 1 bloc, origine au centre de la roue (comme le rendu MineVegas). */
    static void wheel(PoseStack ps, MultiBufferSource buf, int light, float rest, int number, double t) {
        rim(ps, buf, light);
        double w = number < 0 ? rest : RouletteWheel.wheel(rest, number, t);
        ps.pushPose();
        ps.mulPose(new Quaternionf().rotationY((float) w));
        VertexConsumer vc = buf.getBuffer(RenderType.entityCutout(DISC));
        Matrix4f m = ps.last().pose();
        Matrix3f n = ps.last().normal();
        float r = DR / 16, y = DY / 16;
        float[][] v = {{-r, -r, 0, 0}, {-r, r, 0, 1}, {r, r, 1, 1}, {r, -r, 1, 0}};
        for (float[] p : v)
            vc.vertex(m, p[0], y, p[1]).color(255, 255, 255, 255).uv(p[2], p[3]).overlayCoords(OverlayTexture.NO_OVERLAY)
                    .uv2(light).normal(n, 0, 1, 0).endVertex();
        VertexConsumer gold = buf.getBuffer(RenderType.entityCutout(GOLD));
        box(ps, gold, light, -0.8f, DY, -0.8f, 0.8f, DY + 2.6f, 0.8f);
        box(ps, gold, light, -0.3f, DY + 2.6f, -0.3f, 0.3f, DY + 3.4f, 0.3f);
        box(ps, gold, light, -2.6f, DY + 1.8f, -0.25f, 2.6f, DY + 2.3f, 0.25f);
        box(ps, gold, light, -0.25f, DY + 1.8f, -2.6f, 0.25f, DY + 2.3f, 2.6f);
        ps.popPose();
        if (number < 0) return;
        double[] b = RouletteWheel.ball(rest, number, t);
        double rad = 6.7 + (9.0 - 6.7) * b[1], h = DY + 0.5 + 0.5 * b[1] + 1.2 * b[2];
        ps.pushPose();
        ps.translate(rad * Math.sin(b[0]) / 16, h / 16, -rad * Math.cos(b[0]) / 16);
        ps.mulPose(new Quaternionf().rotationXYZ((float) (b[0] * 3), 0, (float) (b[0] * 2)));
        mesh(ps, buf.getBuffer(RenderType.entityCutout(WHEEL)), RouletteRenderGeometry.ball(), light);
        ps.popPose();
    }

    private static final ResourceLocation WOOD = new ResourceLocation("roulettecasino", "textures/block/furniture_wood.png");

    /** Cuvette en bois autour du plateau : paroi intérieure, rebord et flanc extérieur. */
    private static void rim(PoseStack ps, MultiBufferSource buf, int light) {
        VertexConsumer vc = buf.getBuffer(RenderType.entityCutoutNoCull(WOOD));
        Matrix4f m = ps.last().pose();
        Matrix3f n = ps.last().normal();
        float ri = (DR + 0.1f) / 16, ro = (DR + 2.4f) / 16, yb = 11.5f / 16, yt = (DY + 1.3f) / 16, yf = (DY - 0.05f) / 16;
        int seg = 48;
        for (int i = 0; i < seg; i++) {
            double a0 = 2 * Math.PI * i / seg, a1 = 2 * Math.PI * (i + 1) / seg;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            float u0 = (float) i / seg * 4 % 1, u1 = u0 + 4f / seg;
            // paroi intérieure
            quad(vc, m, n, light, ri * c0, yf, ri * s0, ri * c1, yf, ri * s1, ri * c1, yt, ri * s1, ri * c0, yt, ri * s0, u0, u1, -c0, 0, -s0);
            // rebord
            quad(vc, m, n, light, ri * c0, yt, ri * s0, ri * c1, yt, ri * s1, ro * c1, yt, ro * s1, ro * c0, yt, ro * s0, u0, u1, 0, 1, 0);
            // flanc
            quad(vc, m, n, light, ro * c0, yt, ro * s0, ro * c1, yt, ro * s1, ro * c1, yb, ro * s1, ro * c0, yb, ro * s0, u0, u1, c0, 0, s0);
        }
    }

    private static void quad(VertexConsumer vc, Matrix4f m, Matrix3f n, int light, float x0, float y0, float z0, float x1, float y1, float z1,
                             float x2, float y2, float z2, float x3, float y3, float z3, float u0, float u1, float nx, float ny, float nz) {
        float[][] p = {{x0, y0, z0, u0, 1}, {x1, y1, z1, u1, 1}, {x2, y2, z2, u1, 0.8f}, {x3, y3, z3, u0, 0.8f}};
        for (float[] v : p)
            vc.vertex(m, v[0], v[1], v[2]).color(255, 255, 255, 255).uv(v[3], v[4]).overlayCoords(OverlayTexture.NO_OVERLAY)
                    .uv2(light).normal(n, nx, ny, nz).endVertex();
    }

    private static void box(PoseStack ps, VertexConsumer vc, int light, float x0, float y0, float z0, float x1, float y1, float z1) {
        Matrix4f m = ps.last().pose();
        Matrix3f n = ps.last().normal();
        x0 /= 16; y0 /= 16; z0 /= 16; x1 /= 16; y1 /= 16; z1 /= 16;
        float[][] f = {
                {x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, 0, 1, 0},
                {x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, 0, -1, 0},
                {x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0, 0, 0, -1},
                {x1, y0, z1, x1, y1, z1, x0, y1, z1, x0, y0, z1, 0, 0, 1},
                {x0, y0, z1, x0, y1, z1, x0, y1, z0, x0, y0, z0, -1, 0, 0},
                {x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1, 1, 0, 0}};
        float[][] uv = {{0, 1}, {0, 0}, {1, 0}, {1, 1}};
        for (float[] q : f)
            for (int i = 0; i < 4; i++)
                vc.vertex(m, q[i * 3], q[i * 3 + 1], q[i * 3 + 2]).color(255, 255, 255, 255).uv(uv[i][0] * 0.25f, uv[i][1] * 0.25f)
                        .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, q[12], q[13], q[14]).endVertex();
    }

    private static void mesh(PoseStack ps, VertexConsumer vc, float[] d, int light) {
        Matrix4f m = ps.last().pose();
        Matrix3f n = ps.last().normal();
        for (int q = 0; q + 23 <= d.length; q += 23) {
            for (int i = 0; i < 4; i++) {
                int o = q + i * 5;
                vc.vertex(m, d[o] / 16, d[o + 1] / 16, d[o + 2] / 16).color(255, 255, 255, 255).uv(d[o + 3], d[o + 4])
                        .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, d[q + 20], d[q + 21], d[q + 22]).endVertex();
            }
        }
    }

    /** Cuvette fixe de la roue, reprise du modèle de bloc MineVegas (sans son meuble). */
    @SuppressWarnings("unchecked")
    private static void drawBowl(PoseStack ps, MultiBufferSource buf, int light) {
        if (!bowlTried) {
            bowlTried = true;
            try { loadBowl(); } catch (Throwable e) { bowl = null; }
        }
        if (bowl == null) return;
        VertexConsumer vc = buf.getBuffer(RenderType.entityCutout(InventoryMenu.BLOCK_ATLAS));
        for (int p = 0; p < 4; p++) {
            ps.pushPose();
            ps.translate(bowlOffset[p][0] - 1, 0, bowlOffset[p][1] - 1);
            for (BakedQuad q : bowl[p]) vc.putBulkData(ps.last(), q, 1, 1, 1, light, OverlayTexture.NO_OVERLAY);
            ps.popPose();
        }
    }

    @SuppressWarnings("unchecked")
    private static void loadBowl() {
        Block block = ForgeRegistries.BLOCKS.getValue(new ResourceLocation("roulettecasino", "roulette_table"));
        if (block == null) return;
        Property<?> part = block.getStateDefinition().getProperty("part");
        if (!(part instanceof IntegerProperty ip)) return;
        List<BakedQuad>[] out = new List[4];
        int[][] off = new int[4][2];
        var br = Minecraft.getInstance().getBlockRenderer();
        for (int p = 0; p < 4; p++) {
            BlockState st = block.defaultBlockState().setValue(ip, p);
            var model = br.getBlockModel(st);
            List<BakedQuad> all = new ArrayList<>();
            for (Direction d : Direction.values()) all.addAll(model.getQuads(st, d, RandomSource.create(42)));
            all.addAll(model.getQuads(st, null, RandomSource.create(42)));
            int best = -1;
            for (int o = 0; o < 4; o++) {
                int dx = o & 1, dz = o >> 1;
                List<BakedQuad> keep = new ArrayList<>();
                for (BakedQuad q : all) if (inBowl(q, dx, dz)) keep.add(q);
                if (keep.size() > best) { best = keep.size(); out[p] = keep; off[p][0] = dx; off[p][1] = dz; }
            }
        }
        bowl = out;
        bowlOffset = off;
    }

    /** Vrai si toute la face est dans la cuvette : au-dessus du plateau et à moins de 14 px du centre. */
    private static boolean inBowl(BakedQuad q, int dx, int dz) {
        int[] v = q.getVertices();
        int stride = v.length / 4;
        for (int i = 0; i < 4; i++) {
            float x = Float.intBitsToFloat(v[i * stride]) + dx - 1, y = Float.intBitsToFloat(v[i * stride + 1]),
                    z = Float.intBitsToFloat(v[i * stride + 2]) + dz - 1;
            if (y < 10.5f / 16 || x * x + z * z > (14f / 16) * (14f / 16)) return false;
        }
        return true;
    }
}
