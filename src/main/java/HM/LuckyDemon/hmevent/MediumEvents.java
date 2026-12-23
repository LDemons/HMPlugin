package HM.LuckyDemon.hmevent;

import HM.LuckyDemon.HMPlugin;
import HM.LuckyDemon.managers.GameManager;
import HM.LuckyDemon.utils.EventSlot;
import HM.LuckyDemon.utils.MessageUtils;
import com.destroystokyo.paper.event.player.PlayerJumpEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.ChunkSnapshot;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.block.TileState;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.entity.Warden;
import org.bukkit.entity.Wither;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.event.player.PlayerToggleSprintEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import static HM.LuckyDemon.hmevent.EasyEvents.hurt;
import static HM.LuckyDemon.hmevent.EasyEvents.players;

/** Eventos medianos (Obsidian, "Ideas para el plugin", MEDIANOS). Sin rango en la lista: 25-49. */
final class MediumEvents {

    private static final NamespacedKey SKIP = new NamespacedKey(HMPlugin.getInstance(), "skip_effects");

    private MediumEvents() {
    }

    static List<HMEvent> all() {
        return List.of(new Vanish(), new Stalker(), new Target(), new Swap(), new Center(), new GiantWither(),
                new Simon(), new ZeroGravity(), new HotPotato(), new FloorIsLava(), new Neighbors(), new Borrowed(),
                new Meteors(), new Inverted());
    }

