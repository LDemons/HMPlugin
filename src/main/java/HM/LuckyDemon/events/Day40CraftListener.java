package HM.LuckyDemon.events;

import HM.LuckyDemon.managers.GameManager;
import HM.LuckyDemon.recipes.RecipeManager;
import org.bukkit.block.ShulkerBox;
import org.bukkit.inventory.meta.BlockStateMeta;
import HM.LuckyDemon.utils.MessageUtils;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.inventory.ItemStack;

/**
 * DÍA 40+: Bloquea el crafteo de antorchas y antorchas de redstone
 */
public class Day40CraftListener implements Listener {

    /** Descraftear Shulker Box: solo día 40+ y con la caja vacía (si no, se perdería lo que tiene dentro). */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onShulkerBoxToShells(PrepareItemCraftEvent e) {
        if (!(e.getRecipe() instanceof org.bukkit.Keyed keyed)
                || !keyed.getKey().getKey().equals(RecipeManager.SHULKER_SHELLS_KEY)) {
            return;
        }
        if (GameManager.getInstance().getDay() < 40) {
            e.getInventory().setResult(null);
            return;
        }
        for (ItemStack item : e.getInventory().getMatrix()) {
            if (item != null && item.getItemMeta() instanceof BlockStateMeta meta
                    && meta.getBlockState() instanceof ShulkerBox box && !box.getInventory().isEmpty()) {
                e.getInventory().setResult(null);
                return;
            }
        }
    }

    /** Super y Hyper Golden Apple + se habilitan el día 40. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onGoldenApplePlus(PrepareItemCraftEvent e) {
        if (e.getRecipe() instanceof org.bukkit.Keyed keyed
                && (keyed.getKey().getKey().equals("super_gap") || keyed.getKey().getKey().equals("hyper_gap"))
                && GameManager.getInstance().getDay() < 40) {
            e.getInventory().setResult(null);
        }
        // DÍA 60: Elytras de Netherite Infernal
        if (e.getRecipe() instanceof org.bukkit.Keyed keyed && keyed.getKey().getKey().equals("infernal_elytra")
                && GameManager.getInstance().getDay() < 60) {
            e.getInventory().setResult(null);
        }
        // DÍA 70: Antibombas
        if (e.getRecipe() instanceof org.bukkit.Keyed keyed && keyed.getKey().getKey().equals("antibomb")
                && GameManager.getInstance().getDay() < 70) {
            e.getInventory().setResult(null);
        }
        // DÍA 20 al 29: Notch con calavera de esqueleto
        if (e.getRecipe() instanceof org.bukkit.Keyed keyed && keyed.getKey().getKey().equals("skull_to_notch")
                && (GameManager.getInstance().getDay() < 20 || GameManager.getInstance().getDay() >= 30)) {
            e.getInventory().setResult(null);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPrepareCraft(PrepareItemCraftEvent e) {
        // Solo aplicar desde día 40
        if (GameManager.getInstance().getDay() < 40) {
            return;
        }

        ItemStack result = e.getInventory().getResult();

        if (result == null) {
            return;
        }

        Material resultType = result.getType();

        // Bloquear antorchas normales, antorchas de alma y antorchas de redstone
        if (resultType == Material.TORCH ||
                resultType == Material.SOUL_TORCH ||
                resultType == Material.REDSTONE_TORCH) {

            // Cancelar el crafteo
            e.getInventory().setResult(null);

        }
    }
}