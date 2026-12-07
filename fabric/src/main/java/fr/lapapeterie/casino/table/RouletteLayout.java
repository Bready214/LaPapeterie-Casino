package fr.lapapeterie.casino.table;

import org.jetbrains.annotations.Nullable;

/**
 * Tapis de roulette européenne, en « unités » : 0 à gauche, 12 colonnes de 3 numéros (1 unité de large,
 * 1,3 de haut), « 2 to 1 » à droite, douzaines puis chances simples en bas. Partagé par le serveur
 * (lecture des mises), l'écran de mise et le rendu sur la table.
 */
public final class RouletteLayout {
    private RouletteLayout() {}

    public static final float W = 14, H = 5.4f, CH = 1.3f, DY = 3.9f, OY = 4.65f;
    /** Placement du tapis sur la table (pixels de la table) : x = TX0 + u·K, z = TZ0 − v·K. */
    public static final float TX0 = 19.5f, TZ0 = 23.6f, K = 2.8f;
    private static final float TX = 0.2f, TY = 0.24f;
    private static final boolean[] RED = new boolean[37];
    static {
        for (int n : new int[]{1, 3, 5, 7, 9, 12, 14, 16, 18, 19, 21, 23, 25, 27, 30, 32, 34, 36}) RED[n] = true;
    }

    public static boolean red(int n) { return n > 0 && n < 37 && RED[n]; }

    /** Mise possible : les numéros couverts et l'endroit où l'on pose les jetons. */
    public record Spot(long mask, float x, float y) {}

    public static int number(int col, int row) { return 3 * col + 3 - row; }

    /** Somme rendue (mise comprise) pour 1 € misé : plein 36, cheval 18, transversale 12, carré 9, sixain 6, douzaine 3, simple 2. */
    public static int multiplier(long mask) { return 36 / Math.max(1, Long.bitCount(mask)); }

    public static boolean covers(long mask, int n) { return (mask >>> n & 1) != 0; }

    /** Rectangle (u0, v0, u1, v1) de la case d'un numéro. */
    public static float[] cell(int n) {
        if (n == 0) return new float[]{0.35f, 0, 1, DY};
        int col = (n - 1) / 3, row = 2 - (n - 1) % 3;
        return new float[]{1 + col, row * CH, 2 + col, (row + 1) * CH};
    }

    private static long m(int... ns) { long r = 0; for (int n : ns) r |= 1L << n; return r; }

    private static long street(int col) { return m(number(col, 0), number(col, 1), number(col, 2)); }

    private static long where(java.util.function.IntPredicate p) {
        long r = 0;
        for (int n = 1; n <= 36; n++) if (p.test(n)) r |= 1L << n;
        return r;
    }

    @Nullable
    public static Spot hit(float x, float y) {
        if (x < 0 || y < 0 || x > W || y > H) return null;
        if (x >= 1 - TX && x < 13 && y < DY + 0.15f) return grid(x, y);
        if (x < 1 && y < DY) return new Spot(m(0), 0.62f, DY / 2);
        if (x >= 13 && y < DY) {
            int r = Math.min(2, (int) (y / CH));
            return new Spot(where(n -> (n - 1) % 3 == 2 - r), 13.5f, (r + 0.5f) * CH);
        }
        if (x >= 1 && x < 13 && y >= DY && y < OY) {
            int dz = Math.min(2, (int) ((x - 1) / 4));
            return new Spot(where(n -> (n - 1) / 12 == dz), 3 + 4 * dz, (DY + OY) / 2);
        }
        if (x >= 1 && x < 13 && y >= OY) {
            int k = Math.min(5, (int) ((x - 1) / 2));
            long mask = switch (k) {
                case 0 -> where(n -> n <= 18);
                case 1 -> where(n -> n % 2 == 0);
                case 2 -> where(RouletteLayout::red);
                case 3 -> where(n -> !red(n));
                case 4 -> where(n -> n % 2 == 1);
                default -> where(n -> n >= 19);
            };
            return new Spot(mask, 2 + 2 * k, (OY + H) / 2);
        }
        return null;
    }

    private static Spot grid(float x, float y) {
        float fx = x - 1;
        int col = Math.max(0, Math.min(11, (int) Math.floor(fx)));
        int row = Math.max(0, Math.min(2, (int) Math.floor(y / CH)));
        float lx = fx - col, ly = y - row * CH;
        boolean L = lx < TX, R = lx > 1 - TX, T = ly < TY, B = ly > CH - TY;
        int gc = col + (R ? 1 : 0), gr = row + (B ? 1 : 0);
        if ((L || R) && (T || B)) {
            if (gr == 3) {
                if (gc == 0) return new Spot(m(0, 1, 2, 3), 1, DY);
                if (gc < 12) return new Spot(street(gc - 1) | street(gc), 1 + gc, DY);
                return new Spot(street(11), 12.5f, DY);
            }
            if (gr > 0) {
                if (gc == 0) return new Spot(m(0, number(0, gr - 1), number(0, gr)), 1, gr * CH);
                if (gc < 12) return new Spot(m(number(gc - 1, gr - 1), number(gc, gr - 1), number(gc - 1, gr), number(gc, gr)), 1 + gc, gr * CH);
                return new Spot(m(number(11, gr - 1), number(11, gr)), 12.5f, gr * CH);
            }
        }
        if (B && row == 2) return new Spot(street(col), 1.5f + col, DY);
        if (B) return new Spot(m(number(col, row), number(col, row + 1)), 1.5f + col, (row + 1) * CH);
        if (T && row > 0) return new Spot(m(number(col, row), number(col, row - 1)), 1.5f + col, row * CH);
        if (L) {
            if (col == 0) return new Spot(m(0, number(0, row)), 1, (row + 0.5f) * CH);
            return new Spot(m(number(col - 1, row), number(col, row)), 1 + col, (row + 0.5f) * CH);
        }
        if (R && col < 11) return new Spot(m(number(col, row), number(col + 1, row)), 2 + col, (row + 0.5f) * CH);
        return new Spot(m(number(col, row)), 1.5f + col, (row + 0.5f) * CH);
    }

    /** Nom de la mise, pour l'écran. */
    public static String name(long mask) {
        int c = Long.bitCount(mask);
        return switch (c) {
            case 1 -> "Plein " + Long.numberOfTrailingZeros(mask);
            case 2 -> "Cheval";
            case 3 -> "Transversale";
            case 4 -> "Carré";
            case 6 -> "Sixain";
            case 12 -> "Douzaine / colonne";
            case 18 -> "Chance simple";
            default -> "Mise";
        };
    }
}
