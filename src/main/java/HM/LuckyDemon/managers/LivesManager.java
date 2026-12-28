package HM.LuckyDemon.managers;

import HM.LuckyDemon.HMPlugin;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

public class LivesManager {

    private static LivesManager instance;
    private static final int MAX_LIVES = 3;

    private LivesManager() {
    }

    public static LivesManager getInstance() {
        if (instance == null) {
            instance = new LivesManager();
        }
        return instance;
    }

    /**
     * Obtiene las vidas restantes de un jugador
     */
    public int getLives(OfflinePlayer player) {
        int lives = HMPlugin.getInstance().getConfig().getInt("player_lives." + player.getUniqueId().toString(), MAX_LIVES);
        // Dia 75: todos quedan a 1 vida (lo guardado no se toca: si se vuelve a un dia anterior, vuelven sus vidas)
        return GameManager.getInstance().getDay() >= ONE_LIFE_DAY ? Math.min(lives, 1) : lives;
    }

    public static final int ONE_LIFE_DAY = 75;
    private static final String OUT_OF_LIVES = "out_of_lives.";

    /** Cuando se quedo sin vidas (ms). Muertos de antes de guardarlo: la ultima vez que estuvieron, ya no pudieron entrar. */
    public long outOfLivesSince(OfflinePlayer player) {
        String path = OUT_OF_LIVES + player.getUniqueId();
        var config = HMPlugin.getInstance().getConfig();
        return config.contains(path) ? config.getLong(path) : player.getLastSeen();
    }

    /**
     * Establece las vidas de un jugador
     */
    public void setLives(OfflinePlayer player, int lives) {
        // Momento en que se quedo sin vidas (muerte, inactividad o comando): plazo de la Ultima Oportunidad
        if (lives <= 0 && getLives(player) > 0)
            HMPlugin.getInstance().getConfig().set(OUT_OF_LIVES + player.getUniqueId(), System.currentTimeMillis());
        HMPlugin.getInstance().getConfig().set("player_lives." + player.getUniqueId().toString(), lives);
        HMPlugin.getInstance().saveConfig();
        Player online = player.getPlayer();
        if (online != null) ScoreboardManager.getInstance().updateTabName(online);
        Participants.checkEnd();
    }

    /**
     * Resta una vida al jugador
     * 
     * @return vidas restantes después de restar
     */
    public int removeLife(OfflinePlayer player) {
        int currentLives = getLives(player);
        int newLives = Math.max(0, currentLives - 1);
        setLives(player, newLives);
        return newLives;
    }

    /**
     * Añade una vida al jugador (sin exceder el máximo)
     * 
     * @return vidas después de añadir
     */
    public int addLife(OfflinePlayer player) {
        int currentLives = getLives(player);
        // Desde el 75 el maximo es 1: guardar mas pisaria las vidas de antes
        if (currentLives >= (GameManager.getInstance().getDay() >= ONE_LIFE_DAY ? 1 : MAX_LIVES)) return currentLives;
        int newLives = currentLives + 1;
        setLives(player, newLives);
        return newLives;
    }

    /**
     * Reinicia las vidas de un jugador al máximo
     */
    public void resetLives(OfflinePlayer player) {
        HMPlugin.getInstance().getConfig().set(HM.LuckyDemon.events.PlayerListener.LAST_CHANCE + player.getUniqueId(), null);
        setLives(player, MAX_LIVES);
    }

    /**
     * Verifica si el jugador tiene vidas restantes
     */
    public boolean hasLives(Player player) {
        return getLives(player) > 0;
    }

    /**
     * Obtiene el número máximo de vidas
     */
    public int getMaxLives() {
        return MAX_LIVES;
    }
}
