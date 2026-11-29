package HM.LuckyDemon.events;

import HM.LuckyDemon.HMPlugin;
import HM.LuckyDemon.managers.GameManager;
import io.papermc.paper.datacomponent.item.ResolvableProfile;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Vindicator;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataType;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * DÍA 70: el jugador que pierde su última vida deja un Maniquí con su skin, su armadura y lo que tenía en las manos,
 * que ataca a los vivos y nunca desaparece. Al matarlo suelta todo el inventario del jugador.
 * El Maniquí no tiene IA: lo lleva un vindicator invisible ("conductor") que camina y elige objetivo, y cada tick el
 * Maniquí se pone en su sitio y pega él (así la muerte sale a nombre del jugador).
 */
public class MannequinListener implements Listener {

    private static final double REACH = 3.0;
    private static final int ATTACK_COOLDOWN = 20; // ticks entre golpes

    /** Maniquí cargado -> su conductor (null si todavía no tiene). */
    private static final Map<UUID, UUID> active = new HashMap<>();
    private static final Map<UUID, Integer> cooldown = new HashMap<>();

    private static NamespacedKey key(String name) {
        return new NamespacedKey(HMPlugin.getInstance(), name);
    }

    public MannequinListener() {
        // Los chunks del spawn cargan antes de registrar el listener
        for (World w : Bukkit.getWorlds()) {
            for (Mannequin m : w.getEntitiesByClass(Mannequin.class)) track(m);
        }
        Bukkit.getScheduler().runTaskTimer(HMPlugin.getInstance(), this::tick, 1L, 1L);
    }

    /** Llamado al perder la última vida. Se queda con todo el inventario (con KeepInventory sigue en el jugador). */
    public static void spawn(Player p, Location death, PlayerDeathEvent e) {
        if (GameManager.getInstance().getDay() < 70) return;
        PlayerInventory inv = p.getInventory();
        ItemStack[] items = Arrays.stream(inv.getContents())
                .filter(i -> i != null && !i.getType().isAir()).toArray(ItemStack[]::new);
        Mannequin mannequin = death.getWorld().spawn(spot(death), Mannequin.class, m -> {
            m.setProfile(ResolvableProfile.resolvableProfile(p.getPlayerProfile()));
            m.customName(Component.text(p.getName(), NamedTextColor.DARK_RED));
            m.setCustomNameVisible(true);
            m.setDescription(Component.text("Maniquí", NamedTextColor.GRAY));
            m.setPersistent(true);
            // El Maniquí no trae daño de ataque: con el atributo, la espada suma su daño como en un jugador
            if (m.getAttribute(Attribute.ATTACK_DAMAGE) == null) m.registerAttribute(Attribute.ATTACK_DAMAGE);
            m.getAttribute(Attribute.ATTACK_DAMAGE).setBaseValue(1.0);
            m.getEquipment().setArmorContents(inv.getArmorContents().clone());
            m.getEquipment().setItemInMainHand(inv.getItemInMainHand().clone());
            m.getEquipment().setItemInOffHand(inv.getItemInOffHand().clone());
            m.getPersistentDataContainer().set(key("mannequin_items"), PersistentDataType.BYTE_ARRAY,
                    ItemStack.serializeItemsAsBytes(items));
        });
        // Las cosas pasan al Maniquí: el jugador se queda sin nada (si vuelve con /hm resetlives no se duplican)
        e.getDrops().clear();
        inv.clear();
        track(mannequin);
    }

    /** Hueco libre al lado del monumento (la valla ocupa el bloque donde murió). */
    private static Location spot(Location death) {
        Block b = death.getBlock();
        for (BlockFace f : new BlockFace[]{BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST}) {
            Block r = b.getRelative(f);
            if (r.isPassable() && r.getRelative(BlockFace.UP).isPassable()) return r.getLocation().add(0.5, 0, 0.5);
        }
        return b.getLocation().add(0.5, 2, 0.5);
    }

    private static void track(Mannequin m) {
        if (!m.getPersistentDataContainer().has(key("mannequin_items"))) return;
        String driver = m.getPersistentDataContainer().get(key("mannequin_driver"), PersistentDataType.STRING);
        active.put(m.getUniqueId(), driver == null ? null : UUID.fromString(driver));
    }

