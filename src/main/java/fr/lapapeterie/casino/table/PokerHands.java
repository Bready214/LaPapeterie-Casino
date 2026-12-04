package fr.lapapeterie.casino.table;

import java.util.Arrays;
import java.util.List;

/** Évaluation des mains de Texas Hold'em (meilleure combinaison de 5 cartes parmi 7). */
public final class PokerHands {
    private PokerHands() {}

    public static final String[] NAMES = {"Hauteur", "Paire", "Double paire", "Brelan", "Quinte",
            "Couleur", "Full", "Carré", "Quinte flush"};

    public static int category(long score) { return (int) (score >> 20); }

    public static String name(long score) { return NAMES[category(score)]; }

    public static long best(List<Integer> cards) {
        int n = cards.size();
        long best = -1;
        int[] five = new int[5];
        for (int a = 0; a < n; a++) for (int b = a + 1; b < n; b++) for (int c = b + 1; c < n; c++)
            for (int d = c + 1; d < n; d++) for (int e = d + 1; e < n; e++) {
                five[0] = cards.get(a); five[1] = cards.get(b); five[2] = cards.get(c);
                five[3] = cards.get(d); five[4] = cards.get(e);
                best = Math.max(best, eval5(five));
            }
        return best;
    }

    private static int hi(int card) {
        int r = Cards.rank(card);
        return r == 0 ? 14 : r + 1;
    }

    static long eval5(int[] c) {
        int[] r = new int[5];
        boolean flush = true;
        for (int i = 0; i < 5; i++) {
            r[i] = hi(c[i]);
            if (Cards.suit(c[i]) != Cards.suit(c[0])) flush = false;
        }
        Arrays.sort(r);
        // de la plus forte à la plus faible
        for (int i = 0; i < 2; i++) { int t = r[i]; r[i] = r[4 - i]; r[4 - i] = t; }
        boolean straight = false;
        int top = r[0];
        if (r[0] - r[4] == 4 && distinct(r)) straight = true;
        if (r[0] == 14 && r[1] == 5 && r[2] == 4 && r[3] == 3 && r[4] == 2) { straight = true; top = 5; }
        if (straight && flush) return score(8, top);
        if (straight) return score(4, top);

        int[] count = new int[15];
        for (int v : r) count[v]++;
        // ordre : par nombre d'exemplaires puis par rang
        Integer[] order = new Integer[5];
        for (int i = 0; i < 5; i++) order[i] = r[i];
        Arrays.sort(order, (x, y) -> count[x] != count[y] ? count[y] - count[x] : y - x);
        int[] k = new int[5];
        for (int i = 0; i < 5; i++) k[i] = order[i];
        int maxCount = count[k[0]];
        int second = count[k[maxCount]];
        int cat;
        if (maxCount == 4) cat = 7;
        else if (maxCount == 3 && second == 2) cat = 6;
        else if (flush) cat = 5;
        else if (maxCount == 3) cat = 3;
        else if (maxCount == 2 && second == 2) cat = 2;
        else if (maxCount == 2) cat = 1;
        else cat = 0;
        if (cat == 5) return score(5, r[0], r[1], r[2], r[3], r[4]);
        return score(cat, k[0], k[1], k[2], k[3], k[4]);
    }

    private static boolean distinct(int[] r) {
        for (int i = 1; i < 5; i++) if (r[i] == r[i - 1]) return false;
        return true;
    }

    private static long score(int cat, int... kick) {
        long s = cat;
        for (int i = 0; i < 5; i++) s = (s << 4) | (i < kick.length ? kick[i] : 0);
        return s;
    }
}
