package HM.LuckyDemon.utils;

import com.google.gson.JsonObject;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import HM.LuckyDemon.HMPlugin;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * Envía todos los eventos del plugin a un único webhook de n8n, que decide
 * el formato y el destino (Discord) según el campo "tipo" del body.
 */
public class WebhookUtils {

    private static final int TIMEOUT_MS = 3000;

    public static void sendDeathNotification(Player player, String deathCause, int remainingLives, int maxLives, String deathMessage) {
        Bukkit.getScheduler().runTaskAsynchronously(HMPlugin.getInstance(), () -> {
            JsonObject json = new JsonObject();
            json.addProperty("tipo", "player_death");
            json.addProperty("playerName", player.getName());
            json.addProperty("playerUUID", player.getUniqueId().toString());
            json.addProperty("playerHeadUrl", "https://minotar.net/avatar/" + player.getUniqueId().toString() + "/512.png");
            json.addProperty("deathCause", deathCause);
            json.addProperty("remainingLives", remainingLives);
            json.addProperty("maxLives", maxLives);
            json.addProperty("deathMessage", deathMessage);
            json.addProperty("timestamp", System.currentTimeMillis());

            String error = postJson(webhookUrl(), json.toString());
            if (error == null) {
                Bukkit.getLogger().info("Notificación de muerte enviada correctamente para " + player.getName());
            } else {
                Bukkit.getLogger().warning("Error al enviar notificación de muerte: " + error);
            }
        });
    }

    public static void sendPlayerEvent(String tipo, Player player) {
        // Leer datos del jugador en el hilo principal: no son seguros desde async
        String name = player.getName();
        String uuid = player.getUniqueId().toString();
        int onlineCount = Bukkit.getOnlinePlayers().size();

        Bukkit.getScheduler().runTaskAsynchronously(HMPlugin.getInstance(), () -> {
            JsonObject json = new JsonObject();
            json.addProperty("tipo", tipo);
            json.addProperty("playerName", name);
            json.addProperty("playerUUID", uuid);
            json.addProperty("playerHeadUrl", "https://minotar.net/avatar/" + uuid + "/512.png");
            json.addProperty("onlineCount", onlineCount);
            json.addProperty("timestamp", System.currentTimeMillis());

            String error = postJson(webhookUrl(), json.toString());
            if (error != null) {
                Bukkit.getLogger().warning("Error al enviar " + tipo + ": " + error);
            }
        });
    }

    public static void sendServerStatus(String status) {
        sendServerStatus(status, false);
    }

    public static void sendServerStatus(String status, boolean synchronous) {
        if (synchronous) {
            // onDisable no admite tasks asíncronas
            sendServerStatusSync(status);
        } else {
            Bukkit.getScheduler().runTaskAsynchronously(HMPlugin.getInstance(), () -> sendServerStatusSync(status));
        }
    }

    private static void sendServerStatusSync(String status) {
        JsonObject json = new JsonObject();
        json.addProperty("tipo", status);

        String error = postJson(webhookUrl(), json.toString());
        if (error == null) {
            Bukkit.getLogger().info("Estado del servidor enviado: " + status);
        } else {
            Bukkit.getLogger().warning("Error al enviar estado del servidor: " + error);
        }
    }

    private static String webhookUrl() {
        return HMPlugin.getInstance().getConfig().getString("discord_webhook");
    }

    /** POST de un JSON. Devuelve null si respondió 2xx, o el detalle del fallo (código + cuerpo). */
    private static String postJson(String url, String body) {
        if (url == null || url.isBlank()) {
            return "discord_webhook vacío en config.yml";
        }

        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(TIMEOUT_MS);
            conn.setReadTimeout(TIMEOUT_MS);
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setDoOutput(true);

            try (OutputStream os = conn.getOutputStream()) {
                os.write(body.getBytes(StandardCharsets.UTF_8));
            }

            int code = conn.getResponseCode();
            if (code == HttpURLConnection.HTTP_OK || code == HttpURLConnection.HTTP_CREATED) {
                return null;
            }
            return code + " " + readBody(conn.getErrorStream());
        } catch (Exception e) {
            return e.getMessage() == null ? e.toString() : e.getMessage();
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static String readBody(InputStream in) {
        if (in == null) {
            return "";
        }
        try (in) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).trim();
        } catch (Exception e) {
            return "";
        }
    }
}
