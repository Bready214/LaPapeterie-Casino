import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.*;

/**
 * Jetons ronds du casino, dessinés pour chaque niveau de qualité (16 à 512 px).
 * Couleurs reprises du jeton d'origine 16x16 (lapapeterie_quality/very_low) :
 * contour (4,1), corps (6,1), inserts (8,1), ombre des inserts (10,1), anneau (7,2), centre (6,5).
 * Usage : java tools/GenJetons.java .
 */
public class GenJetons {
    static final String[] LEVELS = {"very_low", "low", "medium", "high", "very_high", "ultra"};
    static final int[] SIZES = {16, 32, 64, 128, 256, 512};
    static final String[] VALUES = {"1", "5", "10", "25", "50", "100", "500", "1000"};

    public static void main(String[] a) throws Exception {
        Path res = Paths.get(a.length > 0 ? a[0] : ".", "src/main/resources");
        String rel = "assets/lapapeterie_casino/textures/item/";
        for (String v : VALUES) {
            BufferedImage src = ImageIO.read(res.resolve("lapapeterie_quality/very_low/" + rel + "jeton_" + v + ".png").toFile());
            int[] pal = {src.getRGB(4, 1), src.getRGB(6, 1), src.getRGB(8, 1), src.getRGB(10, 1), src.getRGB(7, 2), src.getRGB(6, 5)};
            for (int i = 0; i < LEVELS.length; i++) {
                BufferedImage img = draw(SIZES[i], pal);
                Path out = res.resolve("lapapeterie_quality/" + LEVELS[i] + "/" + rel + "jeton_" + v + ".png");
                Files.createDirectories(out.getParent());
                ImageIO.write(img, "png", out.toFile());
                if (SIZES[i] == 64) ImageIO.write(img, "png", res.resolve(rel + "jeton_" + v + ".png").toFile());
            }
        }
        System.out.println("Jetons : " + VALUES.length * LEVELS.length + " textures");
    }

    /** Couleur d'un point du jeton (coordonnées normalisées, rayon 1), ou -1 si hors du jeton. */
    static double[] color(double x, double y, int[] p) {
        double r = Math.hypot(x, y);
        if (r > 1) return null;
        double ang = Math.toDegrees(Math.atan2(y, x)) + 360 + 15;
        double inSector = (ang % 60) / 60.0; // 6 inserts
        int c;
        if (r > 0.94) c = p[0];                                   // contour
        else if (r > 0.70) {                                      // bord : inserts
            if (inSector < 0.40) c = inSector < 0.06 || inSector > 0.34 ? p[3] : p[2];
            else c = p[1];
        } else if (r > 0.64) c = p[4];                            // anneau
        else if (r > 0.58) c = p[1];
        else if (r > 0.54) c = p[4];
        else c = p[5];                                            // centre
        double[] rgb = {(c >> 16 & 255), (c >> 8 & 255), (c & 255)};
        double light = 1 + 0.10 * (-(x + y) / Math.sqrt(2)) - (r > 0.94 ? 0.0 : 0.04 * r * r);
        if (r <= 0.54) light += 0.05 * (1 - r / 0.54);           // centre légèrement bombé
        for (int k = 0; k < 3; k++) rgb[k] = Math.max(0, Math.min(255, rgb[k] * light));
        return rgb;
    }

    static BufferedImage draw(int n, int[] p) {
        BufferedImage img = new BufferedImage(n, n, BufferedImage.TYPE_INT_ARGB);
        int ss = n <= 32 ? 8 : 4;
        double radius = n * 0.47, cx = n / 2.0, cy = n / 2.0;
        for (int py = 0; py < n; py++) for (int px = 0; px < n; px++) {
            double r = 0, g = 0, b = 0;
            int hit = 0;
            for (int sy = 0; sy < ss; sy++) for (int sx = 0; sx < ss; sx++) {
                double x = (px + (sx + 0.5) / ss - cx) / radius, y = (py + (sy + 0.5) / ss - cy) / radius;
                double[] c = color(x, y, p);
                if (c == null) continue;
                r += c[0]; g += c[1]; b += c[2];
                hit++;
            }
            if (hit * 2 < ss * ss) continue; // bord net (objet « découpé »), mais disque bien rond
            img.setRGB(px, py, 0xFF000000 | (int) (r / hit) << 16 | (int) (g / hit) << 8 | (int) (b / hit));
        }
        return img;
    }
}
