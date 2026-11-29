package HM.LuckyDemon.utils;

import HM.LuckyDemon.HMPlugin;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.object.ObjectContents;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import java.time.Duration;

/**
 * Titulo de muerte para todos: la cabeza del jugador recibe un golpe como en el juego (se pone roja
 * 10 ticks y sale empujada) al lado de "Una vida menos" o "¡Permadeath!" si era la ultima vida.
 * La cabeza se mueve con los espacios de la fuente hmplugin:shift del resource pack (1 a 4 unidades).
 */
public final class DeathTitle {

    private static final Key SHIFT = Key.key("hmplugin", "shift");
    private static final int HIT = 30;                           // 0.5 s de fade in + 1 s quieto antes del golpe
    private static final int[] KNOCK = {3, 3, 2, 1, 0, -1, 0};    // desplazamiento por tick despues del golpe
    private static final int RED_TICKS = 10;                     // lo que dura el rojo de dano en Minecraft

    private static final Title.Times FIRST = Title.Times.times(Duration.ofMillis(500), Duration.ofMillis(3000), Duration.ofMillis(1000));
    private static final Title.Times FRAME = Title.Times.times(Duration.ZERO, Duration.ofMillis(2500), Duration.ofMillis(1000));

    private DeathTitle() {
    }

    public static void play(Player victim, boolean permadeath) {
        // Sin texturas (offline-mode sin plugin de skins) solo el nombre: el cliente busca la skin en Mojang
        ObjectContents head = victim.getPlayerProfile().hasTextures()
                ? ObjectContents.playerHead(victim)
                : ObjectContents.playerHead(victim.getName());
        Component text = MessageUtils.format(permadeath ? "<red><bold>¡Permadeath!" : "<red><bold>Una vida menos");
        Component subtitle = MessageUtils.format("<gray>" + victim.getName() + " ha muerto");

        new BukkitRunnable() {
            int tick = 0;

            @Override
            public void run() {
                int i = tick - HIT;
                if (tick == 0) {
                    show(Title.title(frame(head, text, 0, false), subtitle, FIRST));
                } else if (i >= 0 && i < Math.max(KNOCK.length, RED_TICKS) + 1) {
                    if (i == 0) {
                        for (Player p : Bukkit.getOnlinePlayers()) {
                            p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_ATTACK_STRONG, 1.0f, 0.8f);
                        }
                    }
                    int x = i < KNOCK.length ? KNOCK[i] : 0;
                    show(Title.title(frame(head, text, x, i < RED_TICKS), subtitle, FRAME));
                } else if (tick > HIT) {
                    cancel();
                }
                tick++;
            }
        }.runTaskTimer(HMPlugin.getInstance(), 0L, 1L);
    }

    private static void show(Title title) {
        for (Player p : Bukkit.getOnlinePlayers()) p.showTitle(title);
    }

    // [espacio 4+x][cabeza][espacio 4-x]texto[espacio 4]: el ancho total no cambia, solo se mueve la cabeza
    private static Component frame(ObjectContents head, Component text, int x, boolean red) {
        return Component.text()
                .append(space(4 + x))
                .append(Component.object(head).color(red ? NamedTextColor.RED : NamedTextColor.WHITE))
                .append(space(4 - x))
                .append(text)
                .append(space(4))
                .build();
    }

    private static Component space(int units) {
        StringBuilder sb = new StringBuilder();
        for (; units > 0; units -= 4) sb.append((char) (0xE200 + Math.min(units, 4) - 1));
        return Component.text(sb.toString()).font(SHIFT);
    }
}
