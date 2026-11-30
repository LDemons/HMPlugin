package HM.LuckyDemon.events;

import HM.LuckyDemon.HMPlugin;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.util.Vector;

public class BedrockListener implements Listener {
    private final HMPlugin plugin;

    public BedrockListener(HMPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onPlayerMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();

        // Solo aplicar desde día 30
        // En el Nether nunca (techo y suelo son de bedrock), ni en The Labyrinth: su suelo va sobre bedrock y los
        // bloques más bajos que uno entero (barro, arena de almas) hacían que se leyera la bedrock de abajo
        if (plugin.getDifficultyManager().getCurrentDay() < 30
                || player.getWorld().getEnvironment() == org.bukkit.World.Environment.NETHER
                || HM.LuckyDemon.labyrinth.LabyrinthManager.isLabyrinth(player.getWorld())) {
            return;
        }

        // Verificar si el jugador está parado sobre bedrock
        if (player.getLocation().subtract(0, 1, 0).getBlock().getType() == Material.BEDROCK) {
            // Lanzar al jugador por los aires
            Vector velocity = new Vector(0, 3.0, 0); // Velocidad vertical hacia arriba
            player.setVelocity(velocity);
        }
    }
}