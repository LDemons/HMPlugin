package HM.LuckyDemon.labyrinth;

import HM.LuckyDemon.HMPlugin;
import HM.LuckyDemon.beginning.BeginningManager;
import HM.LuckyDemon.managers.DifficultyManager;
import HM.LuckyDemon.managers.GameManager;
import HM.LuckyDemon.utils.MessageUtils;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.GameRule;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.block.Block;
import org.bukkit.block.Barrel;
import org.bukkit.block.structure.Mirror;
import org.bukkit.block.structure.StructureRotation;
import org.bukkit.entity.Armadillo;
import org.bukkit.entity.Blaze;
import org.bukkit.entity.Breeze;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Panda;
import org.bukkit.entity.Player;
import org.bukkit.entity.Spider;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.world.PortalCreateEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.structure.Structure;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * DÍA 70: The Labyrinth. Laberinto infinito (Maze, LabyrinthGenerator) al que se entra por un arco verde en el techo
 * del Nether. Se llega al oasis del 0 0 y solo se vuelve a casa por portales verdes al azar dentro del laberinto.
 * Los muros no se rompen, cofres con loot en algunos callejones y mobs propios. No se cierra con el Death Train.
 */
public class LabyrinthManager implements Listener {

    public static final String WORLD_NAME = "hm_labyrinth";
    public static final int DAY = 70;
    private static final int PORTAL_RANGE = 3000;
    /** El arco: su origen va 4 bloques bajo la llegada (igual que el de The Beginning) y el techo del Nether
     * acaba en Y 127. */
    private static final int[] PORTAL_OFFSET = { -11, -4, -15 };
    private static final int NETHER_ARRIVAL_Y = 132;
    private static final int SPAWN_EVERY = 40; // ticks
    private static final int MOB_CAP = 12;
    private static final double MOB_CAP_RADIUS = 48;
    private static final double GIANT_SPIDER_SCALE = 2.5;

    private static final Particle.DustOptions GREEN = new Particle.DustOptions(Color.fromRGB(70, 230, 90), 1.6f);

    private final HMPlugin plugin;
    private final Random random = new Random();
    private final Set<UUID> inTransit = new HashSet<>();
    private final NamespacedKey portalKey, lootedKey;
    private World world;

    public LabyrinthManager(HMPlugin plugin) {
        this.plugin = plugin;
        portalKey = new NamespacedKey(plugin, "labyrinth_portal");
        lootedKey = new NamespacedKey(plugin, "labyrinth_looted");
        Bukkit.getScheduler().runTaskTimer(plugin, this::particles, 20L, 10L);
        Bukkit.getScheduler().runTaskTimer(plugin, this::spawnMobs, 40L, SPAWN_EVERY);
    }

    public World getWorld() {
        return world;
    }

    public static boolean isLabyrinth(World w) {
        return w != null && w.getName().equals(WORLD_NAME);
    }

    private static World nether() {
        for (World w : Bukkit.getWorlds()) {
            if (w.getEnvironment() == World.Environment.NETHER) return w;
        }
        return null;
    }

    /** Crea o carga el mundo y el arco del Nether. Se puede llamar de nuevo sin problema. */
    public void setup() {
        if (world != null || GameManager.getInstance().getDay() < DAY) return;
        world = new WorldCreator(WORLD_NAME)
                .environment(World.Environment.NORMAL)
                .generator(new LabyrinthGenerator())
                .generateStructures(false)
                .createWorld();
        world.setGameRule(GameRule.MOB_GRIEFING, false);
        // GameManager solo lo pone al llegar al 20, en los mundos que ya existian
        world.setGameRule(GameRule.KEEP_INVENTORY, true);
        // Siempre de noche (medianoche, sin ciclo)
        world.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, false);
        // El fuego de la fragua no se apaga ni se extiende
        world.setGameRule(GameRule.DO_FIRE_TICK, false);
        world.setTime(18000);
        world.setSpawnLocation((int) LabyrinthGenerator.ARRIVAL_X, Maze.FLOOR_Y + 1, (int) LabyrinthGenerator.ARRIVAL_Z);
        // Que los muros se vean de lejos (el cliente también tiene que tener la distancia de renderizado alta)
        world.setViewDistance(16);

