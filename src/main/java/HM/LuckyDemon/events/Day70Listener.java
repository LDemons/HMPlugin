package HM.LuckyDemon.events;

import HM.LuckyDemon.HMPlugin;
import HM.LuckyDemon.items.HMItems;
import HM.LuckyDemon.managers.GameManager;
import HM.LuckyDemon.utils.MessageUtils;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Warden;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.PotionSplashEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** Mecánicas del día 70 que no son efectos de mobs al aparecer (esas están en DifficultyManager). */
public class Day70Listener implements Listener {

    // Temporizadores por jugador, en segundos jugados en supervivencia (PDC, como el wither_timer del 60)
    public static final int TNT_EVERY = 30 * 60;
    public static final int ANVIL_EVERY = 10 * 60;
    public static final int XP_EVERY = 30 * 60;
    /** Segundos quieto antes del daño por AFK: 5 min, 1 min desde el día 80. */
    public static int afkAfter() {
        return day() >= 80 ? 60 : 5 * 60;
    }
    private static final float BLAST_POWER = 3f; // como un creeper normal (Nacho)

    private static final Map<UUID, Location> lastPos = new HashMap<>();
    private static final Map<UUID, Integer> idle = new HashMap<>();
    private final Set<UUID> burning = new HashSet<>();
    private boolean wasNight;
    private static int slimeRain; // segundos que le quedan a la lluvia de slimes

    public Day70Listener() {
        Bukkit.getScheduler().runTaskTimer(HMPlugin.getInstance(), this::tick, 20L, 20L);
    }

    private static int day() {
        return GameManager.getInstance().getDay();
    }

    public static NamespacedKey key(String name) {
        return new NamespacedKey(HMPlugin.getInstance(), name);
    }

    private static boolean playing(Player p) {
        return p.getGameMode() == GameMode.SURVIVAL || p.getGameMode() == GameMode.ADVENTURE;
    }

    private static ThreadLocalRandom random() {
        return ThreadLocalRandom.current();
    }

    /** Segundos que lleva quieto (para el AFK y /hm timers). */
    public static int idleSeconds(Player p) {
        return idle.getOrDefault(p.getUniqueId(), 0);
    }

    /** Segundos acumulados de un temporizador (tnt_timer, anvil_timer, xp_timer, wither_timer). */
    public static int timer(Player p, String name) {
        return p.getPersistentDataContainer().getOrDefault(key(name), PersistentDataType.INTEGER, 0);
    }

    // ========== CADA SEGUNDO ==========

    private void tick() {
        if (day() < 70) return;
        for (Player p : Bukkit.getOnlinePlayers()) {
            // En The Labyrinth los temporizadores (y el AFK) se quedan quietos hasta salir
            boolean labyrinth = HM.LuckyDemon.labyrinth.LabyrinthManager.isLabyrinth(p.getWorld());
            if (!labyrinth) tickAfk(p);
            if (!playing(p)) continue;
            World w = p.getWorld();
            boolean overworld = w.getEnvironment() == World.Environment.NORMAL;

            if (p.getGameMode() == GameMode.SURVIVAL && !labyrinth) {
                tickTimers(p);
            }

            Block eyes = p.getEyeLocation().getBlock();
            // El sol quema: de día, a cielo abierto y sin tormenta, como a los zombies. El casco protege (sin gastarse)
            if (overworld && w.isDayTime() && !w.hasStorm() && eyes.getLightFromSky() == 15 && !p.isInWater()) {
                ItemStack helmet = p.getInventory().getHelmet();
                if (helmet == null || helmet.isEmpty()) {
                    p.setFireTicks(Math.max(p.getFireTicks(), 160));
                }
            }

            // El fuego no se apaga hasta meterse al agua o tirarse una botella de agua. La lluvia lo apaga en el
            // juego cada tick: ahí el daño se hace a mano
            if (p.getFireTicks() > 0) burning.add(p.getUniqueId());
            if (burning.contains(p.getUniqueId())) {
                if (p.isInWater()) {
                    burning.remove(p.getUniqueId());
                } else if (p.getFireTicks() > 0) {
                    p.setFireTicks(Math.max(p.getFireTicks(), 40));
                } else if (!p.hasPotionEffect(PotionEffectType.FIRE_RESISTANCE)) {
                    p.setFireTicks(40);
                    p.damage(1.0, DamageSource.builder(DamageType.ON_FIRE).build());
                }
            }

            // Techo del Nether (sobre la bedrock): salen ghasts, 1 de cada 10 s por jugador, como mucho 4 a 64 bloques
            if (w.getEnvironment() == World.Environment.NETHER && p.getLocation().getY() >= 128
                    && random().nextInt(10) == 0
                    && p.getLocation().getNearbyEntitiesByType(org.bukkit.entity.Ghast.class, 64).size() < 4) {
                double angle = random().nextDouble(Math.PI * 2), dist = random().nextDouble(20, 40);
                Location at = p.getLocation().add(Math.cos(angle) * dist, random().nextInt(6, 16), Math.sin(angle) * dist);
                if (at.getBlock().isEmpty() && at.clone().add(0, 4, 0).getBlock().isEmpty()) {
                    HMPlugin.getInstance().getDifficultyManager()
                            .applyMobEffects((org.bukkit.entity.LivingEntity) w.spawnEntity(at, EntityType.GHAST));
                }
            }

            // Desde la capa 20 hacia abajo: Slow Falling
            if (overworld && p.getLocation().getY() < 20) {
                p.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 60, 0, true, false));
            }

