package HM.LuckyDemon.hmevent;

import HM.LuckyDemon.managers.GameManager;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Container;
import org.bukkit.block.TileState;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Player;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import static HM.LuckyDemon.hmevent.EasyEvents.players;

/** Eventos dificiles (Obsidian, "Ideas para el plugin", DIFICILES). */
final class HardEvents {

    private static final int METEOR_CHANCE = 4;       // 1 de cada 4 segundos por jugador
    private static final int METEOR_MAX = 3;          // meteoritos en el aire a la vez por jugador
    private static final int METEOR_FALL_MIN = 30, METEOR_FALL_MAX = 90; // ticks de caida: cada uno a su velocidad
    private static final double METEOR_SIZE_MIN = 1, METEOR_SIZE_MAX = 3.5; // lado del bloque; la explosion va con el
    private static final int METEOR_HEIGHT = 60;
    private static final int METEOR_SAFE = 8;         // no cae a menos de esto de un cofre/horno/barril...
    private static final int GIANT_AT = 10;           // s antes del final: cae el meteorito gigante
    private static final int GIANT_SCALE = 8;         // tamano del bloque (los normales, 2)
    private static final int GIANT_FALL_TICKS = 100;
    private static final int GIANT_HEIGHT = 120;
    private static final int GIANT_POWER_X = 3;       // explosion x3 de la de un meteorito normal

    private HardEvents() {
    }

    static List<HMEvent> all() {
        return List.of(new Meteors());
    }

    /** Lluvia de meteoritos: bola de magma que cae en diagonal sin aviso de donde cae, explota y deja un crater. */
    private static final class Meteors extends HMEvent {

        private static final class Meteor {
            final UUID owner;
            final Location impact, pos;
            final Vector step;
            final BlockDisplay display;
            final boolean giant;
            final double size;
            final int fall;
            int ticks;

            Meteor(UUID owner, Location impact, Location start, BlockDisplay display, boolean giant, double size,
                   int fall) {
                this.owner = owner;
                this.impact = impact;
                this.pos = start;
                this.giant = giant;
                this.size = size;
                this.fall = fall;
                this.step = impact.toVector().subtract(start.toVector()).multiply(1.0 / fall);
                this.display = display;
            }
        }

        private final List<Meteor> meteors = new ArrayList<>();

        Meteors() {
            super("meteoritos", "Lluvia de meteoritos", "Durante 1 minuto y 30 segundos caen meteoritos cerca de "
                    + "los jugadores del Overworld.", HARD, 50, 80, 90);
        }

        @Override
        protected void second(int elapsed) {
            ThreadLocalRandom r = ThreadLocalRandom.current();
            World ow = Bukkit.getWorlds().get(0);
            if (elapsed == seconds - GIANT_AT) { // el final: uno gigante cerca de un jugador al azar del Overworld
                List<Player> in = players().filter(p -> p.getWorld().equals(ow)).toList();
                if (in.isEmpty()) return;
                Player target = in.get(r.nextInt(in.size()));
                for (int i = 0; i < 10 && !launch(target, r, true); i++) ;
                return;
            }
            if (elapsed > seconds - GIANT_AT - 2) return; // el gigante cae solo y no queda ninguno al acabar
            Map<UUID, Integer> count = new HashMap<>();
            meteors.forEach(m -> count.merge(m.owner, 1, Integer::sum));
            players().filter(p -> p.getWorld().equals(ow) && count.getOrDefault(p.getUniqueId(), 0) < METEOR_MAX
                    && r.nextInt(METEOR_CHANCE) == 0).forEach(p -> launch(p, r, false));
        }

        /** false si el punto elegido no sirve (chunk sin cargar o contenedor cerca). */
        private boolean launch(Player p, ThreadLocalRandom r, boolean giant) {
            World w = p.getWorld();
            double a = r.nextDouble(Math.PI * 2), d = r.nextDouble(10, 30);
            int x = (int) Math.floor(p.getX() + Math.cos(a) * d), z = (int) Math.floor(p.getZ() + Math.sin(a) * d);
            if (!w.isChunkLoaded(x >> 4, z >> 4)) return false;
            Location impact = new Location(w, x + 0.5, w.getHighestBlockYAt(x, z) + 1, z + 0.5);
            if (nearContainer(impact)) return false;

            double b = r.nextDouble(Math.PI * 2); // entra en diagonal, como un meteorito
            int height = giant ? GIANT_HEIGHT : METEOR_HEIGHT;
            Location start = impact.clone().add(Math.cos(b) * height / 2, height, Math.sin(b) * height / 2);
            float s = giant ? GIANT_SCALE : (float) r.nextDouble(METEOR_SIZE_MIN, METEOR_SIZE_MAX);
            int fall = giant ? GIANT_FALL_TICKS : r.nextInt(METEOR_FALL_MIN, METEOR_FALL_MAX + 1);
            BlockDisplay display = w.spawn(start, BlockDisplay.class, bd -> {
                bd.setBlock(Material.MAGMA_BLOCK.createBlockData());
                bd.setTransformation(new Transformation(new Vector3f(-s / 2, -s / 2, -s / 2), new AxisAngle4f(),
                        new Vector3f(s, s, s), new AxisAngle4f()));
                bd.setTeleportDuration(1);
                bd.setBrightness(new org.bukkit.entity.Display.Brightness(15, 15));
                bd.setPersistent(false); // si se reinicia el server a mitad de caida, no queda flotando
            });
            meteors.add(new Meteor(p.getUniqueId(), impact, start, display, giant, s, fall));
            w.playSound(start, Sound.ENTITY_BLAZE_SHOOT, 6f, 0.5f); // desde el cielo: no delata donde cae
            if (giant) w.getPlayers().forEach(pl -> {
                pl.playSound(pl.getLocation(), Sound.ENTITY_WITHER_SPAWN, 1f, 0.5f);
                pl.sendActionBar(HM.LuckyDemon.utils.MessageUtils.format("<dark_red><bold>Algo enorme se acerca..."));
            });
            return true;
        }

