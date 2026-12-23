package HM.LuckyDemon.managers;

import HM.LuckyDemon.HMPlugin;
import HM.LuckyDemon.items.HMItems;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Statistic;
import org.bukkit.World;
import org.bukkit.advancement.Advancement;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.io.File;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Stats de la edicion para los HM Awards: el plugin solo las va escribiendo en plugins/HMPlugin/stats.yml.
 * Contadores propios (totems, muertes, records...) se suman al momento; los del juego (horas, mobs, distancia)
 * se copian de las estadisticas de Minecraft cada 5 min, al salir el jugador y al apagar.
 */
public class StatsManager implements Listener {

    private static final Set<String> ILLAGERS = Set.of("pillager", "vindicator", "evoker", "illusioner");
    private static final String[][] FIRST_ITEMS = {
            {"end_relic", "primera_reliquia_del_fin"},
            {"beginning_relic", "primera_reliquia_del_comienzo"},
            {"life_orb", "primer_orbe_de_vida"},
            {"eternal_apple", "primera_manzana_eterna"},
            {"legendary_shield", "primer_escudo_legendario"}};

    private static StatsManager instance;
    private final File file;
    private final YamlConfiguration data;
    private int ticks;

    public StatsManager(HMPlugin plugin) {
        instance = this;
        file = new File(plugin.getDataFolder(), "stats.yml");
        data = HM.LuckyDemon.utils.SafeYaml.load(file);
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
    }

    public static StatsManager get() {
        return instance;
    }

    /** Solo lectura (creditos finales). */
    public YamlConfiguration data() {
        return data;
    }

    // --- Contadores llamados desde otros listeners ---

    /** Totem usado (TotemFailListener): popeado o fallado; labyrinth = Totem del Laberinto, medal = Medalla. */
    public void totem(Player p, boolean failed, boolean labyrinth, boolean medal) {
        if (ScoreboardManager.isGuest(p)) return;
        add(p, failed ? "totems_fallados" : "totems_popeados", 1);
        if (medal) {
            List<String> days = new ArrayList<>(player(p).getStringList("medalla_usada"));
            days.add("Dia " + GameManager.getInstance().getDay() + " ("
                    + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")) + ")");
            player(p).set("medalla_usada", days);
        } else {
            add(p, labyrinth ? "totems_del_laberinto" : "totems_normales", 1);
        }
        if (failed) return;
        first("primer_totem", p);
        ConfigurationSection st = player(p);
        if (!st.isSet("dia_primer_totem")) st.set("dia_primer_totem", GameManager.getInstance().getDay());
    }

    public void nightmare(Player p) {
        add(p, "pesadillas", 1);
    }

    // --- Eventos de dificultad (EventManager / EventPenalty) ---

    /** Al empezar un evento (no al retomarlo tras reiniciar): cuenta para los que estan jugando. */
    public void eventStarted(Player p) {
        add(p, "eventos_jugados", 1);
    }

    /** Murio durante estos eventos, id -> nombre (EventManager.onDeath, despues de que onDeath anoto la muerte). */
    public void eventDeath(Player p, Map<String, String> events) {
        if (ScoreboardManager.isGuest(p) || events.isEmpty()) return;
        add(p, "eventos_muertos", 1);
        events.values().forEach(name -> increment("muertes_por_evento." + name));
        tagLastDeath(p, "evento", String.join(", ", events.values()));
        events.keySet().forEach(id -> editOpenEvent(id, e -> {
            List<Object> dead = new ArrayList<>(e.get("muertos") instanceof List<?> l ? l : List.of());
            dead.add(p.getName());
            e.put("muertos", dead);
        }));
    }

    // --- Registro de eventos: cada vez que sale uno, quien jugaba, quien murio y como acabo ---

