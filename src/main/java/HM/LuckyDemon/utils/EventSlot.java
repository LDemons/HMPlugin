package HM.LuckyDemon.utils;

import HM.LuckyDemon.HMPlugin;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.object.ObjectContents;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.List;
import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Tragamonedas de eventos para todos los conectados, arriba en el centro (donde va el tab): tres rodillos con
 * las cabezas de los jugadores que tienen evento propio y un signo de pregunta (evento del server). Frenan y
 * paran uno por uno; los tres caen en el mismo simbolo y se anuncia el evento.
 * Es el texto de una barra de jefe blanca (invisible en el pack) con la fuente hmplugin:slot de
 * resourcepack/generar_pack.py: las cabezas van dibujadas en el pack porque las de skin no se pueden mover.
 * El evento lo elige hmevent.EventManager.
 */
public final class EventSlot {

    // Jugadores con evento propio, mismo orden que SLOT_HEADS en generar_pack.py (para agregar uno: su skin en
    // texturas/cabezas y regenerar). Sus eventos todavia no estan hechos (ideas en Obsidian).
    private static final List<String> PLAYER_EVENTS = List.of("Palgato", "Pelaoordinario", "Eledimins", "Rar_in_black", "Misters111", "EuCaos");

    // Caracteres de la fuente hmplugin:slot (generar_pack.py)
    private static final char LIGHTS_A = '', LIGHTS_ON = '', QUESTION = '', FIRST_HEAD = '';
    private static final char BACK = '', GAP_EDGE = '', GAP = '';
    private static final Key FONT = Key.key("hmplugin", "slot");

    private static final int[] STOPS = {70, 120, 180}; // tick en que para cada rodillo (el ultimo tarda mas: tension)
    private static final int SLOW = 30;                // ticks antes de parar en que frena (1 simbolo cada 5 ticks en vez de cada 2)
    private static final int HOLD = 80;              // ticks que queda el resultado

    private static boolean spinning;

    private EventSlot() {
    }

    public static boolean isSpinning() {
        return spinning;
    }

    /**
     * Gira para todos los conectados y cae en la cabeza de owner (evento de jugador) o en "?" (owner null), anuncia
     * el evento y llama a onDone al cerrarse. Devuelve false si ya habia una tirada en curso.
     */
    public static boolean spin(String owner, String name, String description, Runnable onDone) {
        if (spinning) return false;
        spinning = true;

        int n = PLAYER_EVENTS.size() + 1; // simbolos: cabezas + "?" (el ultimo)
        Random r = ThreadLocalRandom.current();
        int result = owner == null ? n - 1 : PLAYER_EVENTS.indexOf(owner);
        int[] pos = {r.nextInt(n), r.nextInt(n), r.nextInt(n)};

        BossBar bar = BossBar.bossBar(row(LIGHTS_A, pos, n), 1f, BossBar.Color.WHITE, BossBar.Overlay.PROGRESS);
        Bukkit.getServer().showBossBar(bar);

        new BukkitRunnable() {
            int tick = 0;

            @Override
            public void run() {
                tick++;
                if (tick > STOPS[2]) {
                    if (tick >= STOPS[2] + HOLD) {
                        Bukkit.getServer().hideBossBar(bar);
                        spinning = false;
                        cancel();
                        onDone.run();
                    }
                    return;
                }

                boolean moved = false;
                for (int i = 0; i < 3; i++) {
                    if (tick < STOPS[i] && tick % (STOPS[i] - tick > SLOW ? 2 : 5) == 0) {
                        pos[i] = (pos[i] + 1) % n;
                        moved = true;
                    } else if (tick == STOPS[i]) {
                        pos[i] = result;
                        sound(Sound.BLOCK_BELL_USE, 0.8f, 0.5f + i * 0.05f); // campana grave, cada vez un poco mas aguda
                        sound(Sound.ENTITY_WARDEN_HEARTBEAT, 1.0f, 0.7f + i * 0.15f); // latido, mas rapido en cada rodillo
                    }
                }
                if (moved) sound(Sound.BLOCK_NOTE_BLOCK_HAT, 0.4f, 1.2f + r.nextFloat() * 0.4f);

                boolean done = tick == STOPS[2];
                bar.name(row(done ? LIGHTS_ON : (char) (LIGHTS_A + tick / 4 % 2), pos, n)); // luces alternando
                if (!done) return;

                // Para la lista de servidores (ServerListListener)
                HMPlugin.getInstance().getConfig().set("last_event.name", name);
                HMPlugin.getInstance().getConfig().set("last_event.time", System.currentTimeMillis());
                HMPlugin.getInstance().saveConfig();
                announce(owner, name, description);
            }
        }.runTaskTimer(HMPlugin.getInstance(), 0L, 1L);
        return true;
    }

    /** Sonidos, barra de accion y cuadro del chat del evento (tambien para segundas partes, sin tragamonedas). */
    public static void announce(String owner, String name, String description) {
        sound(Sound.ENTITY_ELDER_GUARDIAN_CURSE, 1.0f, 0.6f);
        sound(Sound.ENTITY_WITHER_SPAWN, 0.5f, 0.5f);
        Bukkit.getServer().sendActionBar(MessageUtils.format("<dark_red><bold>EVENTO DE DIFICULTAD</bold> <red><italic>"
                + name));
        // Titulo: cabeza del jugador (si el evento es suyo) y nombre en cursiva
        Component title = MessageUtils.format("<red><bold><italic>" + name);
        if (owner != null) title = head(owner).append(Component.space()).append(title);
        String line = "<dark_red><strikethrough>" + " ".repeat(50) + "</strikethrough>";
        Bukkit.broadcast(MessageUtils.format(line + "\n<dark_red><bold>EVENTO DE DIFICULTAD</bold>\n")
                .append(title)
                .append(MessageUtils.format("\n<gray>" + description + "\n" + line)));
    }

    // Marco, vuelta al inicio y los tres simbolos en sus ventanas; el ancho total es el del marco (queda centrado)
    private static Component row(char panel, int[] pos, int n) {
        String s = "" + panel + BACK + GAP_EDGE + symbol(pos[0], n) + GAP + symbol(pos[1], n) + GAP
                + symbol(pos[2], n) + GAP_EDGE;
        return Component.text(s, NamedTextColor.WHITE).font(FONT).shadowColor(ShadowColor.none());
    }

    private static char symbol(int index, int n) {
        return index == n - 1 ? QUESTION : (char) (FIRST_HEAD + index);
    }

    // Igual que el tab: con el jugador conectado y con skin se usa su perfil; si no, el cliente la busca por nombre
    private static Component head(String name) {
        Player p = Bukkit.getPlayerExact(name);
        ObjectContents head = p != null && p.getPlayerProfile().hasTextures()
                ? ObjectContents.playerHead(p)
                : ObjectContents.playerHead(name);
        return Component.object(head).color(NamedTextColor.WHITE);
    }

    private static void sound(Sound sound, float volume, float pitch) {
        for (Player p : Bukkit.getOnlinePlayers()) p.playSound(p, sound, volume, pitch);
    }
}
