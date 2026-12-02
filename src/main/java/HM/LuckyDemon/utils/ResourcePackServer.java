package HM.LuckyDemon.utils;

import HM.LuckyDemon.HMPlugin;
import com.sun.net.httpserver.HttpServer;
import net.kyori.adventure.resource.ResourcePackInfo;
import net.kyori.adventure.resource.ResourcePackRequest;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.UUID;

/**
 * Sirve el HMPack.zip que va dentro del jar por HTTP y se lo envia (obligatorio) a cada jugador al entrar.
 * El puerto (resource_pack.port) tiene que estar abierto en el servidor para los jugadores de fuera.
 */
public class ResourcePackServer implements Listener {

    private HttpServer http;
    private int port;
    private String sha1;
    private UUID packId;
    private String creditsSha1;
    private UUID creditsId;
    private static ResourcePackServer instance;

    public boolean start() {
        HMPlugin plugin = HMPlugin.getInstance();
        if (!plugin.getConfig().getBoolean("resource_pack.enabled", true)) return false;
        port = plugin.getConfig().getInt("resource_pack.port", 8124);

        try (InputStream in = plugin.getResource("HMPack.zip")) {
            if (in == null) throw new IOException("HMPack.zip no esta dentro del jar");
            byte[] pack = in.readAllBytes();
            sha1 = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(pack));
            packId = UUID.nameUUIDFromBytes(pack);

            http = HttpServer.create(new InetSocketAddress(port), 0);
            serve("/HMPack.zip", pack);
            Credits.load(new java.io.File(plugin.getDataFolder(), "creditos"));
            byte[] music = Credits.pack();
            if (music != null) {
                creditsSha1 = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(music));
                creditsId = UUID.nameUUIDFromBytes(music);
                serve("/HMCreditos.zip", music);
            }
            http.start();
            instance = this;
            plugin.getLogger().info("Resource pack servido en el puerto " + port + " (sha1 " + sha1 + ")");
            return true;
        } catch (Exception e) {
            plugin.getLogger().severe("No se pudo servir el resource pack: " + e.getMessage());
            return false;
        }
    }

    private void serve(String path, byte[] data) {
        http.createContext(path, ex -> {
            ex.getResponseHeaders().add("Content-Type", "application/zip");
            ex.sendResponseHeaders(200, data.length);
            try (OutputStream out = ex.getResponseBody()) {
                out.write(data);
            }
        });
    }

    public void stop() {
        if (http != null) http.stop(0);
    }

    // Se usa la misma direccion con la que el jugador se conecto al server, asi le sirve desde donde este
    private URI url(Player player, String file) {
        InetSocketAddress joined = player.getVirtualHost();
        String host = joined != null ? joined.getHostString()
                : Bukkit.getIp().isEmpty() ? "localhost" : Bukkit.getIp();
        return URI.create("http://" + host + ":" + port + "/" + file);
    }

    /** Pack aparte con la musica de los creditos (no obligatorio: rechazarlo no expulsa). */
    public static void sendCredits(Player player) {
        if (instance == null || instance.creditsId == null) return;
        player.sendResourcePacks(ResourcePackRequest.resourcePackRequest()
                .packs(ResourcePackInfo.resourcePackInfo(instance.creditsId, instance.url(player, "HMCreditos.zip"), instance.creditsSha1))
                .required(false)
                .prompt(MessageUtils.format("<gray>Música de los créditos finales del HM.")));
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player player = e.getPlayer();
        player.sendResourcePacks(ResourcePackRequest.resourcePackRequest()
                .packs(ResourcePackInfo.resourcePackInfo(packId, url(player, "HMPack.zip"), sha1))
                .required(true)
                .prompt(MessageUtils.format("<red>HMPlugin necesita este pack para sus animaciones.")));
        // La musica (unos MB) solo para el final
        if (HM.LuckyDemon.managers.GameManager.getInstance().getDay() >= 80) sendCredits(player);
    }
}
