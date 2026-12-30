package HM.LuckyDemon.events;

import HM.LuckyDemon.HMPlugin;
import HM.LuckyDemon.labyrinth.Maze;
import HM.LuckyDemon.managers.GameManager;
import HM.LuckyDemon.managers.LivesManager;
import HM.LuckyDemon.managers.Participants;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.PolarBear;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.advancement.Advancement;
import org.bukkit.advancement.AdvancementProgress;
import org.bukkit.entity.Bat;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Logros propios del server. Son logros nativos (menu L y aviso arriba a la derecha) con un criterio
 * "impossible" que solo da el plugin.
 */
public class AchievementListener implements Listener {

    private static final String CRITERION = "hm";
    private static final long EXPLOSION_WINDOW_MS = 60_000;
    private static final long BAT_BLIND_MS = 15_000;

    private final Map<UUID, Long> batBlindUntil = new HashMap<>();
    private final Map<UUID, Deque<Long>> explosions = new HashMap<>();
    private final NamespacedKey diedBefore40 = new NamespacedKey(HMPlugin.getInstance(), "ach_died_before_40");
    private final NamespacedKey relicFreeSince = new NamespacedKey(HMPlugin.getInstance(), "ach_relic_free_since");

    public AchievementListener() {
        registerAdvancements();
        // Ahorro de Espacio: cada 10 s mira la Reliquia y los dias seguidos sin ella
        Bukkit.getScheduler().runTaskTimer(HMPlugin.getInstance(), this::checkRelicFree, 200L, 200L);
    }

    private static NamespacedKey key(String id) {
        return new NamespacedKey(HMPlugin.getInstance(), id);
    }

    private static void registerAdvancements() {
        registeredDay = GameManager.getInstance().getDay();
        Map<String, String> defs = new LinkedHashMap<>();
        defs.put("root", """
                {"criteria":{"tick":{"trigger":"minecraft:tick"}},
                 "display":{"icon":{"id":"minecraft:wither_skeleton_skull"},
                   "title":{"text":"HM","color":"dark_red"},
                   "description":{"text":"Logros del HM"},
                   "background":"minecraft:gui/advancements/backgrounds/nether",
                   "show_toast":false,"announce_to_chat":false}}""");
        defs.put("quien_necesita_ver", child("minecraft:ender_eye", "Pa los highlights",
                "Mata a un mob hostil mientras estás ciego por un murciélago", "task", before(20)));
        defs.put("ahorro_de_espacio", child("minecraft:barrier", "Ahorro de Espacio",
                "Sobrevive 2 días seguidos desde el día 40 sin la Reliquia del Fin ni la del Comienzo", "challenge", before(40)));
        defs.put("no_es_mi_dia", child("minecraft:rotten_flesh", "Oe paren la wea",
                "Ten Hambre, Debilidad y Ceguera a la vez", "task"));
        defs.put("duro_como_la_piedra", child("minecraft:tnt", "Duro como la piedra",
                "Sobrevive a 3 explosiones en menos de 1 minuto", "goal"));
        defs.put("yokoso", child("minecraft:purpur_block", "Yokoso Watashi no Soul Society",
                "Sé el primero en entrar a The Beginning", "challenge", true));
        defs.put("nau", child("minecraft:string", "Ñau", "Mata un Gato Supernova antes de que explote", "goal", before(40)));
        defs.put("oso", child("minecraft:cod", "Aaah Oso de mierda", "Sobrevive a la explosión de un oso polar", "task", before(50)));
        defs.put("ruleta_rusa", child("minecraft:totem_of_undying", "Ruleta rusa",
                "Usa 10 tótems seguidos sin que falle ninguno", "challenge", before(30)));
        defs.put("plot_armor", child("minecraft:dragon_head", "Plot Armor",
                "Termina la pelea contra el Permadeath Demon sin perder la vida celestial", "challenge", before(30)));
        defs.put("tu_jueguito", child("minecraft:clock", "Tu jueguito me la pelo",
                "Sobrevive 10 eventos seguidos sin morir", "challenge"));
        defs.put("david_y_goliat", child("minecraft:bow", "David y Goliat", "Mata a un Gigante", "goal", before(50)));
        defs.put("levantate_y_anda", child("minecraft:recovery_compass", "Levántate y anda",
                "Revive a alguien con la Última Oportunidad", "challenge"));
        // Un criterio por sala: el menu L muestra el progreso (n/6) y el juego lo guarda
        defs.put("tour_completo", child("minecraft:filled_map", "Tour completo",
                "Pisa las 6 salas gigantes de The Labyrinth", "challenge", before(70),
                Arrays.stream(Maze.Room.values()).map(Enum::name).toList()));
        // Secretos (Nacho): no salen en el menu L hasta conseguirlos
        defs.put("auuuuuu", child("minecraft:wolf_spawn_egg", "AUUUUUU",
                "Mira a la luna cuando no debías", "task", true));
        defs.put("superviviente", child("minecraft:golden_apple", "Superviviente",
                "Llega al día 40 sin perder ninguna vida. Premio: un corazón extra para siempre", "challenge", true));
        defs.put("im_still_standing", child("minecraft:nether_star", "I'm Still Standing",
                "Sé el campeón del HM", "challenge", true));
        defs.put("lo_viste", child("minecraft:player_head", "¿Lo viste?",
                "Ve a Herobrine", "goal", true));
        defs.put("bro", child("minecraft:end_portal_frame", "Bro...?",
                "Entra al portal de The Beginning antes de tiempo", "task", true));
        defs.put("mi_playa_es", child("minecraft:sand", "Mi playa es",
                "Pisa un chunk mientras se convierte en arena", "goal", true));

        Map<net.kyori.adventure.key.Key, String> toLoad = new LinkedHashMap<>();
        defs.forEach((id, json) -> {
            NamespacedKey k = key(id);
            // Si ya vino cargado del datapack del mundo (versiones viejas lo guardaban ahi), removeAdvancement solo
            // borra el archivo: sigue en memoria este arranque y desde el siguiente se carga la version actual
            if (Bukkit.getAdvancement(k) != null) Bukkit.getUnsafe().removeAdvancement(k);
            else toLoad.put(k, json);
        });
        // false = no guardarlos en el datapack del mundo, se cargan de nuevo en cada arranque
        Bukkit.getUnsafe().loadAdvancements(toLoad, false);
    }

