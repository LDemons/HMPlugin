package HM.LuckyDemon.events;

import HM.LuckyDemon.HMPlugin;
import HM.LuckyDemon.managers.GameManager;
import HM.LuckyDemon.managers.LivesManager;
import HM.LuckyDemon.utils.MessageUtils;
import com.destroystokyo.paper.event.server.PaperServerListPingEvent;
import com.destroystokyo.paper.event.server.PaperServerListPingEvent.ListedPlayerInfo;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.util.CachedServerIcon;

import javax.imageio.ImageIO;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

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

        LivesManager lives = LivesManager.getInstance();
        List<OfflinePlayer> players = Arrays.stream(Bukkit.getOfflinePlayers())
                .filter(p -> p.getName() != null)
                .sorted(Comparator.comparingInt((OfflinePlayer p) -> -lives.getLives(p))
                        .thenComparing(p -> p.getName().toLowerCase()))
                .toList();
        long alive = players.stream().filter(p -> lives.getLives(p) > 0).count();

        var config = HMPlugin.getInstance().getConfig();
        String event = config.getString("last_event.name");
        String eventLine = event == null ? "<green>ninguno todavía"
                : "<green>" + event + " <gray>(" + ago(config.getLong("last_event.time")) + ")";

        // Lo unico que se mueve en la lista: texto ofuscado (lo anima el cliente; el ping no se repite)
        e.motd(MessageUtils.format("<red><obf>a</obf> <dark_red><bold>HM</bold> <red><obf>a</obf> <dark_gray>· <#FFD700>Día "
                + GameManager.getInstance().getDay()
                + " <dark_gray>· <#FF8C00>Jugadores restantes: <white>" + alive
                + "\n<gray>Último evento: " + eventLine));

        List<ListedPlayerInfo> listed = e.getListedPlayers();
        listed.clear();
        for (OfflinePlayer p : players) {
            int l = lives.getLives(p);
            String line = l <= 0 ? "<dark_gray>☠ <gray><strikethrough>" + p.getName()
                    : (l >= 3 ? "<green>" : l == 2 ? "<yellow>" : "<red>") + "❤".repeat(l) + " <white>" + p.getName();
            listed.add(new ListedPlayerInfo(LegacyComponentSerializer.legacySection().serialize(MessageUtils.format(line)),
                    p.getUniqueId()));
        }
    }

    private static String ago(long time) {
        long min = Math.max(0, (System.currentTimeMillis() - time) / 60000);
        if (min < 60) return "hace " + min + " min";
        if (min < 60 * 24) return "hace " + min / 60 + " h";
        long days = min / (60 * 24);
        return "hace " + days + (days == 1 ? " día" : " días");
    }
}
