package fr.lapapeterie.casino;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.lang.reflect.Method;
import java.util.UUID;

/** Accès par réflexion à La Papeterie - Économie (aucune dépendance dure). Montants en centimes. */
public final class EcoBridge {
    private static final String API = "fr.lapapeterie.economie.bank.EconomyAPI";
    private static final String CASH = "fr.lapapeterie.economie.money.CashHelper";

    private EcoBridge() {}

    public static boolean present() {
        try {
            Class.forName(API);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private static Object call(String cls, String name, Class<?>[] types, Object... args) throws Exception {
        Method m = Class.forName(cls).getMethod(name, types);
        return m.invoke(null, args);
    }

    /** null si le paiement est accepté, sinon le message d'erreur. */
    public static String payByCard(ServerPlayer p, long cents, String label, String pin) throws Exception {
        Object r = call(API, "payByCard", new Class[]{ServerPlayer.class, long.class, String.class, String.class}, p, cents, label, pin);
        return ok(r) ? null : describe(r, p);
    }

    public static String payInCash(ServerPlayer p, long cents) throws Exception {
        Object r = call(API, "payInCash", new Class[]{ServerPlayer.class, long.class}, p, cents);
        return ok(r) ? null : describe(r, p);
    }

    private static boolean ok(Object result) {
        return result != null && "OK".equals(((Enum<?>) result).name());
    }

    private static String describe(Object r, ServerPlayer p) throws Exception {
        Class<?> resultType = Class.forName(API + "$PaymentResult");
        return (String) call(API, "describe", new Class[]{resultType, ServerPlayer.class}, r, p);
    }

    public static void deposit(UUID id, String name, long cents, String label) throws Exception {
        call(API, "ensureAccount", new Class[]{UUID.class, String.class}, id, name);
        call(API, "deposit", new Class[]{UUID.class, long.class, String.class}, id, cents, label);
    }

    public static void giveCash(Player p, long cents) throws Exception {
        call(CASH, "giveCash", new Class[]{Player.class, long.class, boolean.class}, p, cents, false);
    }

    public static long countCash(Player p) {
        try {
            return (long) call(CASH, "countCash", new Class[]{Player.class}, p);
        } catch (Exception e) {
            return 0;
        }
    }

    public static long balance(UUID id) {
        try {
            return (long) call(API, "getBalance", new Class[]{UUID.class}, id);
        } catch (Exception e) {
            return 0;
        }
    }
}