    // Los que spoilean una mecanica quedan ocultos hasta su dia (se mira al arrancar: el cambio de dia a las 00:00
    // se ve al reiniciar, porque un logro cargado no se puede quitar de memoria)
    private static final int[] REVEAL_DAYS = {20, 30, 40, 50, 70};
    private static int registeredDay;

    private static boolean before(int day) {
        return registeredDay < day;
    }

    /** Desde GameManager.setDay: avisa a los OP si los logros ocultos ya no corresponden al dia (hay que reiniciar). */
    public static void checkReveal(int day) {
        for (int d : REVEAL_DAYS) {
            if ((registeredDay < d) != (day < d)) {
                String msg = "<gold>[HM] Los logros ocultos por dia cambian el dia " + d + ": reinicia el server para que se vean bien.";
                Bukkit.getConsoleSender().sendMessage(HM.LuckyDemon.utils.MessageUtils.format(msg));
                Bukkit.getOnlinePlayers().stream().filter(Player::isOp)
                        .forEach(p -> p.sendMessage(HM.LuckyDemon.utils.MessageUtils.format(msg)));
                return;
            }
        }
    }

    private static String child(String icon, String title, String desc, String frame) {
        return child(icon, title, desc, frame, false);
    }

    private static String child(String icon, String title, String desc, String frame, boolean hidden) {
        return child(icon, title, desc, frame, hidden, List.of(CRITERION));
    }

    private static String child(String icon, String title, String desc, String frame, boolean hidden, List<String> criteria) {
        return """
                {"parent":"hmplugin:root",
                 "criteria":{%s},
                 "display":{"icon":{"id":"%s"},"title":{"text":"%s"},"description":{"text":"%s"},
                   "frame":"%s","show_toast":true,"announce_to_chat":true,"hidden":%s}}"""
                .formatted(criteria.stream().map(c -> "\"" + c + "\":{\"trigger\":\"minecraft:impossible\"}")
                        .collect(Collectors.joining(",")), icon, title, desc, frame, hidden);
    }

    public static boolean has(Player p, String id) {
        Advancement adv = Bukkit.getAdvancement(key(id));
        return adv != null && p.getAdvancementProgress(adv).isDone();
    }

    public static void grant(Player p, String id) {
        grant(p, id, CRITERION);
    }

    /** Desde LabyrinthManager: el jugador está en una sala gigante. */
    public static void visitedRoom(Player p, Maze.Room room) {
        grant(p, "tour_completo", room.name());
    }

    private static void grant(Player p, String id, String criterion) {
        Advancement adv = Bukkit.getAdvancement(key(id));
        if (adv == null) return;
        AdvancementProgress progress = p.getAdvancementProgress(adv);
        if (!progress.isDone()) progress.awardCriteria(criterion);
    }

