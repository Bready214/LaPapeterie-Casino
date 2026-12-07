package fr.lapapeterie.casino.table;

/**
 * Roue européenne (ordre réel des numéros) et son animation, calculée de la même façon par le serveur
 * et par le client : la roue ralentit, la bille tourne en sens inverse puis tombe dans la case du numéro tiré.
 */
public final class RouletteWheel {
    private RouletteWheel() {}

    public static final int[] ORDER = {0, 32, 15, 19, 4, 21, 2, 25, 17, 34, 6, 27, 13, 36, 11, 30, 8, 23, 10, 5, 24, 16,
            33, 1, 20, 14, 31, 9, 22, 18, 29, 7, 28, 12, 35, 3, 26};
    public static final double STEP = 2 * Math.PI / 37;
    /** Durée de la rotation de la roue et instant où la bille se pose, en ticks. */
    public static final int SPIN = 170, BALL = 130;

    public static double pocketAngle(int number) {
        for (int i = 0; i < 37; i++) if (ORDER[i] == number) return i * STEP;
        return 0;
    }

    /** Tour total de la roue pendant le lancer (3 tours et un reste qui dépend du numéro). */
    public static double turn(int number) { return 6 * Math.PI + (number * 1.7) % (2 * Math.PI); }

    /** Angle de la roue t ticks après le lancer. */
    public static double wheel(double rest, int number, double t) {
        double tt = Math.max(0, Math.min(SPIN, t));
        double v = 2 * turn(number) / SPIN;
        return rest + v * (tt - tt * tt / (2.0 * SPIN));
    }

    /** Angle « monde » de la bille, sa distance au centre (0..1 : 1 = piste, 0 = case) et son rebond. */
    public static double[] ball(double rest, int number, double t) {
        double w = wheel(rest, number, t);
        double k = Math.max(0, 1 - t / BALL);
        double angle = pocketAngle(number) - w + 2 * Math.PI * 7 * k * k;
        double fall = t < BALL * 0.7 ? 1 : t >= BALL ? 0 : 1 - smooth((t - BALL * 0.7) / (BALL * 0.3));
        double bounce = t >= BALL * 0.7 && t < BALL + 10 ? Math.abs(Math.sin((t - BALL * 0.7) * 0.6)) * Math.max(0, 1 - (t - BALL * 0.7) / (BALL * 0.3 + 10)) : 0;
        return new double[]{angle, fall, bounce};
    }

    private static double smooth(double x) { x = Math.max(0, Math.min(1, x)); return x * x * (3 - 2 * x); }
}
