package HM.LuckyDemon.events;

import HM.LuckyDemon.HMPlugin;
import HM.LuckyDemon.beginning.BeginningManager;
import HM.LuckyDemon.managers.LivesManager;
import HM.LuckyDemon.managers.ScoreboardManager;
import HM.LuckyDemon.utils.DeathTitle;
import HM.LuckyDemon.utils.HeartAnimation;
import HM.LuckyDemon.utils.MessageUtils;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

/**
 * DÍA 30: Vida celestial. Solo durante el primer Permadeath Demon: quien entra al End recibe una vida extra
 * (corazón celeste en el tab). Morir en el End la gasta en vez de una vida real: revive en el sitio (titulo y corazon celeste) y queda
 * con Resistencia 100 e inmortal (el vacío lo devuelve a la plataforma) hasta que muere el demonio.
 */
public class CelestialLifeListener implements Listener {

    private static final byte HAS = 1, LOST = 2;        // PDC del jugador
    private static final byte REMOVED = 3;              // quitada con /hm celestial remove: la tarea no la vuelve a dar
    private static final byte ACTIVE = 1, DONE = 2;     // PDC del Overworld
    private static final int RESISTANCE = 99;           // Resistencia 100

    public CelestialLifeListener() {
        Bukkit.getScheduler().runTaskTimer(HMPlugin.getInstance(), this::tick, 20L, 20L);
    }

    private static NamespacedKey key(String name) {
        return new NamespacedKey(HMPlugin.getInstance(), name);
    }

    private static PersistentDataContainer eventData() {
        return Bukkit.getWorlds().get(0).getPersistentDataContainer();
    }

    private static boolean active() {
        Byte b = eventData().get(key("celestial_event"), PersistentDataType.BYTE);
        return b != null && b == ACTIVE;
    }

    private static byte state(Player p) {
        Byte b = p.getPersistentDataContainer().get(key("celestial_life"), PersistentDataType.BYTE);
        return b == null ? 0 : b;
    }

    /** Para el corazón celeste del tab. */
    public static boolean hasLife(Player p) {
        return state(p) == HAS && active();
    }

    /** El End del demonio (The Beginning también es de tipo End). */
    private static boolean inEnd(Player p) {
        World w = p.getWorld();
        return w.getEnvironment() == World.Environment.THE_END && !w.getName().equals(BeginningManager.WORLD_NAME);
    }

    /** Desde PermadeathDemonListener al aparecer un demonio: solo el primero abre el evento. */
    public static void start() {
        if (eventData().has(key("celestial_event"))) return;
        eventData().set(key("celestial_event"), PersistentDataType.BYTE, ACTIVE);
        Bukkit.broadcast(MessageUtils.format("<aqua><bold>❤ Vida celestial: <reset><aqua>quien entre al End mientras viva el"
                + " Permadeath Demon recibe una vida extra que solo vale contra el."));
    }

