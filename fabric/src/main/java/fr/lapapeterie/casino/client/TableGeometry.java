package fr.lapapeterie.casino.client;

import fr.lapapeterie.casino.table.TableKind;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Géométrie des grandes tables, construite une fois à partir d'un masque au pixel près.
 * Repère local en pixels : x vers la droite (0..largeur×16), z de l'avant (joueurs) vers le fond, y vers le haut.
 */
public final class TableGeometry {
    public record Tex(ResourceLocation loc, float u0, float v0, float u1, float v1, int tile) {
        static Tex of(String path, int tile) { return new Tex(new ResourceLocation("roulettecasino", "textures/" + path + ".png"), 0, 0, 1, 1, tile); }
    }

    /** Un quadrilatère : 4 sommets (x, y, z, u, v), normale, couleur ARGB, pleine lumière ou non. */
    public record Quad(Tex tex, float[] v, float nx, float ny, float nz, int color, boolean glow) {}

    static final Tex FELT = new Tex(new ResourceLocation("roulettecasino", "textures/gui/floating_felt.png"), 0, 0, 0.5f, 0.5f, 32);
    static final Tex WOOD = Tex.of("block/furniture_wood", 32);
    static final Tex WOOD_SIDE = Tex.of("block/bj_side", 16);
    static final Tex BLACK = Tex.of("block/furniture_black", 32);
    static final Tex LEATHER = Tex.of("block/bj_leather", 16);
    static final Tex BRASS = Tex.of("block/furniture_brass", 32);
    static final Tex GOLD = Tex.of("block/gold", 16);
    static final Tex WHITE = Tex.of("block/ivory", 16);

    private static final Map<TableKind, List<Quad>> CACHE = new EnumMap<>(TableKind.class);

    public static List<Quad> of(TableKind kind) {
        return CACHE.computeIfAbsent(kind, k -> k == TableKind.BLACKJACK ? blackjack() : k == TableKind.ROULETTE ? roulette() : poker());
    }

    // ------------------------------------------------------------------ masques

    private static boolean[][] blackjackMask() {
        int w = 48, d = 32;
        boolean[][] m = new boolean[w][d];
        for (int x = 0; x < w; x++) for (int z = 0; z < d; z++) {
            double dx = (x + 0.5 - 24) / 24.0, dz = (d - (z + 0.5)) / 31.0;
            m[x][z] = dx * dx + dz * dz <= 1.0;
        }
        return m;
    }

    private static boolean[][] pokerMask() {
        int w = 64, d = 32;
        boolean[][] m = new boolean[w][d];
        for (int x = 0; x < w; x++) for (int z = 0; z < d; z++) {
            double cx = Math.max(16, Math.min(48, x + 0.5));
            double dx = x + 0.5 - cx, dz = z + 0.5 - 16;
            m[x][z] = dx * dx + dz * dz <= 15.8 * 15.8;
        }
        return m;
    }

    /** Distance (en pixels, 4-voisinage) jusqu'au bord du masque. */
    private static int[][] dist(boolean[][] m) {
        int w = m.length, d = m[0].length;
        int[][] r = new int[w][d];
        for (int x = 0; x < w; x++) for (int z = 0; z < d; z++) r[x][z] = m[x][z] ? Integer.MAX_VALUE : -1;
        boolean changed = true;
        for (int level = 0; changed; level++) {
            changed = false;
            for (int x = 0; x < w; x++) for (int z = 0; z < d; z++) {
                if (r[x][z] != Integer.MAX_VALUE) continue;
                if (edgeAt(r, x, z, level)) { r[x][z] = level; changed = true; }
            }
            if (!changed) {
                for (int x = 0; x < w; x++) for (int z = 0; z < d; z++) if (r[x][z] == Integer.MAX_VALUE) { changed = true; break; }
            }
        }
        return r;
    }