        World nether = nether();
        if (nether != null && !nether.getPersistentDataContainer().has(portalKey)) {
            int x = random.nextInt(PORTAL_RANGE * 2) - PORTAL_RANGE;
            int z = random.nextInt(PORTAL_RANGE * 2) - PORTAL_RANGE;
            Location arrival = new Location(nether, x, NETHER_ARRIVAL_Y, z);
            load().place(arrival.clone().add(PORTAL_OFFSET[0], PORTAL_OFFSET[1], PORTAL_OFFSET[2]), false,
                    StructureRotation.NONE, Mirror.NONE, 0, 1f, random);
            nether.getPersistentDataContainer().set(portalKey, PersistentDataType.INTEGER_ARRAY,
                    new int[] { x, NETHER_ARRIVAL_Y, z });
            plugin.getLogger().info("Portal a The Labyrinth creado en el Nether en " + x + " " + NETHER_ARRIVAL_Y + " " + z);
        }
    }

    private Structure load() {
        try (InputStream in = plugin.getResource("beginning/labyrinth_portal.nbt")) {
            return Bukkit.getStructureManager().loadStructure(in);
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo leer el portal de The Labyrinth", e);
        }
    }

    /** Al lado del arco del techo del Nether, o null si todavía no existe. */
    public Location getNetherPortal() {
        World nether = nether();
        int[] c = nether == null ? null : nether.getPersistentDataContainer().get(portalKey, PersistentDataType.INTEGER_ARRAY);
        return c == null ? null : new Location(nether, c[0] + 0.5, c[1], c[2] + 0.5);
    }

    // ========== PORTALES ==========

    /** Los bloques de luz invisibles de los arcos son el portal (solo el plugin los pone). */
    @EventHandler(ignoreCancelled = true)
    public void onPortalMove(PlayerMoveEvent e) {
        if (world == null || e.getFrom().getBlock().equals(e.getTo().getBlock())) return;
        Player p = e.getPlayer();
        World w = p.getWorld();
        if (!isLabyrinth(w) && w.getEnvironment() != World.Environment.NETHER) return;
        Block feet = e.getTo().getBlock();
        if (feet.getType() != Material.LIGHT && feet.getRelative(0, 1, 0).getType() != Material.LIGHT) return;
        if (p.getGameMode() == GameMode.SPECTATOR || !inTransit.add(p.getUniqueId())) return;
        Bukkit.getScheduler().runTask(plugin, () -> {
            inTransit.remove(p.getUniqueId());
            if (!p.isOnline() || p.isDead()) return;
            if (isLabyrinth(p.getWorld())) {
                Location home = p.getRespawnLocation();
                p.teleport(home != null ? home : Bukkit.getWorlds().get(0).getSpawnLocation());
                MessageUtils.send(p, "<green>Encontraste la salida.");
            } else {
                p.teleport(arrival());
                p.sendMessage(MessageUtils.format("<dark_green>Bienvenido a The Labyrinth. <gray>Solo se sale por los portales verdes..."));
            }
            p.playSound(p.getLocation(), Sound.BLOCK_PORTAL_TRAVEL, 0.4f, 1.6f);
        });
    }

    /** Cortina de partículas verdes en el arco del Nether y en los portales cercanos del laberinto. */
    private void particles() {
        if (world == null) return;
        Location arch = getNetherPortal();
        if (arch != null && !arch.getWorld().getNearbyPlayers(arch, 64).isEmpty()) {
            // La cortina del arco: plano x-4, de y+0 a y+17 y de z-6 a z+5 respecto a la llegada
            for (int i = 0; i < 40; i++) {
                arch.getWorld().spawnParticle(Particle.DUST, arch.getX() - 4, arch.getY() + random.nextDouble() * 18,
                        arch.getZ() - 6.5 + random.nextDouble() * 12, 1, 0.2, 0, 0, 0, GREEN);
            }
        }
        Set<Long> done = new HashSet<>();
        long seed = world.getSeed();
        for (Player p : world.getPlayers()) {
            // Dentro del laberinto siempre se tiene Speed III (se renueva cada 10 ticks; al salir se acaba solo)
            p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 40, 2, true, false));
            Maze.Room kind = roomAt(p.getLocation());
            if (kind != null) {
                if (p.isGliding()) p.setGliding(false); // entró planeando
                if (p.getGameMode() != org.bukkit.GameMode.SPECTATOR) {
                    HM.LuckyDemon.events.AchievementListener.visitedRoom(p, kind);
                }
            }
            int pcx = p.getLocation().getBlockX() >> 4, pcz = p.getLocation().getBlockZ() >> 4;
            for (int cx = pcx - 2; cx <= pcx + 2; cx++) {
                for (int cz = pcz - 2; cz <= pcz + 2; cz++) {
                    if (!Maze.portal(seed, cx, cz) || !done.add(((long) cx << 32) ^ (cz & 0xffffffffL))) continue;
                    for (int i = 0; i < 12; i++) {
                        world.spawnParticle(Particle.DUST, cx * 16 + 9 + random.nextDouble() * 3,
                                Maze.FLOOR_Y + 1 + random.nextDouble() * 5, cz * 16 + 10.5, 1, 0, 0, 0.1, 0, GREEN);
                    }
                }
            }
        }
    }

    /** Dentro no se crean portales del Nether (solo se sale por los verdes). */
    @EventHandler(ignoreCancelled = true)
    public void onPortalCreate(PortalCreateEvent e) {
        if (isLabyrinth(e.getWorld())) e.setCancelled(true);
    }

    /** La fruta coral teletransporta hasta 8 bloques: atravesaría los muros. */
    @EventHandler(ignoreCancelled = true)
    public void onChorus(PlayerTeleportEvent e) {
        if (isLabyrinth(e.getFrom().getWorld()) && (e.getCause() == PlayerTeleportEvent.TeleportCause.CONSUMABLE_EFFECT
                || e.getCause() == PlayerTeleportEvent.TeleportCause.CHORUS_FRUIT)) {
            e.setCancelled(true);
        }
    }

    // ========== MUROS ==========

    /**
     * Muros, barreras de arriba, suelo y marcos de los portales: no se rompen ni con explosiones ni con pistones.
     * Picando, los muros sí (Nacho); lo demás no.
     */
    private boolean isProtected(Block b) {
        return isProtected(b, false);
    }

    private boolean isProtected(Block b, boolean mined) {
        if (!isLabyrinth(b.getWorld())) return false;
        if (b.getY() > Maze.WALL_TOP) return true;
        Material t = b.getType();
        if ((t == Material.VERDANT_FROGLIGHT || t == Material.LIGHT || t == Material.EMERALD_BLOCK
                || t == Material.BEACON || t == Material.GREEN_STAINED_GLASS)
                && Maze.portal(world.getSeed(), b.getX() >> 4, b.getZ() >> 4)) {
            return true;
        }
        // El suelo (y lo de abajo) tampoco: salvo las tablas de los puentes del abismo, que se pueden romper
        if (b.getY() <= Maze.FLOOR_Y) return !org.bukkit.Tag.PLANKS.isTagged(t);
        return !mined && Maze.isWall(world.getSeed(), b.getX(), b.getZ());
    }

    @EventHandler(ignoreCancelled = true)
    public void onWallBreak(BlockBreakEvent e) {
        if (isProtected(e.getBlock(), true)) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onWallExplode(EntityExplodeEvent e) {
        e.blockList().removeIf(this::isProtected);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onWallBlockExplode(BlockExplodeEvent e) {
        e.blockList().removeIf(this::isProtected);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPistonPush(BlockPistonExtendEvent e) {
        if (e.getBlocks().stream().anyMatch(this::isProtected)) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPistonPull(BlockPistonRetractEvent e) {
        if (e.getBlocks().stream().anyMatch(this::isProtected)) e.setCancelled(true);
    }

    /**
     * El faro del portal viene de la generación: se crea su bloque al cargar el chunk para que tenga rayo. Los
     * spawners vacíos (solo los pone la torre del cementerio) pasan a ser de phantoms con cualquier luz.
     */
    @EventHandler
    public void onPortalChunkLoad(org.bukkit.event.world.ChunkLoadEvent e) {
        if (!isLabyrinth(e.getWorld())) return;
        if (Maze.portal(e.getWorld().getSeed(), e.getChunk().getX(), e.getChunk().getZ())) {
            e.getChunk().getBlock(10, Maze.FLOOR_Y - 1, 10).getState();
        }
        for (org.bukkit.block.BlockState st : e.getChunk().getTileEntities()) {
            if (!(st instanceof org.bukkit.block.CreatureSpawner s) || s.getSpawnedType() != null) continue;
            s.setSpawnedType(org.bukkit.entity.EntityType.PHANTOM);
            org.bukkit.block.spawner.SpawnerEntry entry = new org.bukkit.block.spawner.SpawnerEntry(
                    s.getSpawnedEntity(), 1, new org.bukkit.block.spawner.SpawnRule(0, 15, 0, 15));
            s.setPotentialSpawns(List.of(entry));
            s.setSpawnedEntity(entry);
            s.update(true, false);
        }
    }

    /** Phantoms de los spawners de la torre: normales, sin jinete ni cambios del día (skip_effects). */
    @EventHandler(ignoreCancelled = true)
    public void onPhantomSpawner(org.bukkit.event.entity.SpawnerSpawnEvent e) {
        if (isLabyrinth(e.getLocation().getWorld()) && e.getEntity() instanceof org.bukkit.entity.Phantom) {
            e.getEntity().getPersistentDataContainer().set(new NamespacedKey(plugin, "skip_effects"),
                    PersistentDataType.BYTE, (byte) 1);
        }
    }

    // ========== BARRILES ==========

    /**
     * El loot de The Beginning de antes del día 60 (con tótem) y Plan B Potions arrojadizas (Resistencia V 5 s;
     * arrojadizas para usarlas al momento, sin la animación de beber).
     */
    private static final List<BeginningManager.Loot> LOOT = new ArrayList<>(BeginningManager.LOOT);

    static {
        LOOT.add(new BeginningManager.Loot(HM.LuckyDemon.items.HMItems.createPlanBPotion(), 60, 1, 3));
        // Manzanas doradas casi siempre y muchas: de 1 stack y medio a 3 y medio (Nacho)
        LOOT.replaceAll(l -> l.item().getType() == Material.GOLDEN_APPLE
                ? new BeginningManager.Loot(new ItemStack(Material.GOLDEN_APPLE), 95, 96, 224) : l);
        // Los tótems del laberinto son Tótems del Laberinto (funcionan desde el inventario y valen por todos)
        LOOT.replaceAll(l -> l.item().getType() == Material.TOTEM_OF_UNDYING
                ? new BeginningManager.Loot(HM.LuckyDemon.items.HMItems.createLabyrinthTotem(), l.chance(), l.min(), l.max()) : l);
    }

    @EventHandler(ignoreCancelled = true)
    public void onChestOpen(PlayerInteractEvent e) {
        if (e.getAction() == Action.RIGHT_CLICK_BLOCK && e.getClickedBlock() != null) fillChest(e.getClickedBlock());
    }

    @EventHandler(ignoreCancelled = true)
    public void onChestBreak(BlockBreakEvent e) {
        fillChest(e.getBlock());
    }

    @EventHandler(ignoreCancelled = true)
    public void onChestPlace(BlockPlaceEvent e) {
        if (isLabyrinth(e.getBlock().getWorld()) && e.getBlock().getState() instanceof Barrel chest) {
            chest.getPersistentDataContainer().set(lootedKey, PersistentDataType.BYTE, (byte) 1);
            chest.update();
        }
    }

    private void fillChest(Block block) {
        if (!isLabyrinth(block.getWorld()) || !(block.getState() instanceof Barrel chest)
                || chest.getPersistentDataContainer().has(lootedKey)) {
            return;
        }
        BeginningManager.rollLoot(chest.getSnapshotInventory(), LOOT, random);
        // El barril de la fragua, el nido y el cementerio guarda además un Escudo Legendario
        Maze.Room kind = roomAt(block.getLocation());
        if (kind == Maze.Room.FORGE || kind == Maze.Room.NEST || kind == Maze.Room.GRAVEYARD) {
            chest.getSnapshotInventory().addItem(HM.LuckyDemon.items.HMItems.createLegendaryShield());
        }
        chest.getPersistentDataContainer().set(lootedKey, PersistentDataType.BYTE, (byte) 1);
        chest.update();
    }

    // ========== MOBS ==========

    /** Sin spawns naturales: los mobs del laberinto salen de spawnMobs. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onNaturalSpawn(CreatureSpawnEvent e) {
        if (isLabyrinth(e.getLocation().getWorld()) && (e.getSpawnReason() == CreatureSpawnEvent.SpawnReason.NATURAL
                || e.getSpawnReason() == CreatureSpawnEvent.SpawnReason.PATROL)) {
            e.setCancelled(true);
        }
    }

    /**
     * Cada 2 s, por jugador fuera del oasis: si hay menos de MOB_CAP mobs a 48 bloques, sale uno en el centro de una
     * casilla a 2 o 3 casillas de él. Arañas Gigantes 70% (antes 45%, Nacho pidió más), Blazes 10%, Breezes 10%,
     * Armadillos 10%.
     */
    private void spawnMobs() {
        if (world == null) return;
        DifficultyManager dm = plugin.getDifficultyManager();
        for (Player p : world.getPlayers()) {
            if (p.getGameMode() != GameMode.SURVIVAL && p.getGameMode() != GameMode.ADVENTURE) continue;
            int pcx = p.getLocation().getBlockX() >> 4, pcz = p.getLocation().getBlockZ() >> 4;
            if (Maze.oasis(pcx, pcz)) continue;
            // Salas: en el jardín solo pandas gigantes, en el nido solo arañas, en la fragua solo blazes y en el
            // cementerio blazes y breezes
            Maze.Room kind = roomAt(p.getLocation());
            long count = p.getLocation().getNearbyLivingEntities(MOB_CAP_RADIUS).stream()
                    .filter(en -> en instanceof Monster || en instanceof Armadillo || en instanceof Panda).count();
            if (count >= MOB_CAP) continue;
            int cx = pcx + (random.nextBoolean() ? 1 : -1) * (2 + random.nextInt(2));
            int cz = pcz + random.nextInt(7) - 3;
            if (random.nextBoolean()) {
                int t = cx - pcx;
                cx = pcx + (cz - pcz);
                cz = pcz + t;
            }
            if (Maze.oasis(cx, cz)) continue;
            Location loc = new Location(world, cx * 16 + 8 + random.nextInt(5) + 0.5, Maze.FLOOR_Y + 1,
                    cz * 16 + 8 + random.nextInt(5) + 0.5);
            if (!loc.getBlock().isPassable() || !loc.clone().add(0, 1, 0).getBlock().isPassable()
                    || !loc.clone().add(0, -1, 0).getBlock().isSolid()) continue; // no en el canal ni el pozo
            int roll = kind == Maze.Room.NEST ? 0 : kind == Maze.Room.FORGE ? 70
                    : kind == Maze.Room.GRAVEYARD ? 70 + random.nextInt(20) : random.nextInt(100);
            LivingEntity mob;
            if (kind == Maze.Room.GARDEN) {
                if (roomAt(loc) != Maze.Room.GARDEN) continue; // los pandas solo salen dentro del jardín
                Panda panda = world.spawn(loc, Panda.class);
                dm.makeGiantPanda(panda, GIANT_SPIDER_SCALE);
                mob = panda;
            } else if (roll < 70) {
                Spider s = world.spawn(loc, Spider.class);
                dm.makeGiantSpider(s, GIANT_SPIDER_SCALE);
                mob = s;
            } else {
                Class<? extends LivingEntity> type = roll < 80 ? Blaze.class : roll < 90 ? Breeze.class : Armadillo.class;
                mob = world.spawn(loc, type);
                dm.applyMobEffects(mob);
            }
            if (mob.isValid()) mob.setRemoveWhenFarAway(true);
        }
    }

    /** Tipo de sala en esa posición del laberinto, o null fuera de las salas. */
    private Maze.Room roomAt(Location l) {
        int[] room = Maze.room(l.getWorld().getSeed(), l.getBlockX() >> 4, l.getBlockZ() >> 4);
        return room == null ? null : Maze.Room.values()[room[2]];
    }

    /** En las salas no se planea con elytras (se cruzan a pie). */
    @EventHandler(ignoreCancelled = true)
    public void onGlide(org.bukkit.event.entity.EntityToggleGlideEvent e) {
        if (e.isGliding() && isLabyrinth(e.getEntity().getWorld()) && roomAt(e.getEntity().getLocation()) != null) {
            e.setCancelled(true);
        }
    }

    /** Llegada en el oasis, al sureste del lago. */
    public Location arrival() {
        return new Location(world, LabyrinthGenerator.ARRIVAL_X, Maze.FLOOR_Y + 1, LabyrinthGenerator.ARRIVAL_Z);
    }
}
