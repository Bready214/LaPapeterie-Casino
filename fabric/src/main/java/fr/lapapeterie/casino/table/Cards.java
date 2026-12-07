package fr.lapapeterie.casino.table;

import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.List;

/** Cartes codées 0..51 : couleur = c / 13 (pique, cœur, carreau, trèfle), rang = c % 13 (0 = As ... 12 = Roi). */
public final class Cards {
    private Cards() {}

    public static int rank(int c) { return c % 13; }
    public static int suit(int c) { return c / 13; }

    public static List<Integer> shoe(int decks, RandomSource rnd) {
        List<Integer> l = new ArrayList<>(52 * decks);
        for (int d = 0; d < decks; d++) for (int c = 0; c < 52; c++) l.add(c);
        for (int i = l.size() - 1; i > 0; i--) {
            int j = rnd.nextInt(i + 1);
            int t = l.get(i); l.set(i, l.get(j)); l.set(j, t);
        }
        return l;
    }

    private static final String[] RANKS = {"A", "2", "3", "4", "5", "6", "7", "8", "9", "10", "V", "D", "R"};
    private static final String[] SUITS = {"♠", "♥", "♦", "♣"};

    public static String name(int c) { return RANKS[rank(c)] + SUITS[suit(c)]; }
}
