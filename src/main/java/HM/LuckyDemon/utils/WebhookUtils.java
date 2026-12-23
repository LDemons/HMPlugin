package HM.LuckyDemon.utils;

import com.google.gson.JsonObject;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import HM.LuckyDemon.HMPlugin;
import HM.LuckyDemon.beginning.BeginningManager;
import HM.LuckyDemon.labyrinth.LabyrinthManager;
import HM.LuckyDemon.managers.GameManager;
import HM.LuckyDemon.managers.LivesManager;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Envía todos los eventos del plugin a un único webhook de n8n, que decide
 * el formato y el destino (Discord) según el campo "tipo" del body.
 */
public class WebhookUtils {

    private static final int TIMEOUT_MS = 3000;

    public static void sendDeathNotification(Player player, String deathCause, int remainingLives, int maxLives, String deathMessage) {
        // Datos del jugador y del servidor: se leen en el hilo principal, no desde async
        String name = player.getName();
        UUID playerId = player.getUniqueId();
        String uuid = playerId.toString();
        boolean onlineMode = Bukkit.getOnlineMode();
        int ping = player.getPing();
        double tps = Math.round(Bukkit.getTPS()[0] * 100) / 100.0;
        int day = GameManager.getInstance().getDay();
        String world = player.getWorld().getName();
        String dimension = dimensionName(world);

        Bukkit.getScheduler().runTaskAsynchronously(HMPlugin.getInstance(), () -> {
            JsonObject json = new JsonObject();
            json.addProperty("tipo", remainingLives <= 0 ? "player_permadeath" : "player_death");
            json.addProperty("playerName", name);
            json.addProperty("playerUUID", uuid);
            json.addProperty("playerHeadUrl", headUrl(name, playerId, onlineMode));
            json.addProperty("deathCause", deathCause);
            json.addProperty("remainingLives", remainingLives);
            json.addProperty("maxLives", maxLives);
            json.addProperty("deathMessage", deathMessage);
            json.addProperty("day", day);
            json.addProperty("world", world);
            json.addProperty("dimension", dimension);
            json.addProperty("ping", ping);
            json.addProperty("tps", tps);
            json.addProperty("timestamp", System.currentTimeMillis());

            String error = postJson(webhookUrl(), json.toString());
            if (error == null) {
                Bukkit.getLogger().info("Notificación de muerte enviada correctamente para " + name);
            } else {
                Bukkit.getLogger().warning("Error al enviar notificación de muerte: " + error);
            }
        });
    }

    public static void sendPlayerEvent(String tipo, Player player) {
        // Leer datos del jugador en el hilo principal: no son seguros desde async
        String name = player.getName();
        UUID playerId = player.getUniqueId();
        String uuid = playerId.toString();
        boolean onlineMode = Bukkit.getOnlineMode();
        int onlineCount = Bukkit.getOnlinePlayers().size();
        int remainingLives = LivesManager.getInstance().getLives(player);
        int maxLives = LivesManager.getInstance().getMaxLives();
        int day = GameManager.getInstance().getDay();

        Bukkit.getScheduler().runTaskAsynchronously(HMPlugin.getInstance(), () -> {
            JsonObject json = new JsonObject();
            json.addProperty("tipo", tipo);
            json.addProperty("playerName", name);
            json.addProperty("playerUUID", uuid);
            json.addProperty("playerHeadUrl", headUrl(name, playerId, onlineMode));
            json.addProperty("onlineCount", onlineCount);
            json.addProperty("remainingLives", remainingLives);
            json.addProperty("maxLives", maxLives);
            json.addProperty("day", day);
            json.addProperty("timestamp", System.currentTimeMillis());

            String error = postJson(webhookUrl(), json.toString());
            if (error != null) {
                Bukkit.getLogger().warning("Error al enviar " + tipo + ": " + error);
            }
        });
    }

