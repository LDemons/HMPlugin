package HM.LuckyDemon.events;

import HM.LuckyDemon.HMPlugin;
import HM.LuckyDemon.items.HMItems;
import HM.LuckyDemon.managers.LivesManager;
import HM.LuckyDemon.utils.MessageUtils;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.UUID;

/**
 * Última Oportunidad: item que devuelve con 1 vida a un jugador sin vidas, una sola vez por jugador y hasta 5 días después de morir. Se craftea con su
 * cabeza al centro (Day60Listener hace el crafteo a mano por las cantidades).
 */
public class LastChanceListener implements Listener {

    /** Dueño de la cabeza si se le puede dar la última oportunidad; null si no es una cabeza así. */
    public static OfflinePlayer deadOwner(ItemStack head) {
        if (head == null || !(head.getItemMeta() instanceof SkullMeta meta)) return null;
        OfflinePlayer owner = meta.getOwningPlayer();
        return owner != null && canReceive(owner) ? owner : null;
    }

    private static final long TERM_MS = 5L * 24 * 60 * 60 * 1000;

    /** Hasta cuándo se le puede revivir (ms): 5 días desde que se quedó sin vidas. */
    public static long deadline(OfflinePlayer p) {
        return LivesManager.getInstance().outOfLivesSince(p) + TERM_MS;
    }

    private static boolean canReceive(OfflinePlayer p) {
        return LivesManager.getInstance().getLives(p) <= 0 && System.currentTimeMillis() < deadline(p)
                && !HMPlugin.getInstance().getConfig().contains(PlayerListener.LAST_CHANCE + p.getUniqueId());
    }

    // Sin ignoreCancelled: el clic al aire llega ya cancelado
    @EventHandler
    public void onUse(PlayerInteractEvent e) {
        ItemStack item = e.getItem();
        if (!e.getAction().isRightClick() || !HMItems.isItem(item, "last_chance")) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        String id = HMItems.lastChanceTarget(item);
        OfflinePlayer target = id == null ? null : Bukkit.getOfflinePlayer(UUID.fromString(id));
        if (target == null || !canReceive(target)) {
            MessageUtils.send(p, "<red>Ese jugador ya no puede recibir una última oportunidad <gray>(pasaron 5 días desde su muerte, ya la usó o tiene vidas)<red>.");
            return;
        }
        item.subtract();
        PlayerListener.giveLastChance(target);
        AchievementListener.grant(p, "levantate_y_anda");
        Bukkit.broadcast(MessageUtils.format("<aqua>✦ <white>" + p.getName() + "</white> le ha dado una última oportunidad de vida a <gold><bold>"
                + target.getName() + "</bold><aqua> ✦"));
        for (Player online : Bukkit.getOnlinePlayers()) {
            online.playSound(online.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1f, 1.4f);
            online.playSound(online.getLocation(), Sound.BLOCK_BELL_RESONATE, 1f, 1.6f);
            online.playSound(online.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 0.8f);
        }
    }
}