            // Pisar magma da Wither IV aunque no queme (agachado o con Resistencia al Fuego el bloque no hace daño y
            // Day40MobListener.onMagmaDamage no se entera)
            if (p.getLocation().subtract(0, 0.1, 0).getBlock().getType() == Material.MAGMA_BLOCK) {
                p.addPotionEffect(new PotionEffect(PotionEffectType.WITHER, 20 * 5, 3));
                if (day() >= 80) p.setFireTicks(Math.max(p.getFireTicks(), 100)); // DÍA 80: el magma prende fuego
            }

            // Días impares: la barra se invierte (1 <-> 9) una vez al empezar el día
            PersistentDataContainer pdc = p.getPersistentDataContainer();
            if (day() % 2 == 1 && pdc.getOrDefault(key("inverted_day"), PersistentDataType.INTEGER, 0) != day()) {
                pdc.set(key("inverted_day"), PersistentDataType.INTEGER, day());
                for (int i = 0; i < 4; i++) {
                    ItemStack a = p.getInventory().getItem(i);
                    p.getInventory().setItem(i, p.getInventory().getItem(8 - i));
                    p.getInventory().setItem(8 - i, a);
                }
                MessageUtils.send(p, "<dark_purple>Es un día impar: <light_purple>tu barra de inventario se invirtió.");
                p.playSound(p.getLocation(), Sound.ENTITY_ILLUSIONER_MIRROR_MOVE, 1f, 1f);
            }

