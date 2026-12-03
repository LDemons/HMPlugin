package HM.LuckyDemon.events;

import HM.LuckyDemon.HMPlugin;
import HM.LuckyDemon.managers.GameManager;
import HM.LuckyDemon.managers.Participants;
import HM.LuckyDemon.utils.MessageUtils;
import com.destroystokyo.paper.event.server.PaperServerListPingEvent;
import com.destroystokyo.paper.event.server.PaperServerListPingEvent.ListedPlayerInfo;
import HM.LuckyDemon.hmevent.EventManager;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.util.CachedServerIcon;

import javax.imageio.ImageIO;
import java.io.InputStream;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Lista de servidores del menu de Minecraft: icono HM (server-icon.png del jar, 64x64), dia, jugadores con vidas
 * y ultimo evento de /hm evento (lo guarda EventSlot). Al pasar el raton por el contador, cada jugador con sus vidas.
 * Sin fuentes del pack: el cliente todavia no lo tiene.
 */
public class ServerListListener implements Listener {

    private final CachedServerIcon icon;

    public ServerListListener() {
        CachedServerIcon loaded = null;
        try (InputStream in = HMPlugin.getInstance().getResource("server-icon.png")) {
            loaded = Bukkit.loadServerIcon(ImageIO.read(in));
        } catch (Exception e) {
            HMPlugin.getInstance().getLogger().warning("No se pudo cargar server-icon.png: " + e.getMessage());
        }
        icon = loaded;
    }

    @EventHandler
    public void onPing(PaperServerListPingEvent e) {
        if (icon != null) e.setServerIcon(icon);

        Map<OfflinePlayer, Integer> lives = new HashMap<>();
        for (OfflinePlayer p : Participants.all()) if (p.getName() != null) lives.put(p, Participants.lives(p));
        List<OfflinePlayer> players = lives.keySet().stream()
                .sorted(Comparator.comparingInt((OfflinePlayer p) -> -lives.get(p))
                        .thenComparing(p -> p.getName().toLowerCase()))
                .toList();
        long alive = lives.values().stream().filter(l -> l > 0).count();

        var config = HMPlugin.getInstance().getConfig();
        String event = config.getString("last_event.name");
        // La lista no se mueve (el cliente pide el MOTD una vez): si no cabe, "Evento:" y el nombre cortado con "..."
        String label = "Último evento: ", eventLine = "<green>ninguno todavía";
        if (event != null) {
            String time = " (" + ago(config.getLong("last_event.time")) + ")";
            if (EventManager.width(label + event + time, false) > MOTD_WIDTH) label = "Evento: ";
            if (EventManager.width(label + event + time, false) > MOTD_WIDTH) {
                while (event.length() > 1 && EventManager.width(label + event + "..." + time, false) > MOTD_WIDTH)
                    event = event.substring(0, event.length() - 1);
                event = event.stripTrailing() + "...";
            }
            eventLine = "<green>" + event + " <gray>" + time.trim();
        }

        // Lo unico que se mueve en la lista: texto ofuscado (lo anima el cliente; el ping no se repite)
        String top = "<red><obf>a</obf> <dark_red><bold>HM</bold> <red><obf>a</obf> <dark_gray>· <#FFD700>Día "
                + GameManager.getInstance().getDay()
                + " <dark_gray>· <#FF8C00>Jugadores restantes: <white>" + alive;
        e.motd(MessageUtils.format(center(top, 2) + "\n" + center("<gray>" + label + eventLine, 0)));

        List<ListedPlayerInfo> listed = e.getListedPlayers();
        listed.clear();
        for (OfflinePlayer p : players) {
            int l = lives.get(p);
            String line = l <= 0 ? "<dark_gray>☠ <gray><strikethrough>" + p.getName()
                    : (l >= 3 ? "<green>" : l == 2 ? "<yellow>" : "<red>") + "❤".repeat(l) + " <white>" + p.getName();
            listed.add(new ListedPlayerInfo(LegacyComponentSerializer.legacySection().serialize(MessageUtils.format(line)),
                    p.getUniqueId()));
        }
    }

    // El cliente corta el MOTD a 271 px (fila de 305 menos el icono); se centra con espacios de 4 px
    private static final int MOTD_WIDTH = 271;

    /** boldExtra: pixeles de mas por las letras en negrita de la linea. */
    private static String center(String line, int boldExtra) {
        String plain = PlainTextComponentSerializer.plainText().serialize(MessageUtils.format(line));
        int pad = (MOTD_WIDTH - EventManager.width(plain, false) - boldExtra) / 2;
        return " ".repeat(Math.max(0, Math.round(pad / 4f))) + line;
    }

    private static String ago(long time) {
        long min = Math.max(0, (System.currentTimeMillis() - time) / 60000);
        if (min < 60) return "hace " + min + " min";
        if (min < 60 * 24) return "hace " + min / 60 + " h";
        long days = min / (60 * 24);
        return "hace " + days + (days == 1 ? " día" : " días");
    }
}
