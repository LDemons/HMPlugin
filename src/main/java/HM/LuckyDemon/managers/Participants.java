package HM.LuckyDemon.managers;

import HM.LuckyDemon.HMPlugin;
import HM.LuckyDemon.events.PlayerListener;
import HM.LuckyDemon.utils.MessageUtils;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * Jugadores de la edicion (config.yml, lista "participants" de UUIDs). Solo ellos cuentan para el final, la lista de
 * servidores y los eventos: sin esto, cualquiera que entro una vez (op, visitas) contaba como vivo con 3 vidas.
 * El dia 1 se anota solo quien entra sin ser op; despues, /hm participantes add.
 */
public final class Participants {

    private static final String PATH = "participants";
    public static final int FINAL_DAY = 81;

    private Participants() {
    }

    private static List<String> ids() {
        return HMPlugin.getInstance().getConfig().getStringList(PATH);
    }

    public static boolean contains(OfflinePlayer p) {
        return ids().contains(p.getUniqueId().toString());
    }

    public static boolean add(OfflinePlayer p) {
        return set(p, true);
    }

    public static boolean remove(OfflinePlayer p) {
        return set(p, false);
    }

    private static boolean set(OfflinePlayer p, boolean in) {
        List<String> ids = new ArrayList<>(ids());
        String id = p.getUniqueId().toString();
        if (ids.contains(id) == in) return false;
        if (in) ids.add(id);
        else ids.remove(id);
        HMPlugin.getInstance().getConfig().set(PATH, ids);
        HMPlugin.getInstance().saveConfig();
        checkEnd();
        return true;
    }

    /** Los participantes; si la lista esta vacia (server de pruebas), todos los que entraron alguna vez. */
    public static List<OfflinePlayer> all() {
        List<String> ids = ids();
        // Los regalitos no cuentan nunca (final, lista de servidores, eventos, creditos)
        if (ids.isEmpty())
            return Arrays.stream(Bukkit.getOfflinePlayers())
                    .filter(p -> p.getName() != null && !ScoreboardManager.isGuest(p)).toList();
        return ids.stream().map(id -> Bukkit.getOfflinePlayer(UUID.fromString(id)))
                .filter(p -> !ScoreboardManager.isGuest(p)).toList();
    }

    /** Vidas contando la inactividad que se le cobraria al entrar (se cobra recien en el login). */
    public static int lives(OfflinePlayer p) {
        return Math.max(0, LivesManager.getInstance().getLives(p) - PlayerListener.inactivityPending(p));
    }

    public static List<OfflinePlayer> alive() {
        return all().stream().filter(p -> lives(p) > 0).toList();
    }

    /**
     * Avisa a los op conectados si la edicion termino: nadie con vidas, o el dia 81 con uno solo (campeon).
     * No lanza nada solo, para que un error de conteo no arruine el final.
     */
    /** El unico participante con vidas desde el dia 81, o null. */
    public static OfflinePlayer champion() {
        if (ids().isEmpty() || GameManager.getInstance().getDay() < FINAL_DAY) return null;
        List<OfflinePlayer> alive = alive();
        return alive.size() == 1 ? alive.get(0) : null;
    }

    public static void checkEnd() {
        if (ids().isEmpty()) return;
        List<OfflinePlayer> alive = alive();
        String msg;
        if (alive.isEmpty()) msg = "<red>Ya no queda ningún participante con vidas: la edición terminó sin campeón.";
        else if (alive.size() == 1 && GameManager.getInstance().getDay() >= FINAL_DAY) {
            if (alive.get(0).getPlayer() != null) HM.LuckyDemon.events.AchievementListener.grant(alive.get(0).getPlayer(), "im_still_standing");
            msg = "<gold>Queda un solo participante: <yellow><bold>" + alive.get(0).getName() + "</bold><gold>. ¡Es el campeón del HM!";
        }
        else return;
        for (Player op : Bukkit.getOnlinePlayers())
            if (op.isOp()) MessageUtils.send(op, msg + " <gray>Lanza el final con /hm creditos (solo lo ven los op).");
    }
}