    /** Desde PermadeathDemonListener al morir un demonio. */
    public static void end() {
        if (!active()) return;
        eventData().set(key("celestial_event"), PersistentDataType.BYTE, DONE);
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (state(p) == HAS) {
                AchievementListener.grant(p, "plot_armor");
                HM.LuckyDemon.managers.StatsManager.get().celestial(p, false);
            }
            clear(p);
        }
    }

    /** /hm celestial add: devuelve el mensaje para el op. */
    public static String add(Player p) {
        if (!active()) return "<red>La vida celestial no está activa (solo mientras vive el primer Permadeath Demon).";
        clear(p); // quita la Resistencia de la vida perdida
        p.getPersistentDataContainer().set(key("celestial_life"), PersistentDataType.BYTE, HAS);
        ScoreboardManager.getInstance().updateTabName(p);
        MessageUtils.send(p, "<aqua><bold>❤ Has recibido una vida celestial.");
        return "<green>Vida celestial dada a " + p.getName() + ".";
    }

    /** /hm celestial remove. */
    public static String remove(Player p) {
        if (!active()) return "<red>La vida celestial no está activa (solo mientras vive el primer Permadeath Demon).";
        clear(p);
        p.getPersistentDataContainer().set(key("celestial_life"), PersistentDataType.BYTE, REMOVED);
        MessageUtils.send(p, "<aqua>Se te quitó la vida celestial.");
        return "<green>Vida celestial quitada a " + p.getName() + ".";
    }

    private static void clear(Player p) {
        p.getPersistentDataContainer().remove(key("celestial_life"));
        PotionEffect res = p.getPotionEffect(PotionEffectType.RESISTANCE);
        if (res != null && res.getAmplifier() == RESISTANCE) p.removePotionEffect(PotionEffectType.RESISTANCE);
        ScoreboardManager.getInstance().updateTabName(p);
    }

    private static void resist(Player p) {
        PotionEffect res = p.getPotionEffect(PotionEffectType.RESISTANCE);
        if (res == null || res.getAmplifier() != RESISTANCE) {
            p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, PotionEffect.INFINITE_DURATION, RESISTANCE,
                    false, false, true));
        }
    }

    /** Cada segundo: da la vida al entrar al End, mantiene la Resistencia (leche) y limpia al acabar (tambien desconectados). */
    private void tick() {
        boolean active = active();
        for (Player p : Bukkit.getOnlinePlayers()) {
            byte s = state(p);
            if (!active) {
                if (s != 0) clear(p);
            } else if (s == LOST) {
                resist(p);
            } else if (s == 0 && inEnd(p) && LivesManager.getInstance().getLives(p) > 0) {
                p.getPersistentDataContainer().set(key("celestial_life"), PersistentDataType.BYTE, HAS);
                ScoreboardManager.getInstance().updateTabName(p);
                MessageUtils.send(p, "<aqua><bold>❤ Has recibido una vida celestial. <reset><aqua>Si mueres en el End la"
                        + " pierdes en vez de una vida real.");
                p.playSound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1f, 1.5f);
            }
        }
    }

    /** LOWEST y registrado antes que StatsManager: los demas listeners de muerte ignoran la muerte cancelada. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onDeath(PlayerDeathEvent e) {
        if (!active()) return;
        Player p = e.getPlayer();
        byte s = state(p);
        if (s == LOST) {
            save(e, p);
            return;
        }
        if (s != HAS || !inEnd(p)) return;
        save(e, p);
        p.getPersistentDataContainer().set(key("celestial_life"), PersistentDataType.BYTE, LOST);
        HM.LuckyDemon.managers.StatsManager.get().celestial(p, true);
        ScoreboardManager.getInstance().updateTabName(p);
        resist(p);

        Component cause = e.deathMessage();
        String plain = cause == null ? "" : PlainTextComponentSerializer.plainText().serialize(cause);
        Component msg = MessageUtils.format("<aqua>¡<dark_aqua><bold>" + p.getName()
                + "</bold><aqua> ha perdido su vida celestial! Queda con Resistencia 100 hasta que caiga el Permadeath Demon.");
        if (!plain.isEmpty()) msg = msg.append(Component.newline()).append(Component.text(plain, NamedTextColor.AQUA));
        Bukkit.broadcast(msg);
        DeathTitle.play(p, "<aqua><bold>Vida celestial perdida");
        // Como en una muerte normal: primero el titulo para todos y a los 5 s el corazon (celeste) solo para el
        Bukkit.getScheduler().runTaskLater(HMPlugin.getInstance(), () -> HeartAnimation.playCelestial(p,
                LivesManager.getInstance().getLives(p), LivesManager.getInstance().getMaxLives()), 100L);
    }

    /** Cancela la muerte con la vida llena; si fue el vacío, vuelve a la plataforma del End (o al spawn). */
    private static void save(PlayerDeathEvent e, Player p) {
        e.setCancelled(true);
        e.setReviveHealth(p.getAttribute(Attribute.MAX_HEALTH).getValue());
        World w = p.getWorld();
        if (p.getLocation().getY() >= w.getMinHeight()) return;
        Location to = w.getEnvironment() == World.Environment.THE_END
                ? new Location(w, 100.5, 50, 0.5) : w.getSpawnLocation();
        Bukkit.getScheduler().runTask(HMPlugin.getInstance(), () -> {
            p.setVelocity(new Vector());
            p.setFallDistance(0);
            p.teleport(to);
        });
    }
}