            // Muy rara (Nacho): el chunk entero se vuelve arena (1/100000 por segundo, ~1 vez cada 28 h de juego)
            if (overworld && random().nextInt(100000) == 0) {
                sandChunk(p);
            }
        }
        tickSlimeRain();
    }

    private void tickAfk(Player p) {
        Location now = p.getLocation();
        Location before = lastPos.put(p.getUniqueId(), now);
        boolean still = before != null && before.getWorld() == now.getWorld() && before.distanceSquared(now) < 0.01
                && before.getYaw() == now.getYaw() && before.getPitch() == now.getPitch();
        int secs = still ? idle.getOrDefault(p.getUniqueId(), 0) + HM.LuckyDemon.hmevent.EventManager.timerSpeed() : 0;
        idle.put(p.getUniqueId(), secs);
        // 5 min (1 desde el 80) quieto: se ahoga como bajo el agua (1 corazón por segundo) hasta que se mueva
        if (secs >= afkAfter() && playing(p)) {
            p.damage(2.0, DamageSource.builder(DamageType.DROWN).build());
        }
    }

    /** Suma 1 s; si llega al límite vuelve a 0 y devuelve true. */
    private static boolean advance(Player p, String name, int every) {
        int secs = timer(p, name) + HM.LuckyDemon.hmevent.EventManager.timerSpeed(); // Fast Forward: x10
        boolean done = secs >= every;
        p.getPersistentDataContainer().set(key(name), PersistentDataType.INTEGER, done ? 0 : secs);
        return done;
    }

    private void tickTimers(Player p) {
        // TNT a los pies cada 30 min, salvo con la Antibombas encima
        if (advance(p, "tnt_timer", TNT_EVERY)) {
            if (HMItems.carries(p, "antibomb")) {
                MessageUtils.send(p, "<green>La Antibombas evitó que explotaras.");
                p.playSound(p.getLocation(), Sound.BLOCK_BEACON_DEACTIVATE, 1f, 1.5f);
            } else {
                ((org.bukkit.entity.TNTPrimed) p.getWorld().spawnEntity(p.getLocation(), EntityType.TNT))
                        .setFuseTicks(1);
            }
        }
        // Yunque cada 10 min, avisado con un sonido 5 s antes
        int anvil = timer(p, "anvil_timer"); // con Fast Forward se salta de 10 en 10
        if (anvil <= ANVIL_EVERY - 5 && anvil + HM.LuckyDemon.hmevent.EventManager.timerSpeed() > ANVIL_EVERY - 5) {
            p.getWorld().playSound(p.getLocation(), day() >= 80 ? Sound.BLOCK_POINTED_DRIPSTONE_LAND
                    : Sound.BLOCK_ANVIL_LAND, 1f, 0.5f); // solo el sonido avisa
        }
        if (advance(p, "anvil_timer", ANVIL_EVERY)) {
            dropAnvil(p);
        }
        // Experiencia a 0 cada 30 min
        if (advance(p, "xp_timer", XP_EVERY)) {
            p.setLevel(0);
            p.setExp(0);
            p.setTotalExperience(0);
            MessageUtils.send(p, "<green>Tu experiencia se esfumó.");
            p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 0.5f);
        }
    }

    /**
     * El yunque cae desde 30 bloques encima, haya techo o no: un techo (o un bloque que se ponga a tiempo al oír el
     * aviso) lo frena. Si esa altura cae dentro de un bloque, sale en el primer hueco de más arriba. DÍA 80: cae una
     * estalactita (mismo daño que el yunque: 2 por bloque, máx. 40).
     */
    private static void dropAnvil(Player p) {
        Location loc = p.getLocation().getBlock().getLocation().add(0.5, 30, 0.5);
        int maxY = p.getWorld().getMaxHeight() - 1;
        while (loc.getBlockY() < maxY && !loc.getBlock().isPassable()) {
            loc.add(0, 1, 0);
        }
        org.bukkit.entity.FallingBlock anvil = p.getWorld().spawn(loc, org.bukkit.entity.FallingBlock.class,
                fb -> fb.setBlockData(day() >= 80 ? stalactite() : Material.ANVIL.createBlockData()));
        anvil.setHurtEntities(true);
    }

    private static org.bukkit.block.data.BlockData stalactite() {
        org.bukkit.block.data.type.PointedDripstone tip =
                (org.bukkit.block.data.type.PointedDripstone) Material.POINTED_DRIPSTONE.createBlockData();
        tip.setVerticalDirection(org.bukkit.block.BlockFace.DOWN);
        tip.setThickness(org.bukkit.block.data.type.PointedDripstone.Thickness.TIP);
        return tip;
    }

    /**
     * Los bloques solidos del chunk entero se vuelven arena (el aire, el agua y las plantas no; sin fisicas). Lo que
     * queda sin apoyo se cae al momento. No toca bedrock, cofres ni bloques con datos (spawners, portales...).
     */
    public static void sandChunk(Player p) {
        if (HM.LuckyDemon.labyrinth.LabyrinthManager.isLabyrinth(p.getWorld())) return; // los muros no se tocan
        org.bukkit.Chunk chunk = p.getChunk();
        World w = p.getWorld();
        Set<Location> tiles = new HashSet<>();
        for (org.bukkit.block.BlockState state : chunk.getTileEntities()) tiles.add(state.getLocation());
        chunk.addPluginChunkTicket(HMPlugin.getInstance());
        // Todo el chunk, del fondo al techo: una capa de 16 bloques de alto por tick para no congelar el server
        new org.bukkit.scheduler.BukkitRunnable() {
            int y = w.getMinHeight();

            @Override
            public void run() {
                int to = Math.min(y + 16, w.getMaxHeight());
                for (; y < to; y++) {
                    for (int x = 0; x < 16; x++) {
                        for (int z = 0; z < 16; z++) {
                            Block b = chunk.getBlock(x, y, z);
                            Material t = b.getType();
                            if (!t.isSolid() || t == Material.SAND || t == Material.BEDROCK || t == Material.END_PORTAL_FRAME
                                    || t == Material.REINFORCED_DEEPSLATE || t == Material.BARRIER
                                    || tiles.contains(b.getLocation())) continue;
                            // Sin nada solido debajo (techo de cueva, hojas): con fisicas, se cae y arrastra la columna
                            // de encima, y el jugador cae con ella (Nacho). El resto sin fisicas para no laguear.
                            boolean loose = y > w.getMinHeight() && !b.getRelative(org.bukkit.block.BlockFace.DOWN).getType().isSolid();
                            b.setType(Material.SAND, loose);
                        }
                    }
                }
                if (y >= w.getMaxHeight()) {
                    chunk.removePluginChunkTicket(HMPlugin.getInstance());
                    cancel();
                }
            }
        }.runTaskTimer(HMPlugin.getInstance(), 0L, 1L);
        for (org.bukkit.entity.Entity en : chunk.getEntities()) {
            if (en instanceof Player inside) AchievementListener.grant(inside, "mi_playa_es");
        }
        MessageUtils.send(p, "<yellow>El chunk entero se está convirtiendo en arena...");
        w.playSound(p.getLocation(), Sound.BLOCK_SAND_BREAK, 2f, 0.5f);
    }

    /** Cada noche, 10% de que llueva slimes 60 s sobre los jugadores del Overworld (1-2 cada 2 s, máx. 15 cerca). */
    private void tickSlimeRain() {
        World w = Bukkit.getWorlds().get(0);
        long time = w.getTime();
        boolean night = time >= 13000 && time < 23000;
        if (night && !wasNight && random().nextInt(10) == 0) {
            startSlimeRain();
        }
        wasNight = night;
        if (slimeRain <= 0) return;
        slimeRain--;
        if (slimeRain % 2 != 0) return;
        for (Player p : w.getPlayers()) {
            if (!playing(p) || p.getLocation().getNearbyEntitiesByType(org.bukkit.entity.Slime.class, 32).size() >= 15) {
                continue;
            }
            for (int i = random().nextInt(2); i >= 0; i--) {
                Location l = p.getLocation().add(random().nextInt(-8, 9), 20, random().nextInt(-8, 9));
                if (!l.getBlock().isPassable()) continue;
                // Slimes medianos (tamaño 2) sin los efectos del día: la marca de división evita que pasen a Giga Slime
                w.spawn(l, org.bukkit.entity.Slime.class, s -> {
                    s.setSize(2);
                    s.getPersistentDataContainer().set(key("slime_division"), PersistentDataType.BYTE, (byte) 1);
                });
            }
        }
    }

    /** Empieza la lluvia de slimes (60 s). También la usa /hm probar slimes para probarla. */
    public static void startSlimeRain() {
        slimeRain = 60;
        Bukkit.getServer().sendActionBar(MessageUtils.format("<green><bold>¡Lluvia de Slimes!</bold> <dark_green>Miren al cielo..."));
    }

    // ========== EVENTOS ==========

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        lastPos.remove(e.getPlayer().getUniqueId());
        idle.remove(e.getPlayer().getUniqueId());
    }

    @EventHandler(ignoreCancelled = true)
    public void onDeath(PlayerDeathEvent e) {
        burning.remove(e.getPlayer().getUniqueId());
        e.getPlayer().getPersistentDataContainer().remove(key("nightmare_return"));
    }

    /** Tirarse una botella de agua apaga el fuego (también a los que estén cerca, como en el juego). */
    @EventHandler(ignoreCancelled = true)
    public void onWaterSplash(PotionSplashEvent e) {
        if (!(e.getPotion().getItem().getItemMeta() instanceof org.bukkit.inventory.meta.PotionMeta meta)
                || meta.getBasePotionType() != org.bukkit.potion.PotionType.WATER) return;
        for (Player p : e.getPotion().getLocation().getNearbyPlayers(4)) {
            burning.remove(p.getUniqueId());
            p.setFireTicks(0);
        }
    }

    /** Picar da hambre (vanilla: 0,005 de cansancio por bloque; aquí 1, o sea medio muslo cada 4 bloques). */
    @EventHandler(ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent e) {
        Player p = e.getPlayer();
        if (day() < 70 || !playing(p)) return;
        p.setExhaustion(p.getExhaustion() + 1.0f);
        // 20% de que el bloque explote, salvo con Silk Touch (solo bloques que tardan en romperse: no pasto ni flores)
        ItemStack tool = p.getInventory().getItemInMainHand();
        if (e.getBlock().getType().getHardness() > 0 && !tool.containsEnchantment(org.bukkit.enchantments.Enchantment.SILK_TOUCH)
                && random().nextInt(5) == 0) {
            Location loc = e.getBlock().getLocation().add(0.5, 0.5, 0.5);
            Bukkit.getScheduler().runTask(HMPlugin.getInstance(),
                    () -> loc.getWorld().createExplosion(loc, BLAST_POWER, false, true)); // sin origen: el juego no dana a quien origina la explosion
        }
    }

    /** Cofres normales y trampa: 30% de explotar al abrirlos (no se abren). */
    @EventHandler(ignoreCancelled = true)
    public void onChestOpen(InventoryOpenEvent e) {
        Location loc = e.getInventory().getLocation();
        if (day() < 70 || loc == null || e.getPlayer().getGameMode() == GameMode.SPECTATOR) return;
        Material type = loc.getBlock().getType();
        if ((type == Material.CHEST || type == Material.TRAPPED_CHEST) && random().nextInt(10) < 3) {
            e.setCancelled(true);
            loc.getWorld().createExplosion(loc.getBlock().getLocation().add(0.5, 0.5, 0.5), BLAST_POWER, false, true);
        }
    }

    /** Abrir cualquier ventana (cofre, horno, mesa...): 20% de que caiga un rayo. El inventario propio no avisa al server. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onGuiOpen(InventoryOpenEvent e) {
        if (day() >= 70 && e.getPlayer() instanceof Player p && playing(p) && random().nextInt(5) == 0) {
            p.getWorld().strikeLightning(p.getLocation());
        }
    }

    /** Solo se comen manzanas doradas: lo demás da Veneno y Daño Instantáneo (reemplaza las comidas del 50 y 60). */
    @EventHandler(ignoreCancelled = true)
    public void onEat(PlayerItemConsumeEvent e) {
        Material type = e.getItem().getType();
        if (day() < 70 || !type.isEdible() || type == Material.GOLDEN_APPLE || type == Material.ENCHANTED_GOLDEN_APPLE) {
            return;
        }
        Player p = e.getPlayer();
        Bukkit.getScheduler().runTask(HMPlugin.getInstance(), () -> {
            p.addPotionEffect(new PotionEffect(PotionEffectType.POISON, 20 * 10, 0));
            p.addPotionEffect(new PotionEffect(PotionEffectType.INSTANT_DAMAGE, 1, 0));
        });
    }

    /** Las perlas de ender hacen el triple de daño al caer. */
    @EventHandler(ignoreCancelled = true)
    public void onPearlDamage(EntityDamageEvent e) {
        if (day() >= 70 && e.getEntity() instanceof Player
                && e.getDamageSource().getDamageType() == DamageType.ENDER_PEARL) {
            e.setDamage(e.getDamage() * 3);
        }
    }

    /**
     * Allays Explosivos: el juego les hace soltar la TNT de la mano aunque su drop sea 0. Antes del 70 se borra; desde
     * el 70 sueltan una TNT Encantada (también los que tenían la TNT normal de antes).
     */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onAllayDeath(EntityDeathEvent e) {
        if (!e.getEntity().getPersistentDataContainer().has(key("explosive_allay"))) return;
        e.getDrops().removeIf(item -> item.getType() == Material.TNT);
        if (day() >= 70) {
            e.getDrops().add(HMItems.createEnchantedTnt());
        }
    }

    /** Los Wardens le tienen miedo a las campanas: al sonar una, los de 32 bloques se calman y huyen 10 s. */
    @EventHandler(ignoreCancelled = true)
    public void onBellRing(org.bukkit.event.block.BellRingEvent e) {
        if (day() < 70) return;
        Location bell = e.getBlock().getLocation().add(0.5, 0.5, 0.5);
        for (Warden warden : bell.getNearbyEntitiesByType(Warden.class, 32)) {
            new org.bukkit.scheduler.BukkitRunnable() {
                int ticks;

                @Override
                public void run() {
                    if (!warden.isValid() || (ticks += 5) > 200) {
                        cancel();
                        return;
                    }
                    for (org.bukkit.entity.Entity near : warden.getNearbyEntities(48, 48, 48)) {
                        warden.clearAnger(near);
                    }
                    warden.setTarget(null);
                    org.bukkit.util.Vector away = warden.getLocation().toVector().subtract(bell.toVector()).setY(0);
                    if (away.lengthSquared() < 0.01) away = new org.bukkit.util.Vector(1, 0, 0);
                    warden.getPathfinder().moveTo(warden.getLocation().add(away.normalize().multiply(16)), 1.5);
                }
            }.runTaskTimer(HMPlugin.getInstance(), 0L, 5L);
        }
    }

    // ========== PESADILLA ==========

    /** Al intentar dormir, 1% de pesadilla: 10 s en el Nether (The Beginning desde el 80) y vuelve donde estaba. Devuelve true si pasó. */
    public static boolean nightmare(Player p) {
        if (day() < 70 || random().nextInt(100) >= 1) return false;
        World nether = Bukkit.getWorlds().stream().filter(w -> w.getEnvironment() == World.Environment.NETHER)
                .findFirst().orElse(null);
        if (nether == null) return false;
        Location back = p.getLocation();
        HM.LuckyDemon.managers.StatsManager.get().nightmare(p);
        p.getPersistentDataContainer().set(key("nightmare_return"), PersistentDataType.STRING,
                back.getWorld().getName() + ";" + back.getX() + ";" + back.getY() + ";" + back.getZ() + ";"
                        + back.getYaw() + ";" + back.getPitch());
        // DÍA 80: la pesadilla lleva a The Beginning (a su portal de llegada), si ya existe
        World beginning = HMPlugin.getInstance().getBeginningManager().getWorld();
        Location dest = day() >= 80 && beginning != null ? beginning.getSpawnLocation().add(0.5, 0, 0.5)
                : safeNether(nether, back.getBlockX() / 8, back.getBlockZ() / 8);
        Bukkit.getScheduler().runTask(HMPlugin.getInstance(), () -> {
            p.teleport(dest);
            p.showTitle(net.kyori.adventure.title.Title.title(MessageUtils.format("<dark_red><bold>Pesadilla"),
                    MessageUtils.format("<red>No logras despertar...")));
            p.playSound(p.getLocation(), Sound.AMBIENT_NETHER_WASTES_MOOD, 1f, 0.5f);
        });
        Bukkit.getScheduler().runTaskLater(HMPlugin.getInstance(), () -> wakeUp(p), 20L * 10 + 1);
        return true;
    }

    private static void wakeUp(Player p) {
        String saved = p.getPersistentDataContainer().get(key("nightmare_return"), PersistentDataType.STRING);
        if (saved == null || !p.isOnline() || p.isDead()) return;
        p.getPersistentDataContainer().remove(key("nightmare_return"));
        String[] s = saved.split(";");
        World w = Bukkit.getWorld(s[0]);
        if (w == null) return;
        p.teleport(new Location(w, Double.parseDouble(s[1]), Double.parseDouble(s[2]), Double.parseDouble(s[3]),
                Float.parseFloat(s[4]), Float.parseFloat(s[5])));
        MessageUtils.send(p, "<gray>Despiertas sudando frío.");
    }

    /** Si se desconectó durante la pesadilla, al volver aparece donde estaba. */
    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Bukkit.getScheduler().runTask(HMPlugin.getInstance(), () -> wakeUp(e.getPlayer()));
    }

    /** Primer hueco de 2 bloques con suelo firme (sin lava) en la columna o cerca; si no hay, una plataforma. */
    private static Location safeNether(World nether, int x, int z) {
        for (int[] off : new int[][] { { 0, 0 }, { 8, 0 }, { -8, 0 }, { 0, 8 }, { 0, -8 }, { 16, 16 }, { -16, -16 } }) {
            for (int y = 32; y < 118; y++) {
                Block floor = nether.getBlockAt(x + off[0], y, z + off[1]);
                Block feet = floor.getRelative(0, 1, 0);
                Block head = floor.getRelative(0, 2, 0);
                if (floor.getType().isSolid() && feet.getType().isAir() && head.getType().isAir()) {
                    return feet.getLocation().add(0.5, 0, 0.5);
                }
            }
        }
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                nether.getBlockAt(x + dx, 63, z + dz).setType(Material.OBSIDIAN);
                nether.getBlockAt(x + dx, 64, z + dz).setType(Material.AIR);
                nether.getBlockAt(x + dx, 65, z + dz).setType(Material.AIR);
            }
        }
        return new Location(nether, x + 0.5, 64, z + 0.5);
    }
}