    public void eventStart(String id, String name, String owner, int day, List<String> players) {
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("evento", name);
        entry.put("id", id);
        if (owner != null) entry.put("de", owner);
        entry.put("dia", day);
        entry.put("inicio", LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")));
        entry.put("jugadores", players);
        List<Map<?, ?>> log = new ArrayList<>(data.getMapList("registro_eventos"));
        log.add(entry);
        data.set("registro_eventos", log);
        save();
    }

    /** how: tiempo (duro lo que tenia que durar), completado (se cumplio antes) o parado (/hm evento parar, creditos). */
    public void eventEnd(String id, String how) {
        editOpenEvent(id, e -> {
            e.put("fin", LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")));
            e.put("resultado", how);
        });
    }

    /** Ultima entrada de ese evento que aun no acabo. */
    private void editOpenEvent(String id, java.util.function.Consumer<Map<Object, Object>> change) {
        List<Map<?, ?>> log = new ArrayList<>(data.getMapList("registro_eventos"));
        for (int i = log.size() - 1; i >= 0; i--) {
            if (!id.equals(log.get(i).get("id")) || log.get(i).containsKey("fin")) continue;
            Map<Object, Object> entry = new LinkedHashMap<>(log.get(i));
            change.accept(entry);
            log.set(i, entry);
            data.set("registro_eventos", log);
            save();
            return;
        }
    }

    public void eventHearts(Player p, int hearts) {
        add(p, "corazones_perdidos_en_eventos", hearts);
    }

    public void eventAbandoned(Player p) {
        add(p, "eventos_abandonados", 1);
    }

    // --- Vida celestial (CelestialLifeListener) ---

    /** En orden: el primero de la lista fue el primero en perderla. */
    public void celestial(Player p, boolean lost) {
        if (ScoreboardManager.isGuest(p)) return;
        String path = lost ? "vida_celestial.perdida_en_orden" : "vida_celestial.conservada";
        List<String> list = new ArrayList<>(data.getStringList(path));
        list.add(p.getName() + (lost ? " (Dia " + GameManager.getInstance().getDay() + ")" : ""));
        data.set(path, list);
        save();
    }

    // --- Muertes ---

    /** LOWEST: el mensaje de muerte del juego todavia no lo cambio PlayerListener (ni las vidas). */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onDeath(PlayerDeathEvent e) {
        Player p = e.getEntity();
        if (ScoreboardManager.isGuest(p)) return; // los regalitos no salen en las stats
        int day = GameManager.getInstance().getDay();
        Location l = p.getLocation();
        EntityDamageEvent last = p.getLastDamageCause();
        String killer = killerName(last);

        if (player(p).getInt("muertes") == 0) set("records.ultima_primera_vida_gastada", p, day); // Iron Man
        add(p, "muertes", 1);
        first("primer_muerto", p);
        set("records.ultimo_muerto", p, day);
        if (day < 80) { // desde el 80 morir ya no alarga el Death Train
            addDouble(p, "horas_death_train_causadas",
                    HMPlugin.getInstance().getDifficultyManager().getStormSecondsForCurrentDay() / 3600.0);
        }
        increment("muertes_por_dia." + day);
        increment("muertes_por_mundo." + l.getWorld().getName());
        if (killer != null) increment("muertes_por_mob." + killer);

        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("fecha", LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")));
        entry.put("dia", day);
        entry.put("jugador", p.getName());
        entry.put("mundo", l.getWorld().getName());
        entry.put("coordenadas", l.getBlockX() + " " + l.getBlockY() + " " + l.getBlockZ());
        entry.put("causa", last != null ? last.getCause().name() : "DESCONOCIDA");
        if (killer != null) entry.put("asesino", killer);
        Component msg = e.deathMessage();
        if (msg != null) entry.put("mensaje", PlainTextComponentSerializer.plainText().serialize(msg));
        entry.put("vidas_restantes", Math.max(0, LivesManager.getInstance().getLives(p) - 1));
        List<Map<?, ?>> log = new ArrayList<>(data.getMapList("registro_muertes"));
        log.add(entry);
        data.set("registro_muertes", log);
        save();
    }

    /** Texto de muerte del jugador (PlayerListener), en la entrada que acaba de anotar onDeath. */
    public void deathText(Player p, String text) {
        tagLastDeath(p, "texto", text);
    }

    private void tagLastDeath(Player p, String key, String value) {
        if (ScoreboardManager.isGuest(p)) return;
        List<Map<?, ?>> log = new ArrayList<>(data.getMapList("registro_muertes"));
        if (log.isEmpty() || !p.getName().equals(log.getLast().get("jugador"))) return;
        Map<Object, Object> entry = new LinkedHashMap<>(log.getLast());
        entry.put(key, value);
        log.set(log.size() - 1, entry);
        data.set("registro_muertes", log);
        save();
    }

    /** Nombre del que mato: jugador, nombre especial del mob o su tipo. Null si no fue un mob (lava, caida...). */
    private static String killerName(EntityDamageEvent last) {
        if (!(last instanceof EntityDamageByEntityEvent byEntity)) return null;
        Entity damager = byEntity.getDamager();
        if (damager instanceof Projectile proj && proj.getShooter() instanceof Entity shooter) damager = shooter;
        if (damager instanceof Player pl) return pl.getName();
        Component name = damager.customName();
        return name != null ? PlainTextComponentSerializer.plainText().serialize(name) : damager.getType().getKey().getKey();
    }

    // --- Fuego amigo y mundos ---

    /** Golpes sin querer a otro jugador (PvP del 40 es solo fuego amigo). */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFriendlyFire(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof Player victim)) return;
        Entity damager = e.getDamager();
        if (damager instanceof Projectile proj && proj.getShooter() instanceof Player shooter) damager = shooter;
        if (damager instanceof Player attacker && attacker != victim) add(attacker, "fuego_amigo_golpes", 1);
    }

    private static String worldRecord(World w) {
        if (w.getName().equals("hm_the_beginning")) return "primero_en_the_beginning";
        if (w.getName().equals("hm_labyrinth")) return "primero_en_the_labyrinth";
        return switch (w.getEnvironment()) {
            case NETHER -> "primero_en_el_nether";
            case THE_END -> "primero_en_el_end";
            default -> null;
        };
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        snapshot(e.getPlayer());
        save();
    }

    /** Cada segundo: primeros en cada dimension, tiempo en The Beginning / The Labyrinth; cada 10 s primeros items; cada 5 min guarda todo. */
    private void tick() {
        ticks++;
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!playing(p)) continue;
            String world = p.getWorld().getName();
            // cada segundo y no al cambiar de mundo: cuenta tambien si entro en creativo o ya estaba dentro
            String record = worldRecord(p.getWorld());
            if (record != null) first(record, p);
            if (world.equals("hm_the_beginning")) add(p, "segundos_en_the_beginning", 1);
            else if (world.equals("hm_labyrinth")) add(p, "segundos_en_the_labyrinth", 1);
            if (ticks % 10 == 0) {
                for (String[] item : FIRST_ITEMS) {
                    if (!data.isSet("records." + item[1]) && HMItems.carries(p, item[0])) first(item[1], p);
                }
            }
        }
        if (ticks % 300 == 0) saveAll();
    }

    /** Para /hm stats y onDisable. */
    public void saveAll() {
        Bukkit.getOnlinePlayers().forEach(this::snapshot);
        save();
    }

    // --- Stats del juego ---

    private void snapshot(Player p) {
        if (ScoreboardManager.isGuest(p)) return; // si antes jugaba, quedan congeladas las de entonces
        ConfigurationSection s = player(p);
        s.set("nombre", p.getName());
        s.set("horas_jugadas", round(p.getStatistic(Statistic.PLAY_ONE_MINUTE) / 72000.0)); // ticks
        long walk = (long) p.getStatistic(Statistic.WALK_ONE_CM) + p.getStatistic(Statistic.SPRINT_ONE_CM)
                + p.getStatistic(Statistic.CROUCH_ONE_CM);
        s.set("km_a_pie", round(walk / 100000.0));
        s.set("km_en_elytra", round(p.getStatistic(Statistic.AVIATE_ONE_CM) / 100000.0));
        s.set("horas_en_the_beginning", round(s.getInt("segundos_en_the_beginning") / 3600.0));
        s.set("horas_en_the_labyrinth", round(s.getInt("segundos_en_the_labyrinth") / 3600.0));

        Map<String, Integer> kills = new LinkedHashMap<>();
        Map<String, Integer> grouped = new LinkedHashMap<>();
        for (EntityType type : EntityType.values()) {
            if (!type.isAlive() || type == EntityType.PLAYER) continue;
            int n;
            try {
                n = p.getStatistic(Statistic.KILL_ENTITY, type);
            } catch (IllegalArgumentException ex) {
                continue;
            }
            if (n <= 0) continue;
            String id = type.getKey().getKey();
            kills.put(id, n);
            grouped.merge(ILLAGERS.contains(id) ? "illager" : id, n, Integer::sum);
        }
        List<Map.Entry<String, Integer>> sorted = new ArrayList<>(kills.entrySet());
        sorted.sort(Map.Entry.<String, Integer>comparingByValue().reversed());
        Map<String, Integer> ordered = new LinkedHashMap<>();
        sorted.forEach(en -> ordered.put(en.getKey(), en.getValue()));
        s.set("mobs_matados", ordered);
        grouped.entrySet().stream().max(Comparator.comparingInt(Map.Entry::getValue))
                .ifPresentOrElse(en -> s.set("mob_mas_odiado", en.getKey() + ": " + en.getValue()),
                        () -> s.set("mob_mas_odiado", null));

        int achievements = 0;
        for (var it = Bukkit.advancementIterator(); it.hasNext(); ) {
            Advancement adv = it.next();
            if (adv.getKey().getNamespace().equals("hmplugin") && !adv.getKey().getKey().equals("root")
                    && p.getAdvancementProgress(adv).isDone()) achievements++;
        }
        s.set("logros_hm", achievements);
    }

    // --- Ayudas ---

    private static boolean playing(Player p) {
        return p.getGameMode() == GameMode.SURVIVAL || p.getGameMode() == GameMode.ADVENTURE;
    }

    private ConfigurationSection player(Player p) {
        String path = "jugadores." + p.getUniqueId();
        ConfigurationSection s = data.getConfigurationSection(path);
        if (s == null) {
            s = data.createSection(path);
            s.set("nombre", p.getName());
        }
        return s;
    }

    private void add(Player p, String key, int amount) {
        if (ScoreboardManager.isGuest(p)) return; // nada de lo que hace un regalito cuenta
        ConfigurationSection s = player(p);
        s.set(key, s.getInt(key) + amount);
    }

    private void addDouble(Player p, String key, double amount) {
        if (ScoreboardManager.isGuest(p)) return;
        ConfigurationSection s = player(p);
        s.set(key, s.getDouble(key) + amount);
    }

    private void increment(String path) {
        data.set(path, data.getInt(path) + 1);
    }

    private void first(String record, Player p) {
        if (!ScoreboardManager.isGuest(p) && !data.isSet("records." + record)) set("records." + record, p, GameManager.getInstance().getDay());
    }

    private void set(String path, Player p, int day) {
        data.set(path, p.getName() + " (Dia " + day + ")");
    }

    private static double round(double v) {
        return Math.round(v * 100) / 100.0;
    }

    private void save() {
        try {
            HM.LuckyDemon.utils.SafeYaml.save(data, file);
        } catch (IOException ex) {
            HMPlugin.getInstance().getLogger().warning("No se pudo guardar stats.yml: " + ex.getMessage());
        }
    }
}
