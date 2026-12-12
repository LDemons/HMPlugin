package HM.LuckyDemon.events;

import HM.LuckyDemon.HMPlugin;
import HM.LuckyDemon.items.HMItems;
import HM.LuckyDemon.managers.GameManager;
import HM.LuckyDemon.utils.MessageUtils;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.AreaEffectCloud;
import org.bukkit.entity.Armadillo;
import org.bukkit.entity.Creeper;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Silverfish;
import org.bukkit.entity.Vindicator;
import org.bukkit.entity.Warden;
import org.bukkit.entity.BreezeWindCharge;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDamageEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityInteractEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.weather.ThunderChangeEvent;
import org.bukkit.event.weather.WeatherChangeEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.concurrent.ThreadLocalRandom;

/** Mecánicas del día 80 que no son mobs al aparecer (esos están en DifficultyManager.replaceDay40Mob). */
public class Day80Listener implements Listener {

    public static final int DAY = 80;
    private static final double SAFE_FALL = 1.5; // vanilla 3; un salto normal cae 1,25 y no debe doler
    private static final int MAX_FOOD = 10; // media barra
    private static final long FRIENDLY_HIT_MS = 10 * 60 * 1000L;
    private static final int BORDER_SIZE = 1000;
    private static final int BORDER_START_HOUR = 16; // como el contador del Orbe de Vida: de 16:00 a 00:00 (Nacho)
    private static final BossBar borderBar = BossBar.bossBar(Component.empty(), 1f, BossBar.Color.RED,
            BossBar.Overlay.PROGRESS);
    private static boolean borderBarShown;
    private static final int STORM_TICKS = 20 * 60 * 60 * 24 * 365; // "para siempre": se renueva sola

    private int ticks;

    public Day80Listener() {
        Bukkit.getScheduler().runTaskTimer(HMPlugin.getInstance(), this::tick, 20L, 20L);
        Bukkit.getScheduler().runTaskTimer(HMPlugin.getInstance(), this::fastTick, 20L, 2L);
    }

    private static boolean on() {
        return GameManager.getInstance().getDay() >= DAY;
    }

    private static NamespacedKey key(String name) {
        return new NamespacedKey(HMPlugin.getInstance(), name);
    }

    private static boolean playing(Player p) {
        return p.getGameMode() == GameMode.SURVIVAL || p.getGameMode() == GameMode.ADVENTURE;
    }

    private static ThreadLocalRandom random() {
        return ThreadLocalRandom.current();
    }

    // ========== CADA SEGUNDO ==========

    private void tick() {
        boolean d80 = on();
        for (Player p : Bukkit.getOnlinePlayers()) {
            // Daño de caída desde 2 bloques (se devuelve al valor normal si el día baja)
            AttributeInstance fall = p.getAttribute(Attribute.SAFE_FALL_DISTANCE);
            if (fall != null) {
                double want = d80 ? SAFE_FALL : fall.getDefaultValue();
                if (fall.getBaseValue() != want) fall.setBaseValue(want);
            }
            if (!d80 || !playing(p)) continue;

            // Media barra de hambre
            if (p.getFoodLevel() > MAX_FOOD) p.setFoodLevel(MAX_FOOD);
            if (p.getSaturation() > MAX_FOOD) p.setSaturation(MAX_FOOD);

            // Pisar césped envenena
            if (p.getLocation().subtract(0, 0.1, 0).getBlock().getType() == Material.GRASS_BLOCK
                    && !p.hasPotionEffect(PotionEffectType.POISON)) {
                p.addPotionEffect(new PotionEffect(PotionEffectType.POISON, 60, 0));
            }

            // Estar pegado a otro jugador (2 bloques) hace medio corazón por segundo
            for (Player other : p.getLocation().getNearbyPlayers(2)) {
                if (other != p && playing(other) && !HM.LuckyDemon.managers.ScoreboardManager.isGuest(other)) {
                    p.damage(1.0, DamageSource.builder(DamageType.GENERIC).build());
                    break;
                }
            }

            // Vindicators: nube de Hambre de 5 bloques
            if (!p.getLocation().getNearbyEntitiesByType(Vindicator.class, 5).isEmpty()) {
                p.addPotionEffect(new PotionEffect(PotionEffectType.HUNGER, 60, 1));
            }
        }
        if (!d80) return;

        for (Vindicator v : vindicatorsNearPlayers()) {
            Location c = v.getLocation().add(0, 0.5, 0);
            for (int i = 0; i < 12; i++) {
                double a = random().nextDouble(Math.PI * 2), r = random().nextDouble(5);
                v.getWorld().spawnParticle(Particle.ENTITY_EFFECT, c.clone().add(Math.cos(a) * r, 0, Math.sin(a) * r),
                        1, 0, 0, 0, 0, Color.fromRGB(0x587653));
            }
        }

        // Wardens de Aldea: enojados con todo lo que tengan cerca (jugadores y mobs)
        for (World w : Bukkit.getWorlds()) {
            for (Warden warden : w.getEntitiesByClass(Warden.class)) {
                if (!warden.getPersistentDataContainer().has(key("village_warden"))) continue;
                for (LivingEntity near : warden.getLocation().getNearbyLivingEntities(24)) {
                    if (near instanceof Warden || (near instanceof Player pl && !playing(pl))) continue;
                    if (warden.getAnger(near) < 100) warden.setAnger(near, 100);
                }
            }
        }

        deathTrainForever();
        shrinkBorder();
    }