        @Override
        protected void tick() {
            meteors.removeIf(this::fly);
        }

        /** Mueve un meteorito; true si ya cayo o se perdio. */
        private boolean fly(Meteor m) {
            World w = m.impact.getWorld();
            if (!m.display.isValid() || !w.isChunkLoaded(m.pos.getBlockX() >> 4, m.pos.getBlockZ() >> 4)) {
                m.display.remove();
                return true;
            }
            m.ticks++;
            m.pos.add(m.step);
            m.display.teleport(m.pos);
            double k = m.size / 2; // particulas y sonido a la escala del meteorito
            double spread = 0.6 * k;
            w.spawnParticle(Particle.FLAME, m.pos, (int) Math.ceil(12 * k * k), spread, spread, spread, 0.02 * k);
            w.spawnParticle(Particle.LARGE_SMOKE, m.pos, (int) Math.ceil(6 * k * k), spread, spread, spread, 0.01 * k);
            w.spawnParticle(Particle.LAVA, m.pos, (int) Math.ceil(2 * k), spread, spread, spread, 0);
            // los chicos suenan mas agudos
            if (m.ticks % 10 == 0) w.playSound(m.pos, Sound.ENTITY_BLAZE_BURN, (float) (2 * k), (float) Math.max(0.5, 1.2 - 0.35 * k));
            // Choca con lo primero que encuentre (arbol, techo de una casa...) o al llegar al suelo elegido
            if (m.ticks < m.fall && m.pos.getBlock().isPassable()) return false;
            m.display.remove();
            explode(m.pos.clone(), m.giant, m.size);
            return true;
        }

        private static void explode(Location at, boolean giant, double size) {
            World w = at.getWorld();
            int day = GameManager.getInstance().getDay();
            // los normales van de x0.8 (lado 1) a x1.3 (lado 3,5) de la potencia del dia; el gigante x3
            float power = (float) ((day >= 70 ? 6 : day >= 60 ? 5 : 4) * (giant ? GIANT_POWER_X : 0.6 + 0.2 * size));
            if (giant) w.getPlayers().forEach(pl -> { // se siente en todo el Overworld
                pl.playSound(pl.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, 1f, 0.5f);
                pl.sendHurtAnimation(0);
            });
            w.createExplosion(at, power, true, true); // sin origen: si no, el juego no dana a nadie cercano
            crater(at, Math.max(1, (int) power - 1));
        }

        /** El fondo del crater queda de magma, netherrack y algo de obsidiana, con fuego encima. */
        private static void crater(Location at, int radius) {
            ThreadLocalRandom r = ThreadLocalRandom.current();
            Block c = at.getBlock();
            for (int dx = -radius; dx <= radius; dx++)
                for (int dy = -radius - 1; dy <= 1; dy++)
                    for (int dz = -radius; dz <= radius; dz++) {
                        if (dx * dx + dy * dy + dz * dz > (radius + 1) * (radius + 1)) continue;
                        Block b = c.getRelative(dx, dy, dz);
                        Material t = b.getType();
                        if (!t.isSolid() || t.getHardness() < 0 || b.getState(false) instanceof TileState
                                || !b.getRelative(BlockFace.UP).getType().isAir()) continue;
                        int roll = r.nextInt(100);
                        if (roll < 45) b.setType(Material.MAGMA_BLOCK);
                        else if (roll < 75) {
                            b.setType(Material.NETHERRACK);
                            if (r.nextInt(3) == 0) b.getRelative(BlockFace.UP).setType(Material.FIRE);
                        } else if (roll < 85) b.setType(Material.OBSIDIAN);
                    }
        }

        private static boolean nearContainer(Location at) {
            World w = at.getWorld();
            int cx = at.getBlockX() >> 4, cz = at.getBlockZ() >> 4;
            for (int x = cx - 1; x <= cx + 1; x++)
                for (int z = cz - 1; z <= cz + 1; z++) {
                    if (!w.isChunkLoaded(x, z)) continue;
                    Chunk ch = w.getChunkAt(x, z);
                    for (var s : ch.getTileEntities(bl -> bl.getLocation().distanceSquared(at) < METEOR_SAFE * METEOR_SAFE,
                            false))
                        if (s instanceof Container) return true;
                }
            return false;
        }

        @Override
        protected void end() {
            meteors.forEach(m -> m.display.remove());
            meteors.clear();
        }
    }
}
