package HM.LuckyDemon.hmevent;

import HM.LuckyDemon.HMPlugin;
import HM.LuckyDemon.managers.GameManager;
import HM.LuckyDemon.labyrinth.LabyrinthManager;
import HM.LuckyDemon.managers.DifficultyManager;
import HM.LuckyDemon.utils.MessageUtils;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.object.ObjectContents;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.PortalType;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Vex;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPortalEnterEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;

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

/**
 * Eventos dificiles (Obsidian, "Ideas para el plugin", DIFICILES). Sin rango en la lista: 50-80. La Lluvia de
 * meteoritos paso a mediano.
 */
final class HardEvents {

    private static final NamespacedKey SKIP = new NamespacedKey(HMPlugin.getInstance(), "skip_effects");

    private HardEvents() {
    }

    static List<HMEvent> all() {
        return List.of(new Toxic(), new InExtremis(), new Mugen(), new Butterflies(), new Broski(), new FastForward());
    }

    private static World overworld() {
        return Bukkit.getWorlds().get(0);
    }

    private static World beginning() {
        return HMPlugin.getInstance().getBeginningManager().getWorld();
    }

    private static World env(World.Environment e) {
        return Bukkit.getWorlds().stream().filter(w -> w.getEnvironment() == e
                && !w.equals(beginning()) && !LabyrinthManager.isLabyrinth(w)).findFirst().orElse(null);
    }

    /** Overworld, Nether o End (no The Beginning ni The Labyrinth). */
    private static boolean vanilla(World w) {
        return !w.equals(beginning()) && !LabyrinthManager.isLabyrinth(w);
    }

