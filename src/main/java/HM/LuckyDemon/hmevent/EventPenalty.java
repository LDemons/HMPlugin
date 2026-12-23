package HM.LuckyDemon.hmevent;

import HM.LuckyDemon.HMPlugin;
import HM.LuckyDemon.events.PlayerListener;
import HM.LuckyDemon.utils.MessageUtils;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Arrays;

/**
 * Corazones maximos perdidos por un evento durante un tiempo (PDC del jugador "event_penalty": pares vencimiento en
 * ms reales, vida). PlayerListener.updateHealth los resta; EventManager llama a updateHealth cada segundo a quien
 * tenga alguno, asi se devuelven al vencer.
 */
public final class EventPenalty {

    static final NamespacedKey KEY = new NamespacedKey(HMPlugin.getInstance(), "event_penalty");
    public static final long HOUR = 3600_000L;

    private EventPenalty() {
    }

    /** Quita hearts corazones maximos hasta until (ms reales). */
    static void add(Player p, int hearts, long until, String why) {
        if (EventManager.diedDuringEvent(p.getUniqueId())) {
            MessageUtils.send(p, "<gray>Moriste durante el evento: no pierdes corazones.");
            return;
        }
        HM.LuckyDemon.managers.StatsManager.get().eventHearts(p, hearts);
        put(p, hearts, until, why);
    }

    /** /hm corazones quitar: hours 0 = hasta que se los devuelvan. No cuenta en las stats de eventos. */
    public static void take(Player p, int hearts, double hours) {
        put(p, hearts, hours > 0 ? System.currentTimeMillis() + (long) (Math.min(hours, 87_600) * HOUR) : Long.MAX_VALUE,
                "Un administrador te quitó " + hearts + " corazones" + (hours > 0 ? " por un tiempo." : "."));
    }

    private static void put(Player p, int hearts, long until, String why) {
        long[] old = p.getPersistentDataContainer().getOrDefault(KEY, PersistentDataType.LONG_ARRAY, new long[0]);
        long[] more = Arrays.copyOf(old, old.length + 2);
        more[old.length] = until;
        more[old.length + 1] = hearts * 2L;
        p.getPersistentDataContainer().set(KEY, PersistentDataType.LONG_ARRAY, more);
        MessageUtils.send(p, "<red>" + why);
        PlayerListener.updateHealth(p);
    }

    static long endOfDay() {
        return LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    /** /hm corazones: devuelve todos los corazones quitados (eventos y /hm corazones quitar). */
    public static void clear(Player p) {
        p.getPersistentDataContainer().remove(KEY);
        PlayerListener.updateHealth(p);
        if (!p.isDead()) p.setHealth(p.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH).getValue());
    }

    static boolean has(Player p) {
        return p.getPersistentDataContainer().has(KEY);
    }

    /** Vida maxima que quitan las penalizaciones vigentes (borra las vencidas). */
    public static double health(Player p) {
        long[] v = p.getPersistentDataContainer().get(KEY, PersistentDataType.LONG_ARRAY);
        if (v == null) return 0;
        long now = System.currentTimeMillis();
        long[] alive = new long[v.length];
        int n = 0;
        double hp = 0;
        for (int i = 0; i + 1 < v.length; i += 2) {
            if (v[i] <= now) continue;
            alive[n++] = v[i];
            alive[n++] = v[i + 1];
            hp += v[i + 1];
        }
        if (n == 0) p.getPersistentDataContainer().remove(KEY);
        else if (n != v.length) p.getPersistentDataContainer().set(KEY, PersistentDataType.LONG_ARRAY, Arrays.copyOf(alive, n));
        return hp;
    }
}