    private static Vindicator newDriver(Mannequin m) {
        Vindicator v = m.getWorld().spawn(m.getLocation(), Vindicator.class, d -> {
            d.setInvisible(true);
            d.setSilent(true);
            d.setPersistent(true);
            d.setRemoveWhenFarAway(false);
            d.setCanPickupItems(false);
            d.setCanJoinRaid(false);
            d.getEquipment().clear();
            d.getAttribute(Attribute.ATTACK_DAMAGE).setBaseValue(0);
            d.getPersistentDataContainer().set(key("skip_effects"), PersistentDataType.BYTE, (byte) 1);
            d.getPersistentDataContainer().set(key("transformed_mob"), PersistentDataType.BYTE, (byte) 1);
            d.getPersistentDataContainer().set(key("mannequin_owner"), PersistentDataType.STRING,
                    m.getUniqueId().toString());
        });
        m.getPersistentDataContainer().set(key("mannequin_driver"), PersistentDataType.STRING, v.getUniqueId().toString());
        return v;
    }

    private void tick() {
        for (Iterator<Map.Entry<UUID, UUID>> it = active.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, UUID> en = it.next();
            if (!(Bukkit.getEntity(en.getKey()) instanceof Mannequin m) || !m.isValid()) {
                it.remove(); // descargado o muerto; vuelve con EntitiesLoadEvent
                continue;
            }
            Vindicator driver = en.getValue() != null && Bukkit.getEntity(en.getValue()) instanceof Vindicator v
                    && v.isValid() ? v : null;
            if (driver == null) {
                driver = newDriver(m);
                en.setValue(driver.getUniqueId());
            }
            Location to = driver.getLocation();
            m.teleport(to);
            int cd = cooldown.getOrDefault(m.getUniqueId(), 0);
            if (cd > 0) {
                cooldown.put(m.getUniqueId(), cd - 1);
                continue;
            }
            LivingEntity target = driver.getTarget();
            if (target != null && target.isValid() && target.getWorld() == m.getWorld()
                    && target.getLocation().distanceSquared(to) <= REACH * REACH) {
                AttributeInstance dmg = m.getAttribute(Attribute.ATTACK_DAMAGE);
                m.swingMainHand();
                target.damage(dmg != null ? dmg.getValue() : 1.0, DamageSource.builder(DamageType.MOB_ATTACK)
                        .withCausingEntity(m).withDirectEntity(m).build());
                cooldown.put(m.getUniqueId(), ATTACK_COOLDOWN);
            }
        }
    }

    @EventHandler
    public void onEntitiesLoad(EntitiesLoadEvent e) {
        for (Entity en : e.getEntities()) {
            if (en instanceof Mannequin m) track(m);
        }
        // Conductores sin su Maniquí (shortcut: si el Maniquí carga en otro chunk después, se le hace uno nuevo)
        for (Entity en : e.getEntities()) {
            String owner = en.getPersistentDataContainer().get(key("mannequin_owner"), PersistentDataType.STRING);
            if (owner != null && !active.containsKey(UUID.fromString(owner))) en.remove();
        }
    }

    /** El conductor no recibe daño: los golpes de jugadores (y sus flechas) van al Maniquí. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onDriverDamage(EntityDamageEvent e) {
        String owner = e.getEntity().getPersistentDataContainer().get(key("mannequin_owner"), PersistentDataType.STRING);
        if (owner == null) return;
        e.setCancelled(true);
        if (!(e instanceof EntityDamageByEntityEvent ev)) return;
        Entity damager = ev.getDamager();
        if (damager instanceof Projectile pr && pr.getShooter() instanceof Entity shooter) damager = shooter;
        if (damager instanceof Player && Bukkit.getEntity(UUID.fromString(owner)) instanceof Mannequin m) {
            m.damage(e.getDamage(), damager);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onMannequinDeath(EntityDeathEvent e) {
        if (!(e.getEntity() instanceof Mannequin m)) return;
        byte[] data = m.getPersistentDataContainer().get(key("mannequin_items"), PersistentDataType.BYTE_ARRAY);
        if (data == null) return;
        e.getDrops().clear();
        e.getDrops().addAll(Arrays.asList(ItemStack.deserializeItemsFromBytes(data)));
        UUID driver = active.remove(m.getUniqueId());
        cooldown.remove(m.getUniqueId());
        if (driver != null && Bukkit.getEntity(driver) != null) Bukkit.getEntity(driver).remove();
    }
}
