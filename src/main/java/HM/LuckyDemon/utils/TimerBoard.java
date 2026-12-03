package HM.LuckyDemon.utils;

import HM.LuckyDemon.HMPlugin;
import HM.LuckyDemon.events.Day70Listener;
import HM.LuckyDemon.items.HMItems;
import HM.LuckyDemon.managers.GameManager;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.RenderType;
import org.bukkit.scoreboard.Scoreboard;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * /hm timers: cuánto falta para el Wither (60), la TNT, la experiencia a 0 y el daño por AFK (70). El yunque no se
 * muestra a propósito. Con "on" sale a la derecha (barra lateral) con un icono animado por temporizador (fuente
 * hmplugin:timers del pack, 4 fotogramas cada uno). Cada jugador con el contador tiene su propio scoreboard, con
 * su copia de los corazones del tab.
 */
public class TimerBoard implements Listener {

    private static final char FIRST = '';
    private static final Key FONT = Key.key("hmplugin", "timers");
    private static final int MAX_LINES = 5;
    private static final Map<UUID, Scoreboard> boards = new HashMap<>();
    private static int frame;

    public record Line(int icon, String name, TextColor color, String value) {
    }

    public TimerBoard() {
        Bukkit.getScheduler().runTaskTimer(HMPlugin.getInstance(), TimerBoard::update, 5L, 5L);
    }

    private static NamespacedKey key() {
        return new NamespacedKey(HMPlugin.getInstance(), "timers_on");
    }

    public static boolean isOn(Player p) {
        return p.getPersistentDataContainer().has(key());
    }

    public static void set(Player p, boolean on) {
        if (on) {
            p.getPersistentDataContainer().set(key(), PersistentDataType.BYTE, (byte) 1);
        } else {
            p.getPersistentDataContainer().remove(key());
            boards.remove(p.getUniqueId());
        }
        HM.LuckyDemon.managers.ScoreboardManager.getInstance().applyScoreboard(p);
    }

    /** Scoreboard propio del jugador: corazones en el tab (como el principal) y la barra lateral. */
    public static Scoreboard board(Player p) {
        return boards.computeIfAbsent(p.getUniqueId(), id -> {
            Scoreboard sb = Bukkit.getScoreboardManager().getNewScoreboard();
            Objective health = sb.registerNewObjective("health", Criteria.HEALTH, Component.text("❤"),
                    RenderType.HEARTS);
            health.setDisplaySlot(DisplaySlot.PLAYER_LIST);
            Objective side = sb.registerNewObjective("hm_timers", Criteria.DUMMY,
                    MessageUtils.format("<dark_red><bold>Temporizadores"));
            side.setDisplaySlot(DisplaySlot.SIDEBAR);
            side.numberFormat(io.papermc.paper.scoreboard.numbers.NumberFormat.blank());
            return sb;
        });
    }

    private static String clock(int secs) {
        secs = Math.max(0, secs);
        return String.format("%02d:%02d", secs / 60, secs % 60);
    }

    /** Temporizadores que tiene el jugador según el día (sin el yunque). */
    public static List<Line> lines(Player p) {
        int day = GameManager.getInstance().getDay();
        List<Line> lines = new ArrayList<>();
        if (day >= 60) {
            lines.add(new Line(0, "Wither", TextColor.color(0x7B5CFF), clock(60 * 60 - Day70Listener.timer(p, "wither_timer"))));
        }
        if (day >= 70) {
            lines.add(new Line(1, "TNT", TextColor.color(0xFF4040), HMItems.carries(p, "antibomb") ? "Protegido"
                    : clock(Day70Listener.TNT_EVERY - Day70Listener.timer(p, "tnt_timer"))));
            lines.add(new Line(2, "Experiencia", TextColor.color(0x9CFF3A),
                    clock(Day70Listener.XP_EVERY - Day70Listener.timer(p, "xp_timer"))));
            int idle = Day70Listener.idleSeconds(p);
            if (idle >= Day70Listener.afkAfter() - 10) { // solo en los últimos 10 s antes del daño (Nacho)
                lines.add(new Line(3, "AFK", TextColor.color(0xAAAAAA),
                        idle >= Day70Listener.afkAfter() ? "¡Te ahogas!" : clock(Day70Listener.afkAfter() - idle)));
            }
        }
        return lines;
    }

    private static Component icon(int icon) {
        return Component.text(String.valueOf((char) (FIRST + icon * 4 + frame)), NamedTextColor.WHITE).font(FONT);
    }

    /** Cada 5 ticks: siguiente fotograma de los iconos y tiempos al día. */
    private static void update() {
        frame = (frame + 1) % 4;
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!isOn(p)) continue;
            Scoreboard sb = board(p);
            if (p.getScoreboard() != sb) p.setScoreboard(sb);
            Objective side = sb.getObjective("hm_timers");
            // Durante los creditos no se ve la barra lateral; vuelve sola al acabar
            DisplaySlot slot = Credits.running() ? null : DisplaySlot.SIDEBAR;
            if (side.getDisplaySlot() != slot) side.setDisplaySlot(slot);
            List<Line> lines = lines(p);
            for (int i = 0; i < MAX_LINES; i++) {
                String entry = "t" + i;
                if (i >= Math.max(1, lines.size())) {
                    sb.resetScores(entry);
                    continue;
                }
                org.bukkit.scoreboard.Score score = side.getScore(entry);
                score.setScore(MAX_LINES - i);
                if (lines.isEmpty()) {
                    score.customName(Component.text("Empiezan el día 60", NamedTextColor.GRAY));
                    continue;
                }
                Line line = lines.get(i);
                // Hermanos y no hijos del icono: los hijos heredan su fuente y el texto salía en cuadrados
                score.customName(Component.textOfChildren(icon(line.icon()),
                        Component.text(" " + line.name(), line.color())));
                // El tiempo va en el lugar del número del marcador: pegado a la derecha y del color del temporizador
                score.numberFormat(io.papermc.paper.scoreboard.numbers.NumberFormat.fixed(
                        Component.text(line.value(), line.color())));
            }
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        boards.remove(e.getPlayer().getUniqueId());
    }
}