    /** Vidas perdidas por no entrar, apenas se cobran. inactiveDays: dias completos sin entrar. */
    public static void sendInactivity(String name, UUID playerId, int livesLost, int remainingLives, int inactiveDays) {
        boolean onlineMode = Bukkit.getOnlineMode();
        int maxLives = LivesManager.getInstance().getMaxLives();
        int day = GameManager.getInstance().getDay();

        Bukkit.getScheduler().runTaskAsynchronously(HMPlugin.getInstance(), () -> {
            JsonObject json = new JsonObject();
            json.addProperty("tipo", "player_inactivity");
            json.addProperty("playerName", name);
            json.addProperty("playerUUID", playerId.toString());
            json.addProperty("playerHeadUrl", headUrl(name, playerId, onlineMode));
            json.addProperty("livesLost", livesLost);
            json.addProperty("inactiveDays", inactiveDays);
            json.addProperty("remainingLives", remainingLives);
            json.addProperty("maxLives", maxLives);
            json.addProperty("day", day);
            json.addProperty("timestamp", System.currentTimeMillis());

            String error = postJson(webhookUrl(), json.toString());
            if (error != null) {
                Bukkit.getLogger().warning("Error al enviar player_inactivity: " + error);
            }
        });
    }

    public static void sendDayChange(int day, int difficultyLevel) {
        Bukkit.getScheduler().runTaskAsynchronously(HMPlugin.getInstance(), () -> {
            JsonObject json = new JsonObject();
            json.addProperty("tipo", "dia");
            json.addProperty("day", day);
            json.addProperty("difficultyLevel", difficultyLevel);
            json.addProperty("timestamp", System.currentTimeMillis());

            String error = postJson(webhookUrl(), json.toString());
            if (error != null) {
                Bukkit.getLogger().warning("Error al enviar cambio de dia: " + error);
            }
        });
    }

    public static void sendServerStatus(String status) {
        sendServerStatus(status, false);
    }

    public static void sendServerStatus(String status, boolean synchronous) {
        // Datos del servidor: se leen en el hilo principal
        int online = Bukkit.getOnlinePlayers().size();
        int maxPlayers = Bukkit.getMaxPlayers();
        String version = Bukkit.getMinecraftVersion();
        String software = Bukkit.getName();

        if (synchronous) {
            // onDisable no admite tasks asíncronas
            sendServerStatusSync(status, online, maxPlayers, version, software);
        } else {
            Bukkit.getScheduler().runTaskAsynchronously(HMPlugin.getInstance(),
                    () -> sendServerStatusSync(status, online, maxPlayers, version, software));
        }
    }

    private static void sendServerStatusSync(String status, int online, int maxPlayers, String version, String software) {
        JsonObject json = new JsonObject();
        json.addProperty("tipo", status);
        json.addProperty("online", online);
        json.addProperty("maxPlayers", maxPlayers);
        json.addProperty("version", version);
        json.addProperty("software", software);
        json.addProperty("serverVersion", Bukkit.getVersion());

        String error = postJson(webhookUrl(), json.toString());
        if (error == null) {
            Bukkit.getLogger().info("Estado del servidor enviado: " + status);
        } else {
            Bukkit.getLogger().warning("Error al enviar estado del servidor: " + error);
        }
    }

    /** Cabeza para Discord: la skin real de SkinsRestorer si esta, si no por nombre. */
    private static String headUrl(String name, UUID uuid, boolean onlineMode) {
        if (Bukkit.getPluginManager().isPluginEnabled("SkinsRestorer")) {
            try {
                String hash = SkinResolver.textureHash(uuid, name, onlineMode);
                if (hash != null && !hash.isBlank()) {
                    return "https://mc-heads.net/avatar/" + hash + "/256";
                }
            } catch (Throwable ignored) {
                // API incompatible o skin sin datos: cae al nombre
            }
        }
        return "https://minotar.net/avatar/" + name + "/256";
    }

    private static String dimensionName(String world) {
        return switch (world) {
            case "world" -> "Overworld";
            case "world_nether" -> "Nether";
            case "world_the_end" -> "The End";
            case BeginningManager.WORLD_NAME -> "The Beginning";
            case LabyrinthManager.WORLD_NAME -> "The Labyrinth";
            default -> world;
        };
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
