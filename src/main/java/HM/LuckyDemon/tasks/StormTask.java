package HM.LuckyDemon.tasks;

import HM.LuckyDemon.HMPlugin;
import HM.LuckyDemon.managers.GameManager;
import HM.LuckyDemon.utils.MessageUtils;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;

public class StormTask extends BukkitRunnable {

    @Override
    public void run() {
        // Obtenemos el mundo principal
        World world = Bukkit.getWorlds().get(0);

        // SOLO mostramos mensaje si hay tormenta
        if (world.hasStorm()) {
            int secondsLeft = world.getWeatherDuration() / 20;

            // Si la tormenta está a punto de acabar, no mostramos nada (ni en la lluvia acida, que no es Death Train)
            if (secondsLeft <= 0 || HM.LuckyDemon.hmevent.EventManager.isActive("palgato")
                    && !HMPlugin.getInstance().getBeginningManager().isDeathTrain())
                return;

            // >>> CAMBIO: Obtenemos también el DÍA actual <<<
            int currentDay = GameManager.getInstance().getDay();

            // DÍA 25+: durante el Death Train todos los mobs de todos los mundos tienen Fuerza, Velocidad y
            // Resistencia (I; II desde el 50). La lluvia normal no cuenta
            if (currentDay >= 25 && HMPlugin.getInstance().getBeginningManager().isDeathTrain()) {
                int amplifier = currentDay >= 50 ? 1 : 0;
                for (World w : Bukkit.getWorlds()) {
                    applyDeathTrainEffects(w, amplifier);
                }
            }

            // >>> CAMBIO: Fusionamos el mensaje (Día + Tormenta) <<<
            // Así el jugador ve toda la info importante de un vistazo
            Component actionBar = MessageUtils.format(
                    "<gradient:red:gold><bold>PERMADEATH</gradient> <gray>» <yellow>Día " + currentDay +
                            " <gray>| <gradient:aqua:blue>⛈ DEATH TRAIN: <white>"
                            + (currentDay >= 80 ? "para siempre" : MessageUtils.formatTime(secondsLeft)));

            // Se lo enviamos a todos (no durante los creditos)
            if (!HM.LuckyDemon.utils.Credits.running()) for (Player player : Bukkit.getOnlinePlayers()) {
                player.sendActionBar(actionBar);
            }
        }
    }

    private void applyDeathTrainEffects(World world, int amplifier) {
        for (Mob mob : world.getEntitiesByClass(Mob.class)) {
            applyEffectIfNeeded(mob, PotionEffectType.STRENGTH, amplifier);
            applyEffectIfNeeded(mob, PotionEffectType.SPEED, amplifier);
            applyEffectIfNeeded(mob, PotionEffectType.RESISTANCE, amplifier);
        }
    }

    /** Renueva el efecto si falta, es de menor nivel o le quedan < 2 s (no toca los infinitos mas fuertes del mob) */
    private void applyEffectIfNeeded(Mob mob, PotionEffectType type, int amplifier) {
        PotionEffect current = mob.getPotionEffect(type);
        if (current == null || current.getAmplifier() < amplifier
                || (!current.isInfinite() && current.getDuration() < 40)) {
            mob.addPotionEffect(new PotionEffect(type, 100, amplifier, false, false));
        }
    }
}