    // --- ¿Quién necesita ver? ---

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBatHit(EntityDamageByEntityEvent e) {
        if (e.getDamager() instanceof Bat && e.getEntity() instanceof Player p
                && GameManager.getInstance().getDay() >= 20) {
            batBlindUntil.put(p.getUniqueId(), System.currentTimeMillis() + BAT_BLIND_MS);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onKill(EntityDeathEvent e) {
        Player killer = e.getEntity().getKiller();
        if (killer == null) return;
        if (HMPlugin.getInstance().getDifficultyManager().isSupernovaCat(e.getEntity())) grant(killer, "nau");
        if (e.getEntity().getPersistentDataContainer().has(key("hm_giant"))) grant(killer, "david_y_goliat");
        if (!(e.getEntity() instanceof Enemy)) return;
        Long until = batBlindUntil.get(killer.getUniqueId());
        if (until != null && until > System.currentTimeMillis() && killer.hasPotionEffect(PotionEffectType.BLINDNESS)) {
            grant(killer, "quien_necesita_ver");
        }
    }

    // --- No es mi Dia ---

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEffect(EntityPotionEffectEvent e) {
        if (!(e.getEntity() instanceof Player p) || e.getNewEffect() == null) return;
        // Un tick despues el efecto nuevo ya esta puesto
        Bukkit.getScheduler().runTask(HMPlugin.getInstance(), () -> {
            if (p.hasPotionEffect(PotionEffectType.HUNGER) && p.hasPotionEffect(PotionEffectType.WEAKNESS)
                    && p.hasPotionEffect(PotionEffectType.BLINDNESS)) {
                grant(p, "no_es_mi_dia");
            }
        });
    }

    // --- Duro como la piedra ---

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onExplosion(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        if (e.getCause() != EntityDamageEvent.DamageCause.BLOCK_EXPLOSION
                && e.getCause() != EntityDamageEvent.DamageCause.ENTITY_EXPLOSION) return;
        if (p.getHealth() - e.getFinalDamage() <= 0) return; // esta no la sobrevive
        if (e instanceof EntityDamageByEntityEvent d && d.getDamager() instanceof PolarBear) grant(p, "oso");

        long now = System.currentTimeMillis();
        Deque<Long> times = explosions.computeIfAbsent(p.getUniqueId(), u -> new ArrayDeque<>());
        times.addLast(now);
        while (now - times.peekFirst() > EXPLOSION_WINDOW_MS) times.removeFirst();
        if (times.size() >= 3) grant(p, "duro_como_la_piedra");
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeath(PlayerDeathEvent e) {
        Player p = e.getPlayer();
        explosions.remove(p.getUniqueId());
        batBlindUntil.remove(p.getUniqueId());
        int day = GameManager.getInstance().getDay();
        if (day < 40) p.getPersistentDataContainer().set(diedBefore40, PersistentDataType.BYTE, (byte) 1);
        if (day >= 40) p.getPersistentDataContainer().set(relicFreeSince, PersistentDataType.INTEGER, day);
    }

    // --- Ahorro de Espacio ---

    private void checkRelicFree() {
        int day = GameManager.getInstance().getDay();
        if (day < 40) return;
        for (Player p : Bukkit.getOnlinePlayers()) {
            PersistentDataContainer pdc = p.getPersistentDataContainer();
            Integer since = pdc.get(relicFreeSince, PersistentDataType.INTEGER);
            if (since == null || Day40InventoryListener.hasEndRelic(p)
                    || HM.LuckyDemon.items.HMItems.carries(p, "beginning_relic")) {
                pdc.set(relicFreeSince, PersistentDataType.INTEGER, day);
            } else if (day - since >= 2) {
                grant(p, "ahorro_de_espacio");
            }
            // Superviviente: sin morir antes del 40; las vidas llenas cubren las perdidas por inactividad
            if (!pdc.has(diedBefore40) && LivesManager.getInstance().getLives(p) >= 3 && !has(p, "superviviente")) {
                grant(p, "superviviente");
                PlayerListener.updateHealth(p); // el corazon extra
            }
        }
    }

    // --- Ruleta rusa (desde TotemFailListener, solo tiradas reales: dia 30+ y sin la Medalla) ---

    public static void totemRoll(Player p, boolean failed) {
        PersistentDataContainer pdc = p.getPersistentDataContainer();
        int streak = failed ? 0 : pdc.getOrDefault(totemStreak(), PersistentDataType.INTEGER, 0) + 1;
        pdc.set(totemStreak(), PersistentDataType.INTEGER, streak);
        if (streak >= 10) grant(p, "ruleta_rusa");
    }

    private static NamespacedKey totemStreak() {
        return key("ach_totem_streak");
    }

    // --- Tu jueguito me la pelo (desde EventManager) ---

    /** Al acabar un evento por tiempo o por done(): suma a los vivos que no murieron en el. */
    public static void eventSurvived(Player p) {
        PersistentDataContainer pdc = p.getPersistentDataContainer();
        int n = pdc.getOrDefault(eventStreak(), PersistentDataType.INTEGER, 0) + 1;
        pdc.set(eventStreak(), PersistentDataType.INTEGER, n);
        if (n >= 10) grant(p, "tu_jueguito");
    }

    public static void diedInEvent(Player p) {
        p.getPersistentDataContainer().set(eventStreak(), PersistentDataType.INTEGER, 0);
    }

    private static NamespacedKey eventStreak() {
        return key("ach_event_streak");
    }

    // --- I'm Still Standing ---

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        OfflinePlayer champion = Participants.champion();
        if (champion != null && champion.getUniqueId().equals(e.getPlayer().getUniqueId()))
            grant(e.getPlayer(), "im_still_standing");
    }
}
