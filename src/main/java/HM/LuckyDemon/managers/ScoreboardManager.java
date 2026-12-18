package HM.LuckyDemon.managers;

import HM.LuckyDemon.HMPlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.object.ObjectContents;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;

/**
 * Manager para el scoreboard de vida de jugadores
 */
public class ScoreboardManager {

    private static ScoreboardManager instance;
    private final HMPlugin plugin;
    private Scoreboard scoreboard;
    private Objective healthObjective;

    private ScoreboardManager(HMPlugin plugin) {
        this.plugin = plugin;
    }

    public static ScoreboardManager getInstance() {
        if (instance == null) {
            instance = new ScoreboardManager(HMPlugin.getInstance());
        }
        return instance;
    }

    /**
     * Inicializar el scoreboard de vida
     */
    public void initialize() {
        // Obtener o crear el scoreboard principal
        org.bukkit.scoreboard.ScoreboardManager manager = Bukkit.getScoreboardManager();
        if (manager == null) {
            plugin.getLogger().warning("No se pudo obtener el ScoreboardManager");
            return;
        }

        scoreboard = manager.getMainScoreboard();

        // Crear objetivo de salud si no existe
        healthObjective = scoreboard.getObjective("health");
        if (healthObjective == null) {
            healthObjective = scoreboard.registerNewObjective(
                    "health",
                    Criteria.HEALTH,
                    net.kyori.adventure.text.Component.text("❤"));
        }

        // Configurar para mostrar corazones en lugar de números (siempre)
        healthObjective.setRenderType(org.bukkit.scoreboard.RenderType.HEARTS);

        // Mostrar en el tabulador (player list)
        healthObjective.setDisplaySlot(DisplaySlot.PLAYER_LIST);

        // Aplicar scoreboard a todos los jugadores online
        for (Player player : Bukkit.getOnlinePlayers()) {
            applyScoreboard(player);
        }

        // TPS y el ping de cada uno abajo del tab, cada 2 s
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            double tps = Math.min(20, Bukkit.getTPS()[0]);
            Component footer = Component.text("TPS: ", NamedTextColor.GRAY).append(Component.text(
                    String.format(java.util.Locale.ROOT, "%.1f", tps),
                    tps >= 18 ? NamedTextColor.GREEN : tps >= 15 ? NamedTextColor.YELLOW : NamedTextColor.RED));
            for (Player p : Bukkit.getOnlinePlayers()) {
                int ping = p.getPing();
                p.sendPlayerListFooter(footer.append(Component.text("  Ping: ", NamedTextColor.GRAY))
                        .append(Component.text(ping + "ms", ping < 80 ? NamedTextColor.GREEN
                                : ping < 150 ? NamedTextColor.YELLOW : NamedTextColor.RED)));
            }
        }, 40L, 40L);

        plugin.getLogger().info("Scoreboard de vida inicializado correctamente");
    }

    /**
     * Aplicar el scoreboard a un jugador específico
     */
    public void applyScoreboard(Player player) {
        if (HM.LuckyDemon.utils.TimerBoard.isOn(player)) {
            player.setScoreboard(HM.LuckyDemon.utils.TimerBoard.board(player)); // /hm timers on: el suyo propio
        } else if (scoreboard != null) {
            player.setScoreboard(scoreboard);
        }
        updateTabName(player);
    }

    /** Cabeza con la skin + corazon de vidas + nombre, en el tab. */
    public void updateTabName(Player player) {
        player.playerListName(prefix(player).append(Component.text(player.getName())));
    }

    /** Rangos con imagen en el pack (fuente hmplugin:ranks, U+E700 + indice). Guardados en config.yml, ranks.<uuid>. */
    /** Regalito: juega para probar el server sin afectar a nadie (sin vidas, Death Train, anuncios, stats ni eventos). */
    public static final String GUEST = "regalito";

    public static final java.util.List<String> RANKS = java.util.List.of("pipol", "mod", "admin", GUEST);

    public static boolean isGuest(org.bukkit.OfflinePlayer p) {
        return GUEST.equals(getRank(p));
    }

    public static String getRank(org.bukkit.OfflinePlayer p) {
        String r = HMPlugin.getInstance().getConfig().getString("ranks." + p.getUniqueId());
        return r != null && RANKS.contains(r) ? r : null; // List.of no acepta contains(null)
    }

    /** rank null lo quita. */
    public static void setRank(org.bukkit.OfflinePlayer p, String rank) {
        HMPlugin.getInstance().getConfig().set("ranks." + p.getUniqueId(), rank);
        HMPlugin.getInstance().saveConfig();
        if (p.getPlayer() != null) getInstance().updateTabName(p.getPlayer());
    }

    /**
     * Cabeza con la skin y corazon del color de las vidas (verde 3, amarillo 2, rojo 1, gris 0).
     * El server es offline-mode: el tab no dibuja cabezas solo, por eso va como objeto de texto.
     */
    public static Component prefix(Player player) {
        int lives = LivesManager.getInstance().getLives(player);
        NamedTextColor color = lives >= 3 ? NamedTextColor.GREEN
                : lives == 2 ? NamedTextColor.YELLOW
                : lives == 1 ? NamedTextColor.RED
                : NamedTextColor.GRAY;
        // Sin texturas (offline-mode sin plugin de skins) solo el nombre: el cliente busca la skin en Mojang
        ObjectContents head = player.getPlayerProfile().hasTextures()
                ? ObjectContents.playerHead(player)
                : ObjectContents.playerHead(player.getName());
        String rank = getRank(player);
        // Hermanos y no hijos: lo que cuelga del rango heredaria su fuente y saldria en cuadrados
        Component icon = rank == null ? Component.empty()
                : Component.text(String.valueOf((char) (0xE700 + RANKS.indexOf(rank))))
                        .font(net.kyori.adventure.key.Key.key("hmplugin", "ranks")).color(NamedTextColor.WHITE);
        boolean guest = GUEST.equals(rank); // el regalo va en lugar del corazon, no delante de la cabeza
        boolean before = rank != null && !guest;
        return Component.textOfChildren(before ? icon : Component.empty(),
                before ? Component.text(" ") : Component.empty(), Component.object(head))
                .append(guest ? Component.textOfChildren(Component.text(" "), icon, Component.text(" "))
                        : Component.text(" ❤ ", color))
                .append(HM.LuckyDemon.events.CelestialLifeListener.hasLife(player)
                        ? Component.text("❤ ", NamedTextColor.AQUA) : Component.empty())
                .colorIfAbsent(NamedTextColor.WHITE);
    }

    /**
     * Actualizar la vida de un jugador en el scoreboard
     * (Esto se hace automáticamente por el Criteria.HEALTH, pero lo dejamos por si
     * acaso)
     */
    public void updateHealth(Player player) {
        if (healthObjective != null) {
            int health = (int) Math.ceil(player.getHealth());
            healthObjective.getScore(player.getName()).setScore(health);
        }
    }

    /**
     * Remover el scoreboard (útil para reset o disable)
     */
    public void disable() {
        if (healthObjective != null) {
            healthObjective.unregister();
            healthObjective = null;
        }
        instance = null;
    }
}