    /** Un sitio libre a min-max bloques del jugador, a su altura; si no hay, el del jugador. */
    static Location near(Player p, double min, double max) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (int i = 0; i < 8; i++) {
            double a = r.nextDouble(Math.PI * 2), d = r.nextDouble(min, max);
            Location l = p.getLocation().add(Math.cos(a) * d, 0, Math.sin(a) * d);
            Block b = l.getBlock();
            if (b.isPassable() && b.getRelative(0, 1, 0).isPassable() && !b.getRelative(0, -1, 0).isPassable())
                return l;
        }
        return p.getLocation();
    }

    private static void mark(Entity e) {
        e.getPersistentDataContainer().set(SKIP, PersistentDataType.BYTE, (byte) 1);
    }

    // ---------------- 30-39 ----------------

    /** Cada 5 s un tipo de bloque (sacado de los chunks de un jugador al azar) desaparece de los chunks de todos. */
    private static final class Vanish extends HMEvent {
        private static final int EVERY = 5, RANGE = 2; // RANGE chunks a cada lado: cuadrado de 5x5
        private static final long BUDGET_NS = 15_000_000; // por tick, para no congelar el server con la piedra

        private record Job(Chunk chunk, Material type) {
        }

        private final ArrayDeque<Job> jobs = new ArrayDeque<>();

        Vanish() {
            super("bloques", "Desaparición", "Durante 1 minuto y 30 segundos, cada 5 segundos desaparece un tipo "
                    + "de bloque entero de los chunks cercanos a los jugadores.", MEDIUM, 30, 39, 90);
        }

        @Override
        protected void second(int elapsed) {
            if (elapsed % EVERY != 0 || elapsed >= seconds) return; // al acabar no queda tiempo para borrarla
            // El laberinto tiene sus muros protegidos: ahi no se borra nada
            List<Player> in = players().filter(p -> !p.getWorld().getName().equals("hm_labyrinth")).toList();
            if (in.isEmpty()) return;
            ThreadLocalRandom r = ThreadLocalRandom.current();
            Material type = pick(in.get(r.nextInt(in.size())), r);
            if (type == null) return;
            Set<Chunk> done = new HashSet<>(); // dos jugadores juntos: cada chunk una vez
            for (Player p : in) queue(p, type, done);
            Bukkit.getServer().sendActionBar(Component.text("Desapareció: ", NamedTextColor.RED)
                    .append(Component.translatable(type.translationKey(), NamedTextColor.WHITE)));
        }

        // Un tipo al azar entre los distintos que hay (no por cantidad: si no, casi siempre seria piedra)
        private static Material pick(Player p, ThreadLocalRandom r) {
            Set<Material> seen = new HashSet<>();
            World w = p.getWorld();
            Location l = p.getLocation();
            for (int i = 0; i < 400; i++) {
                int reach = 16 * RANGE + 8;
                Block b = w.getBlockAt(l.getBlockX() + r.nextInt(-reach, reach + 1),
                        r.nextInt(w.getMinHeight(), w.getMaxHeight()), l.getBlockZ() + r.nextInt(-reach, reach + 1));
                if (removable(b)) seen.add(b.getType());
            }
            List<Material> list = new ArrayList<>(seen);
            return list.isEmpty() ? null : list.get(r.nextInt(list.size()));
        }

        private static boolean removable(Block b) {
            Material m = b.getType();
            return !m.isAir() && m != Material.WATER && m != Material.LAVA && m.getHardness() >= 0
                    && m != Material.END_PORTAL_FRAME && m != Material.REINFORCED_DEEPSLATE
                    && !(b.getState(false) instanceof TileState);
        }

        // Los 5x5 chunks del jugador; se borran en tick() de a poco (piedra en 25 chunks es mas de un millon)
        private void queue(Player p, Material type, Set<Chunk> done) {
            World w = p.getWorld();
            int cx = p.getLocation().getBlockX() >> 4, cz = p.getLocation().getBlockZ() >> 4;
            for (int x = cx - RANGE; x <= cx + RANGE; x++)
                for (int z = cz - RANGE; z <= cz + RANGE; z++) {
                    if (!w.isChunkLoaded(x, z)) continue;
                    Chunk c = w.getChunkAt(x, z);
                    if (done.add(c)) jobs.add(new Job(c, type));
                }
        }

        @Override
        protected void tick() {
            long start = System.nanoTime();
            while (!jobs.isEmpty() && System.nanoTime() - start < BUDGET_NS) remove(jobs.poll());
        }

        // De abajo a arriba; se busca en una copia (rapida) y solo se tocan los que son
        private static void remove(Job job) {
            Chunk c = job.chunk();
            if (!c.isLoaded()) return;
            World w = c.getWorld();
            ChunkSnapshot snap = c.getChunkSnapshot(false, false, false);
            for (int y = w.getMinHeight(); y < w.getMaxHeight(); y++) {
                if (snap.isSectionEmpty((y - w.getMinHeight()) >> 4)) {
                    y |= 15;
                    continue;
                }
                for (int bx = 0; bx < 16; bx++)
                    for (int bz = 0; bz < 16; bz++)
                        if (snap.getBlockType(bx, y, bz) == job.type()) c.getBlock(bx, y, bz).setType(Material.AIR, false);
            }
        }

        @Override
        protected void end() {
            jobs.clear();
        }
    }

    /** Un Warden con Glowing por jugador que lo persigue (enojo al maximo cada segundo) hasta que acabe. */
    private static final class Stalker extends HMEvent {
        private final Map<UUID, Warden> wardens = new HashMap<>();

        Stalker() {
            super("warden", "Te veo", "Durante 3 minutos a cada jugador lo persigue un Warden que brilla y lo "
                    + "encuentra a través de las paredes.", MEDIUM, 30, 39, 180);
        }

        @Override
        protected void second(int elapsed) {
            players().forEach(p -> {
                Warden w = wardens.get(p.getUniqueId());
                if (w != null && w.getHealth() <= 0) return; // lo mataron: no sale otro
                if (w == null || !w.isValid() || !w.getWorld().equals(p.getWorld())
                        || w.getLocation().distanceSquared(p.getLocation()) > 48 * 48) {
                    if (w != null) w.remove();
                    w = p.getWorld().spawn(near(p, 8, 12), Warden.class, n -> {
                        n.setGlowing(true);
                        n.setPersistent(false);
                        n.setRemoveWhenFarAway(false);
                        mark(n);
                    });
                    wardens.put(p.getUniqueId(), w);
                }
                w.setAnger(p, 150);
                w.setTarget(p);
            });
        }

        @Override
        protected void end() {
            wardens.values().forEach(Entity::remove);
            wardens.clear();
        }
    }

    /**
     * A cada jugador le toca un tipo de mob al azar y tiene que buscar uno por el mundo y matarlo el mismo en 20 min;
     * si no, -2 corazones durante 1 hora. TYPES existen del 30 al 80 (ningun dia los reemplaza del todo); zombies y
     * aranas solo antes del 40 (pasan a vindicators y aranas de cueva). Cada jugador recibe uno distinto.
     */
    private static final class Target extends HMEvent implements Listener {
        private static final Map<EntityType, String> TYPES = Map.ofEntries(Map.entry(EntityType.CREEPER, "un Creeper"),
                Map.entry(EntityType.SKELETON, "un Esqueleto"), Map.entry(EntityType.ENDERMAN, "un Enderman"),
                Map.entry(EntityType.WITCH, "una Bruja"), Map.entry(EntityType.SLIME, "un Slime"),
                Map.entry(EntityType.DROWNED, "un Ahogado"), Map.entry(EntityType.BLAZE, "un Blaze"),
                Map.entry(EntityType.MAGMA_CUBE, "un Cubo de Magma"), Map.entry(EntityType.GHAST, "un Ghast"),
                Map.entry(EntityType.PILLAGER, "un Saqueador"), Map.entry(EntityType.ZOMBIE, "un Zombie"),
                Map.entry(EntityType.SPIDER, "una Araña"));
        private static final Set<EntityType> BEFORE_40 = Set.of(EntityType.ZOMBIE, EntityType.SPIDER);
        private final Map<UUID, EntityType> wanted = new HashMap<>(); // jugador -> tipo que tiene que matar
        private final Set<UUID> done = new HashSet<>();
        private final List<EntityType> pool = new ArrayList<>(); // tipos que quedan sin repartir

        // Uno distinto por jugador; si hay mas jugadores que tipos, se vuelve a barajar la lista
        private EntityType nextType() {
            if (pool.isEmpty()) {
                int day = GameManager.getInstance().getDay();
                List<EntityType> types = TYPES.keySet().stream().filter(t -> day < 40 || !BEFORE_40.contains(t)).toList();
                pool.addAll(types);
                pool.removeAll(wanted.values());
                if (pool.isEmpty()) pool.addAll(types);
                Collections.shuffle(pool);
            }
            return pool.removeLast();
        }

        Target() {
            super("objetivo", "Se busca", "A cada jugador le toca un mob al azar. Tiene 20 minutos para encontrar "
                    + "uno por el mundo y matarlo él mismo, o jugará con 2 corazones menos durante 1 hora.",
                    MEDIUM, 30, 39, 1200);
        }

        @Override
        protected void second(int elapsed) {
            players().filter(p -> !done.contains(p.getUniqueId())).forEach(p -> {
                EntityType type = wanted.get(p.getUniqueId());
                if (type == null) { // al empezar, o el que entra despues
                    type = nextType();
                    wanted.put(p.getUniqueId(), type);
                    p.showTitle(Title.title(MessageUtils.format("<gold>Se busca"),
                            MessageUtils.format("<yellow>Mata a " + TYPES.get(type))));
                    p.sendMessage(MessageUtils.format("<gold>Tu objetivo: <yellow>" + TYPES.get(type)
                            + "<gold>. Búscalo por el mundo y mátalo tú en 20 minutos."));
                } else if (elapsed % 10 == 0)
                    p.sendActionBar(MessageUtils.format("<gold>Se busca: <yellow>" + TYPES.get(type)));
            });
        }

        @EventHandler
        public void onDeath(EntityDeathEvent e) {
            if (!EventManager.isActive(id)) return;
            Player k = e.getEntity().getKiller();
            if (k == null || done.contains(k.getUniqueId()) || wanted.get(k.getUniqueId()) != e.getEntity().getType())
                return;
            done.add(k.getUniqueId());
            k.sendActionBar(MessageUtils.format("<green>Mataste a tu objetivo. Sobreviviste."));
            k.playSound(k.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1f);
        }

        @Override
        protected void finish() {
            players().filter(p -> wanted.containsKey(p.getUniqueId()) && !done.contains(p.getUniqueId()))
                    .forEach(p -> EventPenalty.add(p, 2, System.currentTimeMillis() + EventPenalty.HOUR,
                            "No mataste a tu objetivo: 2 corazones menos durante 1 hora."));
        }

        @Override
        protected void end() {
            wanted.clear();
            pool.clear();
            done.clear();
        }
    }

    /**
     * Creepers de 1 de vida como El coño mio; a los 2 min vuelve a girar la tragamonedas con la segunda parte, como
     * otro evento, y al cerrarse los jugadores se cambian de lugar cada 20 s hasta el final.
     */
    private static final class Swap extends HMEvent {
        private static final int SWAP_FROM = 120, SWAP_EVERY = 20;
        private static final String PART2 = "Los jugadores cambiarán de lugar al azar con otros jugadores durante "
                + "los próximos 3 minutos.";
        private boolean part2;

        Swap() {
            super("intercambio", "El coño mio 2", "Durante 5 minutos aparecerán creepers eléctricos con 1 de vida "
                    + "en la posición de los jugadores.", MEDIUM, 30, 39, 300); // la segunda parte se anuncia aparte
        }

        // tras reiniciar el server se pierde part2: pasado el giro cuenta como empezada
        private boolean part2(int elapsed) {
            return part2 || elapsed > SWAP_FROM + 30;
        }

        @Override
        protected String description(int elapsed) {
            return part2(elapsed) ? description + " " + PART2 : description;
        }

        @Override
        protected void second(int elapsed) {
            if (EasyEvents.creeperRoll(elapsed, seconds)) players().forEach(p -> EasyEvents.creeper(p.getLocation()));
            if (elapsed == SWAP_FROM && !EventSlot.spin(null, name, PART2, () -> part2 = EventManager.isActive(id))) {
                EventSlot.announce(null, name, PART2); // ya giraba otra: solo el anuncio
                part2 = true;
            }
            if (!part2(elapsed) || elapsed % SWAP_EVERY != 0) return;
            List<Player> list = new ArrayList<>(players().toList());
            if (list.size() < 2) return;
            Collections.shuffle(list);
            // en ronda: cada uno va al lugar del siguiente (con 2 es un cambio entre ellos)
            List<Location> at = list.stream().map(Player::getLocation).toList();
            for (int i = 0; i < list.size(); i++) {
                Player p = list.get(i);
                p.teleport(at.get((i + 1) % list.size()));
                p.playSound(p.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 1f);
            }
        }

        @Override
        protected void end() {
            part2 = false;
        }
    }

    // ---------------- 25-49 ----------------

    /**
     * 5 min para llegar a 0 0; al acabar gira la tragamonedas con la segunda parte ("¿Está detrás mío, cierto?") y
     * al cerrarse 3 min ciegos con creepers de 1 de vida alrededor. Fuera de 0 0 hace daño desde los 5 min.
     */
    private static final class Center extends HMEvent {
        private static final int RADIUS = 20, ARRIVE = 300;
        private static final String PART2_NAME = "¿Está detrás mío, cierto?";
        private static final String PART2 = "Durante 3 minutos no salgan de 0 0: estarán ciegos y aparecerán "
                + "creepers a su alrededor.";
        private boolean part2;

        Center() {
            super("centro", "Punto de encuentro", "Tienen 5 minutos para llegar a 0 0 del Overworld o empezarán a "
                    + "recibir daño.", MEDIUM, 25, 49, 480); // la segunda parte se anuncia aparte
        }

        // tras reiniciar el server se pierde part2: pasado el giro cuenta como empezada
        private boolean part2(int elapsed) {
            return part2 || elapsed > ARRIVE + 30;
        }

        @Override
        protected String description(int elapsed) {
            return part2(elapsed) ? description + " " + PART2 : description;
        }

        @Override
        protected void second(int elapsed) {
            if (elapsed < ARRIVE) return;
            if (elapsed == ARRIVE && !EventSlot.spin(null, PART2_NAME, PART2, () -> part2 = EventManager.isActive(id))) {
                EventSlot.announce(null, PART2_NAME, PART2); // ya giraba otra: solo el anuncio
                part2 = true;
            }
            World ow = Bukkit.getWorlds().get(0);
            players().filter(p -> !p.getWorld().equals(ow)
                            || p.getX() * p.getX() + p.getZ() * p.getZ() > RADIUS * RADIUS)
                    .forEach(p -> hurt(p, 2, DamageType.GENERIC));
            if (!part2(elapsed)) return;
            players().forEach(p -> {
                p.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 60, 0, false, false, true));
                if (ThreadLocalRandom.current().nextInt(8) == 0) EasyEvents.creeper(near(p, 3, 6));
            });
        }

        @Override
        protected float progress(int elapsed) {
            return elapsed < ARRIVE ? 1f - elapsed / (float) ARRIVE
                    : 1f - (elapsed - ARRIVE) / (float) (seconds - ARRIVE);
        }

        @Override
        protected String label(int elapsed) {
            return elapsed < ARRIVE ? name + ": llega a 0 0 <white>" + time(ARRIVE - elapsed)
                    : PART2_NAME + " <white>" + time(seconds - elapsed);
        }

        @Override
        protected void end() {
            part2 = false;
        }
    }

    /** Wither Gigante en el techo del Nether: si sigue vivo al acabar, -3 corazones hasta el final del dia. */
    private static final class GiantWither extends HMEvent implements Listener {
        private static final NamespacedKey MARK = new NamespacedKey(HMPlugin.getInstance(), "event_wither");
        private static final int SCALE = 3, HEALTH = 900; // vanilla 300
        private Wither wither;
        private boolean killed;

        GiantWither() {
            super("wither", "Shinzo wo Sasageyo!", "Apareció un Wither Gigante en el techo del Nether. Mátenlo "
                    + "antes de 15 minutos o perderán 3 corazones hasta el final del día.", MEDIUM, 25, 49, 900);
        }

        @Override
        protected void second(int elapsed) {
            if (wither != null && wither.getHealth() <= 0) {
                killed = true;
                return;
            }
            // tambien si se descargo: al volver a cargar es otro objeto
            if (wither == null || !wither.isValid()) find(elapsed);
        }

        private void find(int elapsed) {
            World nether = Bukkit.getWorlds().stream().filter(w -> w.getEnvironment() == World.Environment.NETHER)
                    .findFirst().orElse(null);
            if (nether == null) return;
            for (Wither w : nether.getEntitiesByClass(Wither.class)) // tras reiniciar el server
                if (w.getPersistentDataContainer().has(MARK)) wither = w;
            if (wither != null || elapsed > 1) return;
            // Sobre un jugador al azar (sus coordenadas del Nether), en el techo
            List<Player> in = players().toList();
            double x = 0, z = 0;
            if (!in.isEmpty()) {
                Player p = in.get(ThreadLocalRandom.current().nextInt(in.size()));
                double k = p.getWorld().getEnvironment() == World.Environment.NETHER ? 1 : 1 / 8.0;
                x = p.getX() * k;
                z = p.getZ() * k;
            }
            wither = nether.spawn(new Location(nether, x, 131, z), Wither.class, w -> {
                w.getAttribute(Attribute.SCALE).setBaseValue(SCALE);
                w.getAttribute(Attribute.MAX_HEALTH).setBaseValue(HEALTH);
                w.setHealth(HEALTH);
                w.customName(MessageUtils.format("<dark_red><bold>Wither Gigante"));
                w.setRemoveWhenFarAway(false);
                w.getPersistentDataContainer().set(MARK, PersistentDataType.BYTE, (byte) 1);
                mark(w);
            });
        }

        @Override
        protected boolean done() {
            return killed;
        }

        @Override
        protected String label(int elapsed) {
            String at = wither == null ? "" : " <gray>(" + wither.getLocation().getBlockX() + ", "
                    + wither.getLocation().getBlockZ() + ")";
            return name + at + " <white>" + time(seconds - elapsed);
        }

        @Override
        protected void finish() {
            if (killed) {
                Bukkit.getServer().sendActionBar(MessageUtils.format("<green>Mataron al Wither Gigante."));
                return;
            }
            players().forEach(p -> EventPenalty.add(p, 3, EventPenalty.endOfDay(),
                    "El Wither Gigante sobrevivió: 3 corazones menos hasta el final del día."));
        }

        @Override
        protected void end() {
            if (wither != null && wither.isValid()) wither.remove();
            wither = null;
            killed = false;
        }

        /** Si estaba descargado al acabar, end() no lo pudo borrar: se borra al volver a cargar. */
        @EventHandler
        public void onLoad(EntitiesLoadEvent e) {
            for (Entity en : e.getEntities()) {
                if (!(en instanceof Wither) || !en.getPersistentDataContainer().has(MARK)) continue;
                Bukkit.getScheduler().runTask(HMPlugin.getInstance(), () -> {
                    if (!EventManager.isActive(id)) en.remove();
                });
            }
        }
    }

    /**
     * Simon dice: ordenes que cada vez salen mas seguido y dan menos tiempo (Nacho), contado desde que salen.
     * Cumplirla suena y avisa al momento. Sin trampas: todas hay que cumplirlas. Cada fallo -1 corazon 1 h.
     */
    private static final class Simon extends HMEvent implements Listener {
        private enum Order {
            JUMP("salten"), SNEAK("agáchense"), BREAK("rompan un bloque"), PLACE("pongan un bloque"),
            DROP("suelten un objeto"), EAT("coman algo"), HIT("golpeen a un mob"), SPRINT("corran"),
            SWAP("cambien un objeto de mano"), SLOT("cambien de casilla"),
            // de postura: se miran cada tick
            UP("miren al cielo"), DOWN("miren al suelo"), NORTH("miren al norte"), STILL("quédense quietos");

            final String text;

            Order(String text) {
                this.text = text;
            }
        }

        // ticks: la primera orden da 5 s y deja 2 s de pausa; cada orden quita 5 ticks a las dos, hasta 3 s y 1 s
        // (Nacho: que de tiempo a comer, 1,6 s)
        private static final int FIRST_WAIT = 40, WINDOW = 100, WINDOW_MIN = 60, PAUSE = 40, PAUSE_MIN = 20, STEP = 5;
        private Order order;
        private int left;            // ticks que le quedan a la orden
        private int wait = FIRST_WAIT; // ticks hasta la siguiente
        private int count;           // ordenes dadas
        private int elapsed;
        private final Set<UUID> did = new HashSet<>(), failed = new HashSet<>();
        private final Map<UUID, Location> from = new HashMap<>(); // tambien es la lista de quienes juegan esta orden

        Simon() {
            super("simon", "Simón dice", "Durante 1 minuto salen órdenes rápidas que hay que cumplir. Cada "
                    + "fallo quita 1 corazón máximo durante 1 hora.", MEDIUM, 25, 49, 60);
        }

        @Override
        protected void second(int elapsed) {
            this.elapsed = elapsed;
        }

        private int window() {
            return Math.max(WINDOW_MIN, WINDOW - count * STEP);
        }

        private void start() {
            ThreadLocalRandom r = ThreadLocalRandom.current();
            order = Order.values()[r.nextInt(Order.values().length)];
            left = window();
            count++;
            float pitch = Math.min(2f, 0.8f + count * 0.06f); // el pling sube con la velocidad
            did.clear();
            failed.clear();
            from.clear();
            String text = "Simón dice: " + order.text;
            players().forEach(p -> {
                from.put(p.getUniqueId(), p.getLocation());
                p.showTitle(Title.title(Component.empty(), MessageUtils.format("<yellow>" + text),
                        Title.Times.times(Duration.ZERO, Duration.ofMillis(left * 50L), Duration.ofMillis(150))));
                p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1f, pitch);
            });
        }

        @Override
        protected void tick() {
            if (order == null) {
                // la siguiente solo si su tiempo cabe antes de que acabe el evento
                if (--wait <= 0 && (seconds - elapsed) * 20 >= window()) start();
                return;
            }
            players().filter(p -> from.containsKey(p.getUniqueId())).forEach(p -> {
                if (order == Order.STILL) {
                    Location f = from.get(p.getUniqueId());
                    if (!failed.contains(p.getUniqueId()) && (!f.getWorld().equals(p.getWorld())
                            || f.distanceSquared(p.getLocation()) > 0.25)) fail(p);
                } else if (posture(p)) act(p, order);
            });
            if (--left > 0) return;
            // Se acabo el tiempo: sin cumplir falla; quedarse quieto se cumple al final
            Order o = order;
            order = null;
            wait = Math.max(PAUSE_MIN, PAUSE - (count - 1) * STEP);
            players().filter(p -> from.containsKey(p.getUniqueId()) && !did.contains(p.getUniqueId())
                    && !failed.contains(p.getUniqueId())).forEach(p -> {
                if (o == Order.STILL) done(p);
                else fail(p);
            });
        }

        private boolean posture(Player p) {
            float yaw = (p.getYaw() % 360 + 360) % 360;
            return switch (order) {
                case UP -> p.getPitch() < -50;
                case DOWN -> p.getPitch() > 50;
                case NORTH -> yaw > 135 && yaw < 225;
                case SNEAK -> p.isSneaking();
                case SPRINT -> p.isSprinting();
                default -> false;
            };
        }

        private void act(Player p, Order o) {
            UUID u = p.getUniqueId();
            if (order != o || !EventManager.isActive(id) || !from.containsKey(u) || did.contains(u)
                    || failed.contains(u)) return;
            done(p);
        }

        private void done(Player p) {
            did.add(p.getUniqueId());
            p.sendActionBar(MessageUtils.format("<green><bold>¡Cumpliste!"));
            p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1.4f);
        }

        private void fail(Player p) {
            failed.add(p.getUniqueId());
            p.sendActionBar(MessageUtils.format("<red><bold>¡Fallaste!"));
            p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 1f, 1f);
            EventPenalty.add(p, 1, System.currentTimeMillis() + EventPenalty.HOUR,
                    "Fallaste en Simón dice: 1 corazón menos durante 1 hora.");
        }

        @EventHandler(ignoreCancelled = true)
        public void onJump(PlayerJumpEvent e) {
            act(e.getPlayer(), Order.JUMP);
        }

        @EventHandler(ignoreCancelled = true)
        public void onSneak(PlayerToggleSneakEvent e) {
            if (e.isSneaking()) act(e.getPlayer(), Order.SNEAK);
        }

        @EventHandler(ignoreCancelled = true)
        public void onSprint(PlayerToggleSprintEvent e) {
            if (e.isSprinting()) act(e.getPlayer(), Order.SPRINT);
        }

        @EventHandler(ignoreCancelled = true)
        public void onBreak(BlockBreakEvent e) {
            act(e.getPlayer(), Order.BREAK);
        }

        @EventHandler(ignoreCancelled = true)
        public void onPlace(BlockPlaceEvent e) {
            act(e.getPlayer(), Order.PLACE);
        }

        @EventHandler(ignoreCancelled = true)
        public void onDrop(PlayerDropItemEvent e) {
            act(e.getPlayer(), Order.DROP);
        }

        @EventHandler(ignoreCancelled = true)
        public void onEat(PlayerItemConsumeEvent e) {
            act(e.getPlayer(), Order.EAT);
        }

        @EventHandler(ignoreCancelled = true)
        public void onSwap(PlayerSwapHandItemsEvent e) {
            act(e.getPlayer(), Order.SWAP);
        }

        @EventHandler(ignoreCancelled = true)
        public void onSlot(PlayerItemHeldEvent e) {
            act(e.getPlayer(), Order.SLOT);
        }

        @EventHandler(ignoreCancelled = true)
        public void onHit(EntityDamageByEntityEvent e) {
            if (e.getDamager() instanceof Player p && !(e.getEntity() instanceof Player)
                    && e.getEntity() instanceof LivingEntity) act(p, Order.HIT);
        }

        @Override
        protected void end() {
            order = null;
            wait = FIRST_WAIT;
            count = 0;
            elapsed = 0;
            did.clear();
            failed.clear();
            from.clear();
        }
    }

    /** Levitacion y Slow Falling cada 10 s. */
    private static final class ZeroGravity extends HMEvent {
        ZeroGravity() {
            super("gravedad", "Gravedad cero", "Durante 2 minutos la Levitación y la Caída lenta se van alternando "
                    + "cada 10 segundos.", MEDIUM, 25, 49, 120);
        }

        @Override
        protected void second(int elapsed) {
            boolean up = (elapsed - 1) % 20 < 10;
            players().forEach(p -> {
                p.removePotionEffect(up ? PotionEffectType.SLOW_FALLING : PotionEffectType.LEVITATION);
                p.addPotionEffect(new PotionEffect(up ? PotionEffectType.LEVITATION : PotionEffectType.SLOW_FALLING,
                        40, 0, false, false, true));
            });
        }

        @Override
        protected void end() {
            players().forEach(p -> {
                p.removePotionEffect(PotionEffectType.LEVITATION);
                p.removePotionEffect(PotionEffectType.SLOW_FALLING);
            });
        }
    }

    /** Un jugador lleva una TNT encendida en la cabeza; se pasa pegando a otro. A los 60 s explota. */
    private static final class HotPotato extends HMEvent implements Listener {
        private static final int PASS_COOLDOWN = 20; // ticks: no se puede devolver al instante
        private UUID holder;
        private TNTPrimed tnt;
        private int lastPass = -PASS_COOLDOWN;

        HotPotato() {
            super("papa", "Papa caliente", "Un jugador lleva una TNT encendida que pasa al compañero que golpee. "
                    + "Explota a los 60 segundos y quien la tenga pierde 3 corazones máximos durante 1 hora.",
                    MEDIUM, 25, 49, 60);
        }

        private Player holder() {
            Player p = holder == null ? null : Bukkit.getPlayer(holder);
            if (p != null && p.isValid() && players().anyMatch(q -> q == p)) return p;
            List<Player> in = players().toList(); // se fue, murio o no hay nadie: otro al azar
            if (in.isEmpty()) return null;
            give(in.get(ThreadLocalRandom.current().nextInt(in.size())));
            return Bukkit.getPlayer(holder);
        }

        private void give(Player p) {
            Player old = holder == null ? null : Bukkit.getPlayer(holder);
            if (old != null) old.setGlowing(false);
            if (tnt != null) tnt.remove();
            tnt = null;
            holder = p.getUniqueId();
            p.setGlowing(true);
            p.playSound(p.getLocation(), Sound.ENTITY_TNT_PRIMED, 1f, 1f);
            p.sendActionBar(MessageUtils.format("<red>¡Tienes la papa caliente! Golpea a alguien."));
        }

        @Override
        protected void tick() {
            Player p = holder();
            if (p == null) return;
            if (tnt == null || !tnt.isValid() || !p.getPassengers().contains(tnt)) {
                if (tnt != null) tnt.remove();
                tnt = p.getWorld().spawn(p.getLocation(), TNTPrimed.class, t -> t.setPersistent(false));
                p.addPassenger(tnt);
            }
            tnt.setFuseTicks(200); // explota cuando lo dice el evento, no sola
        }

        // Tambien con los golpes que cancela el no-PvP de antes del dia 40
        @EventHandler(priority = EventPriority.MONITOR)
        public void onHit(EntityDamageByEntityEvent e) {
            if (!EventManager.isActive(id) || !(e.getDamager() instanceof Player d) || !d.getUniqueId().equals(holder)
                    || !(e.getEntity() instanceof Player v) || players().noneMatch(q -> q == v)) return;
            // Un regalito solo se la pasa a otro regalito
            if (HM.LuckyDemon.managers.ScoreboardManager.isGuest(d) && !HM.LuckyDemon.managers.ScoreboardManager.isGuest(v)) return;
            if (Bukkit.getCurrentTick() - lastPass < PASS_COOLDOWN) return;
            lastPass = Bukkit.getCurrentTick();
            give(v);
        }

        @Override
        protected String label(int elapsed) {
            Player p = holder == null ? null : Bukkit.getPlayer(holder);
            return name + (p == null ? "" : ": " + p.getName()) + " <white>" + time(seconds - elapsed);
        }

        @Override
        protected void finish() {
            Player p = holder();
            if (p == null) return;
            Location at = p.getLocation();
            // Solo el efecto y el sonido: no rompe nada ni hace dano (Nacho); el castigo son los corazones
            at.getWorld().spawnParticle(Particle.EXPLOSION_EMITTER, at, 1);
            at.getWorld().playSound(at, Sound.ENTITY_GENERIC_EXPLODE, 4f, 0.8f);
            Bukkit.getServer().sendActionBar(MessageUtils.format("<red>" + p.getName() + " se quedó con la papa caliente."));
            EventPenalty.add(p, 3, System.currentTimeMillis() + EventPenalty.HOUR,
                    "Te explotó la papa caliente: 3 corazones menos durante 1 hora.");
        }

        @Override
        protected void end() {
            if (tnt != null) tnt.remove();
            Player p = holder == null ? null : Bukkit.getPlayer(holder);
            if (p != null) p.setGlowing(false);
            tnt = null;
            holder = null;
        }
    }

    /** Quedarse quieto mas de 5 s en el mismo bloque prende fuego (desde el 70 ese fuego no se apaga: Day70Listener). */
    private static final class FloorIsLava extends HMEvent {
        private static final int STILL_SECONDS = 2;
        private final Map<UUID, Block> block = new HashMap<>();
        private final Map<UUID, Integer> still = new HashMap<>();

        FloorIsLava() {
            super("lava", "El suelo es lava", "Durante 3 minutos, quedarte más de 2 segundos en el mismo bloque te "
                    + "prende fuego.", MEDIUM, 25, 49, 180);
        }

        @Override
        protected void second(int elapsed) {
            players().forEach(p -> {
                Block b = p.getLocation().getBlock(); // no la Location: girar la cabeza no cuenta como moverse
                int s = b.equals(block.put(p.getUniqueId(), b)) ? still.merge(p.getUniqueId(), 1, Integer::sum) : 0;
                if (s == 0) still.remove(p.getUniqueId());
                if (s >= STILL_SECONDS) p.setFireTicks(Math.max(p.getFireTicks(), 80));
            });
        }

        @Override
        protected void end() {
            block.clear();
            still.clear();
        }
    }

    /** Todos a 20 bloques o mas unos de otros: si no, medio corazon por segundo. */
    private static final class Neighbors extends HMEvent {
        private static final int DISTANCE = 20;

        Neighbors() {
            super("vecinos", "Junta de vecinos", "Durante 3 minutos tienen que estar a 20 bloques o más unos de "
                    + "otros o recibirán daño.", MEDIUM, 25, 49, 180);
        }

        @Override
        protected void second(int elapsed) {
            List<Player> in = players().toList();
            // Un regalito cerca no le hace dano a un jugador (al reves si)
            in.stream().filter(p -> in.stream().anyMatch(q -> q != p && q.getWorld().equals(p.getWorld())
                            && (!HM.LuckyDemon.managers.ScoreboardManager.isGuest(q)
                                || HM.LuckyDemon.managers.ScoreboardManager.isGuest(p))
                            && q.getLocation().distanceSquared(p.getLocation()) < DISTANCE * DISTANCE))
                    .forEach(p -> hurt(p, 2, DamageType.GENERIC));
        }
    }

    /** Reloj de 60 s por jugador; cada mob que mata le suma 10 s. Si llega a 0, -4 corazones durante 1 hora. */
    private static final class Borrowed extends HMEvent implements Listener {
        private static final int START = 60, PER_KILL = 10;
        private final Map<UUID, Integer> clock = new HashMap<>();
        private final Set<UUID> out = new HashSet<>();

        Borrowed() {
            super("prestado", "Tiempo prestado", "Durante 5 minutos cada jugador tiene un reloj de 60 segundos y cada "
                    + "mob que mata le suma 10. Si llega a 0, pierde 4 corazones máximos durante 1 hora.",
                    MEDIUM, 25, 49, 300);
        }

        @Override
        protected void second(int elapsed) {
            players().filter(p -> !out.contains(p.getUniqueId())).forEach(p -> {
                int c = clock.getOrDefault(p.getUniqueId(), START + 1) - 1;
                if (c <= 0) {
                    out.add(p.getUniqueId());
                    clock.remove(p.getUniqueId());
                    EventPenalty.add(p, 4, System.currentTimeMillis() + EventPenalty.HOUR,
                            "Se te acabó el tiempo prestado: 4 corazones menos durante 1 hora.");
                    return;
                }
                clock.put(p.getUniqueId(), c);
                p.sendActionBar(MessageUtils.format((c <= 10 ? "<red>" : "<gold>") + "Tiempo prestado: <white>"
                        + time(c)));
            });
        }

        @EventHandler
        public void onKill(EntityDeathEvent e) {
            Player k = e.getEntity().getKiller();
            if (!EventManager.isActive(id) || k == null || !(e.getEntity() instanceof Mob)
                    || !clock.containsKey(k.getUniqueId())) return;
            clock.merge(k.getUniqueId(), PER_KILL, Integer::sum);
            k.sendActionBar(MessageUtils.format("<green>+" + PER_KILL + " s"));
        }

        @Override
        protected void end() {
            clock.clear();
            out.clear();
        }
    }

    /**
     * Sakasama no sekai: curarse hace dano (regeneracion, manzanas, pociones) y el dano cura (caidas, mobs...). La
     * muerte instantanea (vacio, /kill, los 1.000.000 de otros eventos y el dia 80) no se invierte.
     */
    private static final class Inverted extends HMEvent implements Listener {
        private boolean inverting; // el dano que pone onHeal no vuelve a curar

        Inverted() {
            super("sakasama", "Sakasama no sekai", "Durante 5 minutos curarte te hace daño y recibir daño te cura: "
                    + "la regeneración, las manzanas doradas y las pociones te dañan; caerte o que te pegue un mob te "
                    + "cura.", MEDIUM, 25, 49, 300);
        }

        private boolean applies(Entity e) {
            return !inverting && EventManager.isActive(id) && e instanceof Player p && players().anyMatch(x -> x == p);
        }

        @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
        public void onHeal(EntityRegainHealthEvent e) {
            if (!applies(e.getEntity())) return;
            e.setCancelled(true);
            inverting = true;
            try {
                hurt((Player) e.getEntity(), e.getAmount(), DamageType.MAGIC);
            } finally {
                inverting = false;
            }
        }

        /**
         * La Regeneracion solo cura si falta vida (con la vida llena una manzana dorada no hacia nada): se cambia por
         * el dano que habria curado, de golpe (Regeneracion cura 1 cada 50 >> nivel ticks). La Absorcion no se da.
         */
        @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
        public void onEffect(EntityPotionEffectEvent e) {
            PotionEffect eff = e.getNewEffect();
            if (eff == null || eff.isInfinite() || !applies(e.getEntity())) return;
            if (eff.getType().equals(PotionEffectType.ABSORPTION)) {
                e.setCancelled(true);
            } else if (eff.getType().equals(PotionEffectType.REGENERATION)) {
                e.setCancelled(true);
                double amount = Math.max(1, eff.getDuration() / Math.max(1, 50 >> eff.getAmplifier()));
                inverting = true;
                try {
                    hurt((Player) e.getEntity(), amount, DamageType.MAGIC);
                } finally {
                    inverting = false;
                }
            }
        }

        @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
        public void onDamage(EntityDamageEvent e) {
            if (!applies(e.getEntity()) || e.getDamage() >= 1000
                    || e.getCause() == EntityDamageEvent.DamageCause.VOID
                    || e.getCause() == EntityDamageEvent.DamageCause.KILL) return;
            Player p = (Player) e.getEntity();
            double heal = e.getFinalDamage();
            e.setDamage(0); // sigue siendo un golpe (empujon y sonido), sin dano
            p.setHealth(Math.min(p.getAttribute(Attribute.MAX_HEALTH).getValue(), p.getHealth() + heal));
        }
    }
}