    /**
     * Un sitio al azar con suelo, a min-max bloques de 0 0. En mundos de islas (End, The Beginning) el bloque mas
     * alto (solid: el vacio da false); en el Nether se busca hueco de arriba a abajo bajo el techo. Sin sitio: una
     * plataforma de obsidiana.
     */
    private static Location randomGround(World w, int min, int max, Material only) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        boolean nether = w.getEnvironment() == World.Environment.NETHER;
        int x = 0, z = 0;
        for (int i = 0; i < 24; i++) {
            double a = r.nextDouble(Math.PI * 2), d = r.nextDouble(min, max);
            x = (int) (Math.cos(a) * d);
            z = (int) (Math.sin(a) * d);
            if (nether) {
                for (int y = 110; y > 32; y--) {
                    Block b = w.getBlockAt(x, y, z), below = b.getRelative(0, -1, 0);
                    if (b.isEmpty() && b.getRelative(0, 1, 0).isEmpty() && below.getType().isSolid()
                            && below.getType() != Material.MAGMA_BLOCK)
                        return b.getLocation().add(0.5, 0, 0.5);
                }
                continue;
            }
            Block top = w.getHighestBlockAt(x, z);
            if (top.getY() > 40 && top.getType().isSolid() && (only == null || top.getType() == only))
                return top.getLocation().add(0.5, 1, 0.5);
        }
        int y = nether ? 64 : 100;
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++) {
                w.getBlockAt(x + dx, y - 1, z + dz).setType(Material.OBSIDIAN);
                w.getBlockAt(x + dx, y, z + dz).setType(Material.AIR);
                w.getBlockAt(x + dx, y + 1, z + dz).setType(Material.AIR);
            }
        return new Location(w, x + 0.5, y, z + 0.5);
    }

    // ---------------- 50-70 ----------------

    /**
     * Dimensiones toxicas: 5 min para salir del Overworld, el Nether y el End (a The Beginning o The Labyrinth); despues
     * 15 min de dano en ellas.
     */
    private static final class Toxic extends HMEvent {
        private static final int GRACE = 300;

        Toxic() {
            super("toxico", "Dimensiones tóxicas", "El Overworld, el Nether y el End se vuelven tóxicos durante 20 "
                    + "minutos. Tienen 5 minutos para irse a otra dimensión o empezarán a recibir daño.", HARD, 50, 69,
                    1200);
        }

        @Override
        protected boolean available() { // nunca desde el 70, tampoco en las repeticiones del 75
            return GameManager.getInstance().getDay() <= 69;
        }

        @Override
        protected void second(int elapsed) {
            if (elapsed < GRACE) return;
            players().filter(p -> vanilla(p.getWorld())).forEach(p -> hurt(p, 2, DamageType.GENERIC));
        }

        @Override
        protected float progress(int elapsed) {
            return elapsed < GRACE ? 1f - elapsed / (float) GRACE : 1f - (elapsed - GRACE) / (float) (seconds - GRACE);
        }

        @Override
        protected String label(int elapsed) {
            return elapsed < GRACE ? name + ": sal de las dimensiones <white>" + time(GRACE - elapsed)
                    : name + " <white>" + time(seconds - elapsed);
        }
    }

    // ---------------- 50-80 ----------------

    /**
     * in extrema res: todos a un sitio al azar de The Beginning. Su portal lleva al End (sitio al azar de la isla
     * central), el portal de salida del End al Nether (sitio al azar) y de ahi a casa por un portal del Nether. Cada
     * 5 min una dimension se vuelve toxica: The Beginning, el End y el Nether. Acaba cuando todos estan en el Overworld.
     */
    private static final class InExtremis extends HMEvent implements Listener {
        private static final int STEP = 300; // s entre una dimension toxica y la siguiente
        private final Set<UUID> inTransit = new HashSet<>();

        InExtremis() {
            super("extrema", "in extrema res", "Los mandan a The Beginning. Su portal los llevará al End, el del End "
                    + "al Nether y del Nether tienen que volver al Overworld. Cada 5 minutos una dimensión se vuelve "
                    + "tóxica: The Beginning, el End y el Nether.", HARD, 50, 80, 4 * STEP);
        }

        // Sin dragon muerto el End no tiene portal de salida: quedarian atrapados
        @Override
        protected boolean available() {
            World end = env(World.Environment.THE_END);
            return end != null && end.getEnderDragonBattle() != null
                    && end.getEnderDragonBattle().hasBeenPreviouslyKilled();
        }

        // Cuantos segundos lleva toxica la dimension (negativo: todavia no)
        private int toxicFor(World w, int elapsed) {
            int order = w.equals(beginning()) ? 1 : w.getEnvironment() == World.Environment.THE_END && vanilla(w) ? 2
                    : w.getEnvironment() == World.Environment.NETHER && vanilla(w) ? 3 : 0;
            return order == 0 ? -1 : elapsed - order * STEP;
        }

        @Override
        protected void second(int elapsed) {
            World b = beginning();
            if (b == null) return;
            if (elapsed == 1) players().forEach(p -> {
                p.teleport(randomGround(b, 300, 1500, null));
                p.playSound(p.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 0.5f);
            });
            announce(elapsed);
            players().filter(p -> toxicFor(p.getWorld(), elapsed) >= 0).forEach(p -> hurt(p, 2, DamageType.GENERIC));
        }

        @Override
        protected boolean done() {
            return beginning() == null || players().allMatch(p -> p.getWorld().equals(overworld()));
        }

        // Antes que BeginningManager.onGateway (que ignora los cancelados): el viaje es al tick siguiente y una vez
        @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
        public void onPortal(EntityPortalEnterEvent e) {
            if (!EventManager.isActive(id) || !(e.getEntity() instanceof Player p)) return;
            World from = p.getWorld();
            World to;
            if (from.equals(beginning()) && e.getPortalType() == PortalType.END_GATEWAY)
                to = env(World.Environment.THE_END);
            else if (from.getEnvironment() == World.Environment.THE_END && vanilla(from)
                    && e.getPortalType() == PortalType.ENDER) to = env(World.Environment.NETHER);
            else return;
            if (to == null) return;
            e.setCancelled(true);
            if (p.isDead() || !inTransit.add(p.getUniqueId())) return;
            Bukkit.getScheduler().runTask(HMPlugin.getInstance(), () -> {
                inTransit.remove(p.getUniqueId());
                if (!p.isOnline() || p.isDead()) return;
                boolean end = to.getEnvironment() == World.Environment.THE_END;
                p.teleport(end ? randomGround(to, 1000, 2000, Material.END_STONE) : randomGround(to, 100, 1000, null));
                p.playSound(p.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 0.5f);
                p.sendActionBar(MessageUtils.format("<red>" + (end ? "Ahora salgan del End por su portal."
                        : "Ahora vuelvan al Overworld por un portal del Nether.")));
            });
        }

        // La barra muestra los 20 min (label/progress por defecto); cada cambio de fase se anuncia
        private static void announce(int elapsed) {
            String[] dims = {"The Beginning", "El End", "El Nether"};
            int i = elapsed / STEP - 1;
            if (elapsed % STEP == STEP - 60 && i + 1 < dims.length)
                Bukkit.broadcast(MessageUtils.format("<red>" + dims[i + 1] + " se vuelve tóxico en 1 minuto."));
            if (elapsed % STEP != 0 || i < 0 || i >= dims.length) return;
            Bukkit.broadcast(MessageUtils.format("<dark_red><bold>" + dims[i] + " ahora es tóxico."));
            players().forEach(p -> {
                p.showTitle(Title.title(Component.empty(), MessageUtils.format("<dark_red>" + dims[i] + " ahora es tóxico")));
                p.playSound(p.getLocation(), Sound.ENTITY_WITHER_SPAWN, 0.6f, 0.6f);
            });
        }

        @Override
        protected void end() {
            inTransit.clear();
        }
    }

    /** Mugen: los mobs no reciben dano (salvo el vacio y /kill). */
    private static final class Mugen extends HMEvent implements Listener {
        Mugen() {
            super("mugen", "Mugen", "Durante 10 minutos todos los mobs son invulnerables.", HARD, 50, 80, 600);
        }

        @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
        public void onDamage(EntityDamageEvent e) {
            if (!EventManager.isActive(id) || !(e.getEntity() instanceof Mob)) return;
            EntityDamageEvent.DamageCause c = e.getCause();
            if (c != EntityDamageEvent.DamageCause.VOID && c != EntityDamageEvent.DamageCause.KILL) e.setCancelled(true);
        }
    }

    /** Mariposas Electricas: vex que llaman un rayo sobre el jugador al que golpean. */
    private static final class Butterflies extends HMEvent implements Listener {
        private static final NamespacedKey MARK = new NamespacedKey(HMPlugin.getInstance(), "electric_vex");
        private static final int EVERY = 10, MAX_NEAR = 4;
        private final Set<UUID> vexes = new HashSet<>();

        Butterflies() {
            super("mariposas", "Mariposas Eléctricas", "Durante 3 minutos les aparecen vex a los jugadores. Cada "
                    + "golpe de un vex llama un rayo sobre quien lo recibe.", HARD, 50, 80, 180);
        }

        @Override
        protected void second(int elapsed) {
            if (elapsed % EVERY != 1) return;
            players().forEach(p -> {
                long near = p.getLocation().getNearbyEntitiesByType(Vex.class, 32).stream()
                        .filter(v -> v.getPersistentDataContainer().has(MARK)).count();
                if (near >= MAX_NEAR) return;
                Vex vex = p.getWorld().spawn(MediumEvents.near(p, 4, 8).add(0, 2, 0), Vex.class, v -> {
                    v.getPersistentDataContainer().set(MARK, PersistentDataType.BYTE, (byte) 1);
                    v.getPersistentDataContainer().set(SKIP, PersistentDataType.BYTE, (byte) 1);
                    v.setPersistent(false);
                    v.setRemoveWhenFarAway(false);
                    DifficultyManager.setSpecialName(v, "Mariposa Eléctrica", NamedTextColor.YELLOW);
                });
                vex.setTarget(p);
                vexes.add(vex.getUniqueId());
            });
        }

        @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
        public void onHit(EntityDamageByEntityEvent e) {
            if (e.getEntity() instanceof Player p && e.getDamager().getPersistentDataContainer().has(MARK))
                p.getWorld().strikeLightning(p.getLocation());
        }

        @Override
        protected void end() {
            vexes.forEach(id -> {
                Entity v = Bukkit.getEntity(id);
                if (v != null) v.remove();
            });
            vexes.clear();
        }
    }

    /**
     * Mi Broski: grupos de 2 al azar (3 si sobra uno) que comparten vida, hambre y efectos. Cada tick se suman los
     * cambios de cada uno desde el tick anterior y todos quedan igual; si uno muere, mueren todos. Arriba, cada uno ve
     * la cabeza de con quien comparte.
     */
    private static final class Broski extends HMEvent implements Listener {
        private final List<List<UUID>> groups = new ArrayList<>();
        private final Map<UUID, double[]> last = new HashMap<>(); // vida, comida, saturacion del tick anterior
        private final Map<UUID, BossBar> bars = new HashMap<>();

        Broski() {
            super("broski", "Mi Broski", "Durante 3 minutos cada jugador comparte vida, hambre y efectos con otro "
                    + "jugador al azar. Si uno muere, mueren los dos.", HARD, 50, 80, 180);
        }

        // Tambien tras reiniciar el server (los grupos estan en memoria)
        private void pair() {
            // Regalitos solo con regalitos: si uno muere no se lleva a un jugador de verdad
            for (boolean guests : new boolean[]{false, true}) {
                List<UUID> all = new ArrayList<>(players()
                        .filter(p -> HM.LuckyDemon.managers.ScoreboardManager.isGuest(p) == guests)
                        .map(Player::getUniqueId).toList());
                Collections.shuffle(all);
                int from = groups.size();
                for (int i = 0; i + 1 < all.size(); i += 2) groups.add(new ArrayList<>(all.subList(i, i + 2)));
                if (all.size() % 2 == 1 && groups.size() > from) groups.getLast().add(all.getLast());
            }
            for (List<UUID> g : groups)
                for (UUID u : g) {
                    Player p = Bukkit.getPlayer(u);
                    if (p == null) continue;
                    BossBar bar = BossBar.bossBar(names(g, u), 1f, BossBar.Color.PINK, BossBar.Overlay.PROGRESS);
                    bars.put(u, bar);
                    p.showBossBar(bar);
                }
        }

        private static Component names(List<UUID> g, UUID self) {
            Component c = Component.text("Compartes vida con", NamedTextColor.LIGHT_PURPLE);
            for (UUID u : g) {
                if (u.equals(self)) continue;
                Player o = Bukkit.getPlayer(u);
                String n = o == null ? "?" : o.getName();
                ObjectContents head = o != null && o.getPlayerProfile().hasTextures()
                        ? ObjectContents.playerHead(o) : ObjectContents.playerHead(n);
                c = c.append(Component.text(" ")).append(Component.object(head))
                        .append(Component.text(" " + n, NamedTextColor.WHITE));
            }
            return c;
        }

        private List<Player> members(List<UUID> g) {
            Set<Player> playing = new HashSet<>(players().toList());
            return g.stream().map(Bukkit::getPlayer).filter(p -> p != null && playing.contains(p) && !p.isDead()).toList();
        }

        @Override
        protected void tick() {
            if (groups.isEmpty()) {
                if (Bukkit.getCurrentTick() % 20 == 0) pair();
                return;
            }
            for (List<UUID> g : groups) {
                List<Player> in = members(g);
                if (in.size() < 2) continue;
                double hp = 0, food = 0, sat = 0, maxHp = Double.MAX_VALUE;
                double[] base = null;
                for (Player p : in) {
                    double[] l = last.get(p.getUniqueId());
                    if (l != null) base = l;
                }
                if (base == null) base = new double[]{in.getFirst().getHealth(), in.getFirst().getFoodLevel(),
                        in.getFirst().getSaturation()};
                hp = base[0];
                food = base[1];
                sat = base[2];
                for (Player p : in) {
                    // el que entra al grupo (o vuelve) no suma cambios: toma lo compartido
                    double[] l = last.getOrDefault(p.getUniqueId(),
                            new double[]{p.getHealth(), p.getFoodLevel(), p.getSaturation()});
                    hp += p.getHealth() - l[0];
                    food += p.getFoodLevel() - l[1];
                    sat += p.getSaturation() - l[2];
                    maxHp = Math.min(maxHp, p.getAttribute(Attribute.MAX_HEALTH).getValue());
                }
                if (hp <= 0) { // el dano junto los mato: mueren todos
                    in.forEach(p -> hurt(p, 1_000_000, DamageType.GENERIC));
                    in.forEach(p -> last.remove(p.getUniqueId()));
                    continue;
                }
                hp = Math.min(hp, maxHp);
                food = Math.max(0, Math.min(20, food));
                sat = Math.max(0, Math.min(food, sat));
                double[] now = {hp, food, sat};
                for (Player p : in) {
                    p.setHealth(hp);
                    p.setFoodLevel((int) food);
                    p.setSaturation((float) sat);
                    last.put(p.getUniqueId(), now);
                }
                shareEffects(in);
            }
        }

        // El mas fuerte de cada efecto (y el mas largo) para todos; los infinitos (sets, bendiciones) no se comparten
        private static void shareEffects(List<Player> in) {
            Map<org.bukkit.potion.PotionEffectType, PotionEffect> best = new HashMap<>();
            for (Player p : in)
                for (PotionEffect e : p.getActivePotionEffects()) {
                    if (e.isInfinite()) continue;
                    PotionEffect b = best.get(e.getType());
                    if (b == null || e.getAmplifier() > b.getAmplifier()
                            || e.getAmplifier() == b.getAmplifier() && e.getDuration() > b.getDuration())
                        best.put(e.getType(), e);
                }
            for (Player p : in)
                for (PotionEffect e : best.values()) {
                    PotionEffect has = p.getPotionEffect(e.getType());
                    if (has == null || has.getAmplifier() < e.getAmplifier()
                            || has.getAmplifier() == e.getAmplifier() && has.getDuration() + 20 < e.getDuration())
                        p.addPotionEffect(e);
                }
        }

        @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
        public void onDeath(PlayerDeathEvent e) {
            if (!EventManager.isActive(id)) return;
            UUID dead = e.getPlayer().getUniqueId();
            last.remove(dead);
            groups.stream().filter(g -> g.contains(dead)).findFirst().ifPresent(g ->
                    Bukkit.getScheduler().runTask(HMPlugin.getInstance(), () -> members(g).forEach(p -> {
                        last.remove(p.getUniqueId());
                        hurt(p, 1_000_000, DamageType.GENERIC);
                    })));
        }

        @Override
        protected void end() {
            bars.forEach((u, bar) -> {
                Player p = Bukkit.getPlayer(u);
                if (p != null) p.hideBossBar(bar);
            });
            bars.clear();
            groups.clear();
            last.clear();
        }
    }

    /** Fast Forward: los temporizadores (/hm timers) corren x10 (Day70Listener y el Wither de DifficultyManager). */
    private static final class FastForward extends HMEvent {
        FastForward() {
            // Desde el 60: antes no hay temporizadores
            super("fastforward", "Fast Forward", "Durante 5 minutos los temporizadores (Wither, TNT, yunque, "
                    + "experiencia y AFK) corren 10 veces más rápido.", HARD, 60, 80, 300);
        }
    }
}