    private static java.util.Set<Vindicator> vindicatorsNearPlayers() {
        java.util.Set<Vindicator> set = new java.util.HashSet<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            set.addAll(p.getLocation().getNearbyEntitiesByType(Vindicator.class, 16));
        }
        return set;
    }

    /** El Death Train no se acaba: tormenta fija en el Overworld, siempre marcada como Death Train. */
    private static void deathTrainForever() {
        World w = Bukkit.getWorlds().get(0);
        if (!w.hasStorm()) w.setStorm(true);
        if (!w.isThundering()) w.setThundering(true);
        if (w.getWeatherDuration() < STORM_TICKS / 2) w.setWeatherDuration(STORM_TICKS);
        if (w.getThunderDuration() < STORM_TICKS / 2) w.setThunderDuration(STORM_TICKS);
        if (!HMPlugin.getInstance().getBeginningManager().isDeathTrain()) {
            HMPlugin.getInstance().getBeginningManager().startDeathTrain();
            Bukkit.broadcast(MessageUtils.format("<dark_red><bold>El Death Train ya no se acaba nunca."));
        }
    }

    /**
     * Una sola vez: el día 80 a las 16:00 el borde del Overworld empieza a bajar a 1000 x 1000 (centro en el
     * spawn) y llega a las 00:00, con una barra como la del Orbe de Vida. Si el server estaba apagado ese rato,
     * se cierra en 1 minuto al día siguiente.
     */
    private static void shrinkBorder() {
        World w = Bukkit.getWorlds().get(0);
        var pdc = w.getPersistentDataContainer();
        if (!pdc.has(key("border_80"))) {
            int day = GameManager.getInstance().getDay();
            if (day == DAY && LocalTime.now().getHour() < BORDER_START_HOUR) return;
            pdc.set(key("border_80"), PersistentDataType.BYTE, (byte) 1);
            WorldBorder border = w.getWorldBorder();
            if (border.getSize() <= BORDER_SIZE) return;
            long seconds = day == DAY ? java.time.Duration.between(LocalDateTime.now(),
                    LocalDate.now().plusDays(1).atStartOfDay()).getSeconds() : 60;
            pdc.set(key("border_80_end"), PersistentDataType.LONG, System.currentTimeMillis() + seconds * 1000);
            border.setCenter(w.getSpawnLocation());
            border.setSize(BORDER_SIZE, Math.max(1, seconds));
            Bukkit.broadcast(MessageUtils.format("<dark_red><bold>¡El borde del mundo se cierra!</bold> <red>A las "
                    + "00:00 quedará en 1000 x 1000 alrededor del spawn."));
        }
        long left = (pdc.getOrDefault(key("border_80_end"), PersistentDataType.LONG, 0L)
                - System.currentTimeMillis()) / 1000;
        if (left > 0) {
            borderBar.name(MessageUtils.format(String.format("<red><bold>%02d:%02d:%02d</bold> para que el borde "
                    + "llegue a 1000 x 1000 <gray>(ahora %d)", left / 3600, left % 3600 / 60, left % 60,
                    (int) w.getWorldBorder().getSize())));
            borderBar.progress(Math.max(0f, Math.min(1f, left / (float) ((24 - BORDER_START_HOUR) * 3600))));
            for (Player p : Bukkit.getOnlinePlayers()) p.showBossBar(borderBar);
            borderBarShown = true;
        } else if (borderBarShown) {
            for (Player p : Bukkit.getOnlinePlayers()) p.hideBossBar(borderBar);
            borderBarShown = false;
        }
    }

    // ========== CADA 2 TICKS ==========

    private void fastTick() {
        if (!on()) return;
        ticks++;
        for (World w : Bukkit.getWorlds()) {
            if (ticks % 5 == 0 && !HM.LuckyDemon.labyrinth.LabyrinthManager.isLabyrinth(w)) {
                for (Silverfish s : w.getEntitiesByClass(Silverfish.class)) {
                    bedrockTrail(s.getLocation().subtract(0, 0.1, 0).getBlock());
                }
            }
        }
        if (ticks % 5 == 0) {
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (playing(p)) {
                    touchTorch(p, p.getLocation().getBlock());
                    touchTorch(p, p.getEyeLocation().getBlock());
                }
            }
        }
    }

    /** Silverfish: el bloque que pisan pasa a bedrock (no cofres, spawners ni el portal del End). */
    private static void bedrockTrail(Block b) {
        Material t = b.getType();
        if (!t.isSolid() || t == Material.BEDROCK || t == Material.END_PORTAL_FRAME || t == Material.BARRIER
                || t == Material.REINFORCED_DEEPSLATE || b.getState(false) instanceof org.bukkit.block.TileState) return;
        b.setType(Material.BEDROCK, false);
    }

    /** Antorchas: 1 corazón de daño; antorchas de redstone: fuego. */
    private static void touchTorch(Player p, Block b) {
        Material t = b.getType();
        if (t == Material.REDSTONE_TORCH || t == Material.REDSTONE_WALL_TORCH) {
            p.setFireTicks(Math.max(p.getFireTicks(), 100));
        } else if (t.name().endsWith("TORCH")) {
            p.damage(2.0, DamageSource.builder(DamageType.GENERIC).build());
        }
    }

    // ========== GOLPES ==========

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        if (!on()) return;
        Entity causing = e.getDamageSource().getCausingEntity();
        Entity direct = e.getDamageSource().getDirectEntity();

        if (e.getEntity() instanceof Player victim && causing instanceof Player attacker && attacker != victim) {
            // Flechas y explosiones de jugadores: x3 a otros jugadores
            boolean explosion = e.getCause() == EntityDamageEvent.DamageCause.ENTITY_EXPLOSION
                    || e.getCause() == EntityDamageEvent.DamageCause.BLOCK_EXPLOSION;
            if (direct instanceof Projectile || explosion) {
                e.setDamage(e.getDamage() * 3);
            }
            // Fuego amigo: -1 corazón máximo durante 10 min (se suman)
            addFriendlyHit(victim);
        }

        // Pegarle a un mob: 1% de Fatiga Minera III 5 s
        if (direct instanceof Player p && !(e.getEntity() instanceof Player) && e.getEntity() instanceof LivingEntity
                && random().nextInt(100) == 0) {
            p.addPotionEffect(new PotionEffect(PotionEffectType.MINING_FATIGUE, 100, 2));
        }

        // Armadillos con Espinas X: el que les pega recibe 1-4 de daño (como Espinas a nivel 10)
        if (e.getEntity() instanceof Armadillo armadillo && causing instanceof LivingEntity attacker
                && attacker != armadillo && e.getCause() != EntityDamageEvent.DamageCause.THORNS) {
            attacker.damage(1 + random().nextInt(4), DamageSource.builder(DamageType.THORNS)
                    .withDirectEntity(armadillo).withCausingEntity(armadillo).build());
        }
    }

    /** Un golpe de mob a un escudo lo rompe (el Escudo Legendario no, es irrompible). */
    @SuppressWarnings("deprecation")
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onShieldHit(EntityDamageByEntityEvent e) {
        if (!on() || !(e.getEntity() instanceof Player p) || !p.isBlocking()
                || !(e.getDamageSource().getCausingEntity() instanceof Mob)
                || !e.isApplicable(EntityDamageEvent.DamageModifier.BLOCKING)
                || e.getDamage(EntityDamageEvent.DamageModifier.BLOCKING) >= 0) return;
        EquipmentSlot hand = p.getActiveItemHand();
        ItemStack shield = p.getInventory().getItem(hand);
        if (shield.getType() != Material.SHIELD || HMItems.isItem(shield, "legendary_shield")) return;
        Bukkit.getScheduler().runTask(HMPlugin.getInstance(), () -> {
            p.clearActiveItem();
            p.getInventory().setItem(hand, null);
            p.broadcastSlotBreak(hand);
        });
    }

    /** Guarda cuándo vence cada golpe de fuego amigo (PDC, en milisegundos reales). */
    private static void addFriendlyHit(Player p) {
        long[] hits = p.getPersistentDataContainer().getOrDefault(key("friendly_hits"), PersistentDataType.LONG_ARRAY,
                new long[0]);
        long[] more = Arrays.copyOf(hits, hits.length + 1);
        more[hits.length] = System.currentTimeMillis() + FRIENDLY_HIT_MS;
        p.getPersistentDataContainer().set(key("friendly_hits"), PersistentDataType.LONG_ARRAY, more);
        MessageUtils.send(p, "<red>Un compañero te golpeó: pierdes 1 corazón máximo durante 10 minutos.");
        Bukkit.getScheduler().runTask(HMPlugin.getInstance(), () -> PlayerListener.updateHealth(p));
    }

    /** Golpes de fuego amigo que siguen activos (borra los vencidos). Lo usa PlayerListener.updateHealth. */
    public static int friendlyHits(Player p) {
        long[] hits = p.getPersistentDataContainer().get(key("friendly_hits"), PersistentDataType.LONG_ARRAY);
        if (hits == null) return 0;
        long now = System.currentTimeMillis();
        long[] alive = Arrays.stream(hits).filter(t -> t > now).toArray();
        if (alive.length == 0) {
            p.getPersistentDataContainer().remove(key("friendly_hits"));
        } else if (alive.length != hits.length) {
            p.getPersistentDataContainer().set(key("friendly_hits"), PersistentDataType.LONG_ARRAY, alive);
        }
        return alive.length;
    }

    // ========== BLOQUES ==========

    /** Picar piedra o pizarra: 5% de romper la herramienta, salvo con Irrompibilidad III (o irrompible). */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onStoneBreak(BlockBreakEvent e) {
        Player p = e.getPlayer();
        ItemStack tool = p.getInventory().getItemInMainHand();
        if (!on() || !playing(p) || !Tag.BASE_STONE_OVERWORLD.isTagged(e.getBlock().getType())
                || tool.getType().getMaxDurability() <= 0 || tool.getEnchantmentLevel(Enchantment.UNBREAKING) >= 3
                || (tool.hasItemMeta() && tool.getItemMeta().isUnbreakable()) || random().nextInt(100) >= 5) return;
        p.getInventory().setItemInMainHand(null);
        p.broadcastSlotBreak(EquipmentSlot.HAND);
        p.sendActionBar(MessageUtils.format("<red>¡Tu herramienta se partió contra la piedra!"));
    }

    /** Botones y placas de presión: 1.000.000 de daño. Pegarle a una antorcha también duele. */
    @EventHandler(ignoreCancelled = false)
    public void onInteract(PlayerInteractEvent e) {
        Block b = e.getClickedBlock();
        if (!on() || b == null || !playing(e.getPlayer())) return;
        boolean plate = e.getAction() == Action.PHYSICAL && Tag.PRESSURE_PLATES.isTagged(b.getType());
        boolean button = e.getAction() == Action.RIGHT_CLICK_BLOCK && Tag.BUTTONS.isTagged(b.getType());
        if (plate || button) {
            e.getPlayer().damage(1_000_000, DamageSource.builder(DamageType.GENERIC).build());
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onMobPlate(EntityInteractEvent e) {
        if (on() && e.getEntity() instanceof LivingEntity living && Tag.PRESSURE_PLATES.isTagged(e.getBlock().getType())) {
            living.damage(1_000_000, DamageSource.builder(DamageType.GENERIC).build());
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onTorchHit(BlockDamageEvent e) {
        if (on() && playing(e.getPlayer())) touchTorch(e.getPlayer(), e.getBlock());
    }

    // ========== COMIDA ==========

    /** No se puede llenar más de media barra. */
    @EventHandler(ignoreCancelled = true)
    public void onFood(FoodLevelChangeEvent e) {
        if (on() && e.getFoodLevel() > MAX_FOOD) e.setFoodLevel(MAX_FOOD);
    }

    /** Agarrar experiencia hace daño: medio corazón por orbe (la invulnerabilidad de 0,5 s limita las rachas). */
    @EventHandler(ignoreCancelled = true)
    public void onXp(com.destroystokyo.paper.event.player.PlayerPickupExperienceEvent e) {
        if (on()) e.getPlayer().damage(1.0);
    }

    /**
     * Manzana Eterna: no se gasta. Con setReplacement se seguía gastando (Nacho), así que se cancela el comer (el
     * servidor le devuelve el item al cliente) y se aplica a mano lo de una manzana dorada, con 1 min de cooldown.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEternalApple(PlayerItemConsumeEvent e) {
        if (!HMItems.isItem(e.getItem(), "eternal_apple")) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        p.setFoodLevel(Math.min(20, p.getFoodLevel() + 4));
        p.setSaturation(Math.min(p.getFoodLevel(), p.getSaturation() + 9.6f));
        p.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 100, 1));
        p.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 20 * 120, 0));
        p.setCooldown(e.getItem(), 20 * 60);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_PLAYER_BURP, 0.5f, 1f);
    }

    /**
     * Manzanas doradas normales (no la Super/Hyper ni la Eterna): no curan (sin Regeneración ni Absorción) y dan
     * Resistencia IV 30 s.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEat(PlayerItemConsumeEvent e) {
        if (!on() || e.getItem().getType() != Material.GOLDEN_APPLE) return;
        Player p = e.getPlayer();
        if (e.getItem().hasItemMeta() && (e.getItem().getItemMeta().getPersistentDataContainer().has(key("gap_type"))
                || e.getItem().getItemMeta().getPersistentDataContainer().has(key("permadeath_item")))) return;
        Bukkit.getScheduler().runTask(HMPlugin.getInstance(), () -> {
            p.removePotionEffect(PotionEffectType.REGENERATION);
            p.removePotionEffect(PotionEffectType.ABSORPTION);
            p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 20 * 30, 3));
        });
    }

    // ========== MOBS ==========

    /** Creepers: al explotar dejan una nube de Wither III y Veneno II de 30 s. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCreeperExplode(EntityExplodeEvent e) {
        if (!on() || !(e.getEntity() instanceof Creeper)) return;
        e.getLocation().getWorld().spawn(e.getLocation(), AreaEffectCloud.class, cloud -> {
            cloud.setRadius(4f);
            cloud.setRadiusPerTick(0f);
            cloud.setDuration(20 * 30);
            cloud.setWaitTime(0);
            cloud.setReapplicationDelay(20);
            cloud.setColor(Color.fromRGB(0x352A27));
            cloud.addCustomEffect(new PotionEffect(PotionEffectType.WITHER, 100, 2), true);
            cloud.addCustomEffect(new PotionEffect(PotionEffectType.POISON, 100, 1), true);
        });
    }

    /** Las cargas de viento de los Breeze lanzan unos 30 bloques. */
    @EventHandler
    public void onWindCharge(ProjectileHitEvent e) {
        if (!on() || !(e.getEntity() instanceof BreezeWindCharge charge)) return;
        Location at = charge.getLocation();
        // Al tick siguiente, para pisar el empujón normal de la explosión
        Bukkit.getScheduler().runTask(HMPlugin.getInstance(), () -> {
            for (Player p : at.getNearbyPlayers(3)) {
                if (!playing(p)) continue;
                Vector away = p.getLocation().toVector().subtract(at.toVector()).setY(0);
                if (away.lengthSquared() < 0.01) away = charge.getVelocity().setY(0);
                if (away.lengthSquared() < 0.01) away = new Vector(1, 0, 0);
                p.setVelocity(away.normalize().multiply(3).setY(1.0));
            }
        });
    }

    // ========== DEATH TRAIN ==========

    /** Ni dormir ni el clima lo terminan. LOWEST: antes de BeginningManager.onStormEnd. */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onWeather(WeatherChangeEvent e) {
        if (on() && !e.toWeatherState() && e.getWorld().equals(Bukkit.getWorlds().get(0))) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onThunder(ThunderChangeEvent e) {
        if (on() && !e.toThunderState() && e.getWorld().equals(Bukkit.getWorlds().get(0))) e.setCancelled(true);
    }
}
