package HM.LuckyDemon.managers;

import HM.LuckyDemon.HMPlugin;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.AbstractSkeleton;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.inventory.ItemStack;

import java.util.*;

/**
 * Texto final de muerte por jugador (/hm finalmsg): uno normal (death_messages.<uuid>.life3) y uno por caso
 * (death_messages.<uuid>.casos.<caso>). Casos: segundo, totem, cualquier mob por su id (creeper, ghast...),
 * esqueleto (todos), causas (caida, lava...) y arco (muere tensandolo).
 */
public final class FinalMessages {

    public static final String NORMAL = "normal";

    /** Causas de dano sin mob, por nombre en espanol. */
    private static final Map<String, Set<DamageCause>> CAUSES = new LinkedHashMap<>();
    static {
        CAUSES.put("caida", EnumSet.of(DamageCause.FALL, DamageCause.FLY_INTO_WALL));
        CAUSES.put("lava", EnumSet.of(DamageCause.LAVA));
        CAUSES.put("fuego", EnumSet.of(DamageCause.FIRE, DamageCause.FIRE_TICK, DamageCause.CAMPFIRE));
        CAUSES.put("magma", EnumSet.of(DamageCause.HOT_FLOOR));
        CAUSES.put("ahogado", EnumSet.of(DamageCause.DROWNING));
        CAUSES.put("vacio", EnumSet.of(DamageCause.VOID));
        CAUSES.put("explosion", EnumSet.of(DamageCause.BLOCK_EXPLOSION, DamageCause.ENTITY_EXPLOSION));
        CAUSES.put("rayo", EnumSet.of(DamageCause.LIGHTNING));
        CAUSES.put("hambre", EnumSet.of(DamageCause.STARVATION));
        CAUSES.put("asfixia", EnumSet.of(DamageCause.SUFFOCATION));
        CAUSES.put("congelado", EnumSet.of(DamageCause.FREEZE));
        CAUSES.put("veneno", EnumSet.of(DamageCause.POISON));
        CAUSES.put("wither", EnumSet.of(DamageCause.WITHER));
        CAUSES.put("magia", EnumSet.of(DamageCause.MAGIC));
        CAUSES.put("bloque_caido", EnumSet.of(DamageCause.FALLING_BLOCK));
        CAUSES.put("contacto", EnumSet.of(DamageCause.CONTACT));
    }
    private static final List<String> SPECIAL = List.of(NORMAL, "segundo", "totem", "esqueleto", "arco");

    /** Tick en que le fallo el totem a cada jugador (la muerte llega en el mismo tick). */
    private static final Map<UUID, Integer> totemFailTick = new HashMap<>();

    private FinalMessages() {}

    public static void totemFailed(Player p) {
        totemFailTick.put(p.getUniqueId(), Bukkit.getCurrentTick());
    }

    /** Todos los casos validos, para el comando y el autocompletado. */
    public static List<String> cases() {
        // "wither" es a la vez el jefe y el efecto: un solo caso para los dos
        Set<String> all = new LinkedHashSet<>(SPECIAL);
        all.addAll(CAUSES.keySet());
        for (EntityType t : EntityType.values())
            if (t.isAlive() && t != EntityType.UNKNOWN) all.add(t.getKey().getKey());
        all.add("tnt");
        return new ArrayList<>(all);
    }

    public static boolean isCase(String c) {
        return cases().contains(c.toLowerCase());
    }

    private static String path(OfflinePlayer p, String c) {
        String base = "death_messages." + p.getUniqueId();
        return c.equals(NORMAL) ? base + ".life3" : base + ".casos." + c;
    }

    public static String get(OfflinePlayer p, String c) {
        return HMPlugin.getInstance().getConfig().getString(path(p, c.toLowerCase()), null);
    }

    /** text null = borrar. */
    public static void set(OfflinePlayer p, String c, String text) {
        HMPlugin.getInstance().getConfig().set(path(p, c.toLowerCase()), text);
        HMPlugin.getInstance().saveConfig();
    }

    /** Casos con texto del jugador (sin el normal). */
    public static Map<String, String> special(OfflinePlayer p) {
        Map<String, String> out = new LinkedHashMap<>();
        var sec = HMPlugin.getInstance().getConfig().getConfigurationSection("death_messages." + p.getUniqueId() + ".casos");
        if (sec != null) for (String k : sec.getKeys(false)) out.put(k, sec.getString(k));
        return out;
    }

    /**
     * Texto final para esta muerte: el primer caso con texto en el orden segundo, totem, mob exacto, esqueleto,
     * causa, arco; si no, el normal. Llamar despues de quitarle la vida.
     */
    public static String pick(Player p, PlayerDeathEvent e) {
        List<String> order = new ArrayList<>();
        if (Participants.alive().size() == 1) order.add("segundo");
        Integer tick = totemFailTick.remove(p.getUniqueId());
        if (tick != null && tick == Bukkit.getCurrentTick()) order.add("totem");

        var src = e.getDamageSource();
        Entity killer = src.getCausingEntity() != null ? src.getCausingEntity() : src.getDirectEntity();
        if (killer != null && killer != p) {
            order.add(killer.getType().getKey().getKey());
            if (killer instanceof AbstractSkeleton) order.add("esqueleto");
        }
        var last = p.getLastDamageCause();
        if (last != null)
            CAUSES.forEach((name, set) -> { if (set.contains(last.getCause())) order.add(name); });
        // Muere tensando el arco o cargando la ballesta
        if (p.hasActiveItem() && isBow(p.getActiveItem())) order.add("arco");

        for (String c : order) {
            String text = get(p, c);
            if (text != null && !text.isEmpty()) return text;
        }
        return get(p, NORMAL);
    }

    private static boolean isBow(ItemStack i) {
        return i != null && (i.getType() == Material.BOW || i.getType() == Material.CROSSBOW);
    }
}