    private static boolean edgeAt(int[][] r, int x, int z, int level) {
        int[][] n = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int[] o : n) {
            int a = x + o[0], b = z + o[1];
            int v = a < 0 || b < 0 || a >= r.length || b >= r[0].length ? -1 : r[a][b];
            if (v == level - 1 || (level == 0 && v == -1)) return true;
        }
        return false;
    }

    private interface Sel { boolean in(int x, int z); }

    // ------------------------------------------------------------- briques

    private static final class B {
        final List<Quad> q = new ArrayList<>();
        final int w, d;
        B(int w, int d) { this.w = w; this.d = d; }

        /** Dessus d'une zone, découpé en bandes (une par rangée et par tuile de texture). */
        void top(Sel s, float y, Tex t, int color, boolean glow) {
            for (int z = 0; z < d; z++) {
                int x = 0;
                while (x < w) {
                    if (!s.in(x, z)) { x++; continue; }
                    int x0 = x;
                    while (x < w && s.in(x, z) && (x == x0 || x % t.tile() != 0)) x++;
                    quadH(x0, x, z, z + 1, y, t, color, glow, true);
                }
            }
        }

        void bottom(Sel s, float y, Tex t, int color) {
            for (int z = 0; z < d; z++) {
                int x = 0;
                while (x < w) {
                    if (!s.in(x, z)) { x++; continue; }
                    int x0 = x;
                    while (x < w && s.in(x, z) && (x == x0 || x % t.tile() != 0)) x++;
                    quadH(x0, x, z, z + 1, y, t, color, false, false);
                }
            }
        }

        /** Faces verticales au bord d'une zone, de y0 à y1. */
        void sides(Sel s, float y0, float y1, Tex t, int color, boolean glow, float out) {
            for (int x = 0; x < w; x++) for (int z = 0; z < d; z++) {
                if (!s.in(x, z)) continue;
                if (x == 0 || !s.in(x - 1, z)) side(x - out, z, x - out, z + 1, y0, y1, -1, 0, t, color, glow, z);
                if (x == w - 1 || !s.in(x + 1, z)) side(x + 1 + out, z + 1, x + 1 + out, z, y0, y1, 1, 0, t, color, glow, z);
                if (z == 0 || !s.in(x, z - 1)) side(x + 1, z - out, x, z - out, y0, y1, 0, -1, t, color, glow, x);
                if (z == d - 1 || !s.in(x, z + 1)) side(x, z + 1 + out, x + 1, z + 1 + out, y0, y1, 0, 1, t, color, glow, x);
            }
        }

        void quadH(float x0, float x1, float z0, float z1, float y, Tex t, int color, boolean glow, boolean up) {
            float ts = t.tile();
            float uA = lerp(t.u0(), t.u1(), mod(x0, ts) / ts), uB = lerp(t.u0(), t.u1(), (mod(x0, ts) + (x1 - x0)) / ts);
            float vA = lerp(t.v0(), t.v1(), mod(z0, ts) / ts), vB = lerp(t.v0(), t.v1(), (mod(z0, ts) + (z1 - z0)) / ts);
            if (up) {
                q.add(new Quad(t, new float[]{x0, y, z0, uA, vA, x0, y, z1, uA, vB, x1, y, z1, uB, vB, x1, y, z0, uB, vA}, 0, 1, 0, color, glow));
            } else {
                q.add(new Quad(t, new float[]{x0, y, z0, uA, vA, x1, y, z0, uB, vA, x1, y, z1, uB, vB, x0, y, z1, uA, vB}, 0, -1, 0, color, glow));
            }
        }

        void side(float xa, float za, float xb, float zb, float y0, float y1, float nx, float nz, Tex t, int color, boolean glow, int along) {
            float ts = t.tile();
            float u0 = lerp(t.u0(), t.u1(), mod(along, ts) / ts), u1 = lerp(t.u0(), t.u1(), (mod(along, ts) + 1) / ts);
            float v0 = lerp(t.v0(), t.v1(), (16 - y1) / 16f), v1 = lerp(t.v0(), t.v1(), (16 - y0) / 16f);
            q.add(new Quad(t, new float[]{xa, y1, za, u0, v0, xa, y0, za, u0, v1, xb, y0, zb, u1, v1, xb, y1, zb, u1, v0}, nx, 0, nz, color, glow));
        }

        /** Pavé plein (pieds, socles). */
        void box(float x0, float y0, float z0, float x1, float y1, float z1, Tex t, int color) {
            int ix0 = Math.round(x0), ix1 = Math.round(x1), iz0 = Math.round(z0), iz1 = Math.round(z1);
            Sel s = (x, z) -> x >= ix0 && x < ix1 && z >= iz0 && z < iz1;
            top(s, y1, t, color, false);
            bottom(s, y0, t, color);
            sides(s, y0, y1, t, color, false, 0);
        }
    }

    private static float lerp(float a, float b, float t) { return a + (b - a) * t; }

    private static float mod(float a, float m) { return ((a % m) + m) % m; }

    // -------------------------------------------------------------- tables

    private static List<Quad> blackjack() {
        boolean[][] m = blackjackMask();
        int[][] dd = dist(m);
        B b = new B(48, 32);
        int white = 0xFFFFFFFF;
        Sel inside = (x, z) -> m[x][z];
        Sel rim = (x, z) -> m[x][z] && dd[x][z] < 3;
        Sel felt = (x, z) -> m[x][z] && dd[x][z] >= 3;
        Sel body = (x, z) -> m[x][z] && dd[x][z] >= 6;
        Sel foot = (x, z) -> m[x][z] && dd[x][z] == 3 && z < 22;
        // plateau
        b.top(rim, 14.5f, WOOD, white, false);
        b.sides(inside, 11, 14.5f, WOOD, white, false, 0);
        b.top(felt, 13, FELT, white, false);
        b.sides(felt, 13, 14.5f, WOOD, white, false, 0); // marche intérieure du boudin
        b.bottom(inside, 11, WOOD, 0xFFB0B0B0);
        // pied
        b.sides(body, 0, 11, WOOD_SIDE, white, false, 0);
        b.bottom(body, 0.01f, WOOD_SIDE, white);
        // repose-pieds en laiton, à l'avant
        b.top(foot, 3.5f, BRASS, white, false);
        b.bottom(foot, 2.5f, BRASS, white);
        b.sides(foot, 2.5f, 3.5f, BRASS, white, false, 0);
        for (int x : new int[]{10, 24, 38}) {
            for (int z = 0; z < 32; z++) {
                if (m[x][z] && dd[x][z] == 3 && z < 22) { b.box(x, 0, z, x + 1, 2.5f, z + 1, BRASS, white); break; }
            }
        }
        return b.q;
    }

    private static List<Quad> poker() {
        boolean[][] m = pokerMask();
        int[][] dd = dist(m);
        B b = new B(64, 32);
        int white = 0xFFFFFFFF, dark = 0xFF3A3A40, purple = 0xFFB040FF;
        Sel inside = (x, z) -> m[x][z];
        Sel rim = (x, z) -> m[x][z] && dd[x][z] < 4;
        Sel felt = (x, z) -> m[x][z] && dd[x][z] >= 4;
        Sel led = (x, z) -> m[x][z] && dd[x][z] == 4;
        Sel apron = (x, z) -> m[x][z] && dd[x][z] >= 7;
        // boudin en cuir noir
        b.top(rim, 15, LEATHER, dark, false);
        b.sides(inside, 11, 15, LEATHER, dark, false, 0);
        b.sides(felt, 13, 15, LEATHER, dark, false, 0);
        // tapis noir + bande LED violette
        b.top((x, z) -> felt.in(x, z) && !led.in(x, z), 13, BLACK, white, false);
        b.top(led, 13, BLACK, purple, true);
        b.sides(inside, 12, 12.8f, BLACK, purple, true, 0.02f);
        b.bottom(inside, 11, BLACK, white);
        // tablier et deux pieds-colonnes sur socle métallique
        b.sides(apron, 9, 11, BLACK, white, false, 0);
        b.bottom(apron, 9, BLACK, white);
        for (int cx : new int[]{16, 48}) {
            b.box(cx - 4, 1, 12, cx + 4, 9, 20, BLACK, white);
            b.box(cx - 7, 0, 9, cx + 7, 1, 23, BRASS, 0xFFD8D8E0);
        }
        return b.q;
    }

    private static boolean[][] rouletteMask() {
        int w = 64, d = 32, r = 7;
        boolean[][] m = new boolean[w][d];
        for (int x = 0; x < w; x++) for (int z = 0; z < d; z++) {
            double cx = Math.max(r, Math.min(w - r, x + 0.5)), cz = Math.max(r, Math.min(d - r, z + 0.5));
            double dx = x + 0.5 - cx, dz = z + 0.5 - cz;
            m[x][z] = dx * dx + dz * dz <= r * r;
        }
        return m;
    }

    /** Table de roulette : grand rectangle arrondi, boudin de cuir noir, tapis sombre, pieds-colonnes. */
    private static List<Quad> roulette() {
        boolean[][] m = rouletteMask();
        int[][] dd = dist(m);
        B b = new B(64, 32);
        int white = 0xFFFFFFFF, dark = 0xFF2E2E33, felt = 0xFF5A5A62;
        Sel inside = (x, z) -> m[x][z];
        Sel rim = (x, z) -> m[x][z] && dd[x][z] < 4;
        Sel top = (x, z) -> m[x][z] && dd[x][z] >= 4;
        Sel apron = (x, z) -> m[x][z] && dd[x][z] >= 7;
        b.top(rim, 15, LEATHER, dark, false);
        b.sides(inside, 11, 15, LEATHER, dark, false, 0);
        b.sides(top, 13, 15, LEATHER, dark, false, 0);
        b.top(top, 13, FELT, felt, false);
        b.bottom(inside, 11, BLACK, white);
        b.sides(apron, 9, 11, BLACK, white, false, 0);
        b.bottom(apron, 9, BLACK, white);
        for (int cx : new int[]{14, 50}) {
            b.box(cx - 4, 1, 12, cx + 4, 9, 20, BLACK, white);
            b.box(cx - 7, 0, 9, cx + 7, 1, 23, BRASS, 0xFFD8D8E0);
        }
        return b.q;
    }
}
