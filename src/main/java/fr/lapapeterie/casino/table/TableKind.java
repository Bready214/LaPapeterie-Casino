package fr.lapapeterie.casino.table;

/** Forme et taille des grandes tables. */
public enum TableKind {
    /** Demi-lune 6 × 4 blocs, croupier au fond. */
    BLACKJACK(6, 4, 4),
    /** Ovale 8 × 4 blocs, 6 joueurs. */
    POKER(8, 4, 6),
    /** Table rectangulaire 8 × 4 blocs, roue au bout, 8 joueurs. */
    ROULETTE(8, 4, 8);

    /** Agrandissement du dessin de la table (dessinée à l'origine sur 3 × 2 / 4 × 2 blocs). */
    public static final float SCALE = 2f;

    public final int width, depth, seats;
    /** Colonne du bloc maître (celui qui porte l'entité), sur la rangée avant. */
    public final int masterX;

    TableKind(int width, int depth, int seats) {
        this.width = width;
        this.depth = depth;
        this.seats = seats;
        this.masterX = (width - 1) / 2;
    }

    public int masterPart() { return masterX; }
}
