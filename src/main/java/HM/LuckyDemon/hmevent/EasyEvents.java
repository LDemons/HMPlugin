package HM.LuckyDemon.hmevent;

import HM.LuckyDemon.HMPlugin;
import HM.LuckyDemon.managers.GameManager;
import HM.LuckyDemon.utils.MessageUtils;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.type.PointedDripstone;
import org.bukkit.entity.FallingBlock;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Creeper;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Stream;

/** Eventos faciles (lista de Obsidian, "Ideas para el plugin", FACILES). */
final class EasyEvents {

    /** Aire propio de cada jugador durante Branquias (EventManager.onAirChange lo impone). */
    static final Map<UUID, Integer> gillAir = new HashMap<>();

    private static final int QUAKE_RADIUS = 10;     // bloques alrededor del jugador donde se cae el techo
    private static final int QUAKE_TRIES = 2;       // intentos de derrumbe por jugador cada 5 ticks (~8 bloques/s)
    private static final int QUAKE_SCAN_UP = 20;    // hasta donde se busca techo sobre el jugador
    private static final int DRIPSTONE_EVERY = 4;   // 1 de cada 4 derrumbes es una estalactita

    private EasyEvents() {
    }

    static Stream<Player> players() {
        return Bukkit.getOnlinePlayers().stream().map(p -> (Player) p)
                .filter(p -> p.getGameMode() == GameMode.SURVIVAL || p.getGameMode() == GameMode.ADVENTURE);
    }

    /** A quien esta matando la luna ahora mismo: es la unica muerte que cuenta como suya (puede durar dias). */
    static Player moonVictim;

    static void hurt(Player p, double amount, DamageType type) {
        p.damage(amount, DamageSource.builder(type).build());
    }

    static List<HMEvent> all() {
        return List.of(
                height("cielo", "Al cielo", "Tienen 5 minutos para subir a la capa 250 del Overworld o empezarán "
                        + "a recibir daño. Después deben quedarse ahí arriba otros 5 minutos.", true),
                height("abismo", "Downsismo", "Tienen 5 minutos para bajar a la capa -50 del Overworld o empezarán "
                        + "a recibir daño. Después deben quedarse ahí abajo otros 5 minutos.", false),

                new HMEvent("levitacion", "A volar Bobi", "En 5 segundos todos tendrán Levitación 100 durante 3 "
                        + "segundos. Busquen un techo.", HMEvent.EASY, 10, 19, 8) {
                    @Override
                    protected void second(int elapsed) {
                        if (elapsed == 5) players().forEach(p -> p.addPotionEffect(
                                new PotionEffect(PotionEffectType.LEVITATION, 60, 99)));
                    }

                    @Override
                    protected boolean bar() {
                        return false; // Nacho: dura poco, sin contador arriba
                    }
                },

                new HMEvent("creepers", "El coño mio", "Durante 5 minutos aparecerán creepers eléctricos "
                        + "con 1 de vida en la posición de los jugadores.", HMEvent.EASY, 10, 24, 300) {
                    @Override
                    protected void second(int elapsed) {
                        // un solo sorteo: a todos les sale a la vez
                        if (creeperRoll(elapsed, seconds)) players().forEach(p -> creeper(p.getLocation()));
                    }
                },

                new HMEvent("luna", "Baby, I'm preying on you tonight", "Mirar a la luna te mata de un golpe. Dura hasta que alguien "
                        + "la mire.", HMEvent.EASY, 20, 29, 0) {
                    boolean seen;

                    @Override
                    protected void tick() {
                        if (Bukkit.getCurrentTick() % 5 != 0) return;
                        players().filter(EasyEvents::looksAtMoon).findFirst().ifPresent(p -> {
                            seen = true;
                            HM.LuckyDemon.events.AchievementListener.grant(p, "auuuuuu"); // muera o le salte un totem
                            moonVictim = p;
                            hurt(p, 1_000_000, DamageType.GENERIC);
                            moonVictim = null;
                            Bukkit.broadcast(MessageUtils.format("<dark_red>" + p.getName()
                                    + " miró a la luna. <gray>Se acabó " + name + "."));
                        });
                    }

                    @Override
                    protected boolean done() {
                        return seen;
                    }

                    @Override
                    protected boolean available() { // nunca desde el 80, tampoco en las repeticiones del 75
                        return GameManager.getInstance().getDay() < 80;
                    }

                    @Override
                    protected void end() {
                        seen = false; // si no, al volver a lanzarlo acababa al instante
                    }
                },

                new HMEvent("branquias", "Glu glu mamahuevo", "Durante 5 minutos respiran bajo el agua, pero se asfixian "
                        + "fuera de ella.", HMEvent.EASY, 20, 29, 300) {
                    @Override
                    protected void tick() {
                        players().forEach(p -> {
                            if (p.isUnderWater()) {
                                gillAir.put(p.getUniqueId(), p.getMaximumAir());
                                p.addPotionEffect(new PotionEffect(PotionEffectType.WATER_BREATHING, 40, 0,
                                        false, false, true));
                                return;
                            }
                            int air = gillAir.getOrDefault(p.getUniqueId(), p.getRemainingAir()) - 1;
                            if (air <= -20) { // como ahogarse en el agua: 1 corazon y vuelve a 0
                                air = 0;
                                hurt(p, 2, DamageType.DROWN);
                            }
                            gillAir.put(p.getUniqueId(), air);
                            p.setRemainingAir(air);
                        });
                    }

                    @Override
                    protected void end() {
                        gillAir.clear();
                    }
                },

                // Saltar duele: EventManager.onJump
                new HMEvent("salto", "Saltar duele", "Durante 3 minutos, saltar te quita medio corazón.",
                        HMEvent.EASY, 5, 24, 180) {
                },

                new HMEvent("terremoto", "Terremoto", "Durante 1 minuto la tierra tiembla y los techos de las cuevas "
                        + "se derrumban. Salgan a la superficie.", HMEvent.EASY, 5, 24, 60) {
                    long t;

                    @Override
                    protected void tick() {
                        t++;
                        ThreadLocalRandom r = ThreadLocalRandom.current();
                        players().forEach(p -> {
                            if (t % 4 == 0) p.sendHurtAnimation(r.nextFloat() * 360f);
                            if (t % 10 == 0 && p.isOnGround())
                                p.setVelocity(p.getVelocity().add(new Vector(r.nextDouble(-0.15, 0.15), 0.1,
                                        r.nextDouble(-0.15, 0.15))));
                            if (t % 20 == 0) {
                                p.playSound(p.getLocation(), Sound.ENTITY_RAVAGER_ROAR, 0.6f, 0.5f);
                                p.playSound(p.getLocation(), Sound.BLOCK_DEEPSLATE_BREAK, 1f, 0.5f);
                            }
                            if (t % 5 == 0) for (int i = 0; i < QUAKE_TRIES; i++) collapse(p, r);
                        });
                    }

                    @Override
                    protected void end() {
                        t = 0;
                    }
                },

                new HMEvent("paranoia", "Paranoia", "Durante 3 minutos todos tienen el efecto de Oscuridad.",
                        HMEvent.EASY, 5, 24, 180) {
                    @Override
                    protected void second(int elapsed) {
                        // se renueva cada segundo: la leche no sirve y los que entran tambien lo reciben
                        players().forEach(p -> p.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 60, 0,
                                false, false, true)));
                    }
                },

                new Ragdoll());
    }

    /** Ragdoll: cada golpe de un mob (o de su flecha) te lanza 5 veces mas lejos. */
    private static final class Ragdoll extends HMEvent implements Listener {
        Ragdoll() {
            super("ragdoll", "Ragdoll", "Durante 3 minutos cada golpe de un mob te lanza 5 veces más lejos.",
                    HMEvent.EASY, 5, 24, 180);
        }

        @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
        public void onHit(EntityDamageByEntityEvent e) {
            if (!EventManager.isActive(id) || !(e.getEntity() instanceof Player p)) return;
            Entity d = e.getDamager();
            if (!(d instanceof Mob || d instanceof Projectile pr && pr.getShooter() instanceof Mob)) return;
            // el empujon del juego se aplica despues del evento: se multiplica al tick siguiente
            Bukkit.getScheduler().runTask(HMPlugin.getInstance(), () -> {
                Vector v = p.getVelocity();
                p.setVelocity(new Vector(v.getX() * 5, Math.min(1.5, Math.max(0.4, v.getY() * 2.5)), v.getZ() * 5));
            });
        }
    }

    /** Sorteo de creeper de cada segundo: de 1/15 al empezar a 1/6 al final (mas creepers cuanto menos queda). */
    static boolean creeperRoll(int elapsed, int seconds) {
        double t = Math.min(1, elapsed / (double) seconds);
        return ThreadLocalRandom.current().nextDouble() < 1 / 15.0 + (1 / 6.0 - 1 / 15.0) * t;
    }

    /** Creeper electrico de 1 de vida de los eventos (muere de un golpe: EventManager.onEventCreeperHit). */
    static void creeper(Location at) {
        at.getWorld().spawn(at, Creeper.class, c -> {
            c.setPowered(true);
            c.getAttribute(Attribute.MAX_HEALTH).setBaseValue(1);
            c.setHealth(1);
            c.getPersistentDataContainer().set(new NamespacedKey(HMPlugin.getInstance(), "skip_effects"),
                    PersistentDataType.BYTE, (byte) 1);
            c.getPersistentDataContainer().set(EventManager.EVENT_CREEPER, PersistentDataType.BYTE, (byte) 1);
        });
    }

    /** Un bloque natural del techo sobre el jugador (con aire debajo y terreno encima) se cae y hace dano. */
    private static void collapse(Player p, ThreadLocalRandom r) {
        Location l = p.getLocation();
        World w = l.getWorld();
        int x = l.getBlockX() + r.nextInt(-QUAKE_RADIUS, QUAKE_RADIUS + 1);
        int z = l.getBlockZ() + r.nextInt(-QUAKE_RADIUS, QUAKE_RADIUS + 1);
        int top = Math.min(w.getMaxHeight() - 1, l.getBlockY() + QUAKE_SCAN_UP);
        for (int y = l.getBlockY() + 2; y <= top; y++) {
            Block b = w.getBlockAt(x, y, z);
            if (b.getType().isAir()) continue;
            // Solo techo natural bajo tierra: no rompe bases, arboles ni la superficie abierta
            if (!natural(b.getType()) || !b.getRelative(BlockFace.DOWN).getType().isAir()
                    || y >= w.getHighestBlockYAt(x, z)) return;
            boolean drip = r.nextInt(DRIPSTONE_EVERY) == 0;
            Material type = b.getType();
            b.setType(Material.AIR, false);
            Location at = b.getLocation().add(0.5, 0, 0.5);
            FallingBlock fb;
            if (drip) {
                PointedDripstone d = (PointedDripstone) Material.POINTED_DRIPSTONE.createBlockData();
                d.setVerticalDirection(BlockFace.DOWN);
                d.setThickness(PointedDripstone.Thickness.TIP);
                fb = w.spawnFallingBlock(at, d);
                fb.setDamagePerBlock(2f); // como una estalactita del juego
                fb.setMaxDamage(40);
            } else {
                fb = w.spawnFallingBlock(at, type.createBlockData());
                fb.setDamagePerBlock(1f);
                fb.setMaxDamage(6);
            }
            fb.setHurtEntities(true);
            fb.setDropItem(false);
            return;
        }
    }

    private static boolean natural(Material m) {
        return Tag.BASE_STONE_OVERWORLD.isTagged(m) || Tag.BASE_STONE_NETHER.isTagged(m) || Tag.DIRT.isTagged(m)
                || m == Material.GRAVEL || m == Material.SAND || m == Material.COBBLESTONE
                || m == Material.COBBLED_DEEPSLATE || m.name().endsWith("_ORE");
    }

    /** Al cielo / Al abismo: 5 min para llegar a la capa y 5 min sin salir de ella, en el Overworld. */
    private static HMEvent height(String id, String name, String description, boolean up) {
        return new HMEvent(id, name, description, HMEvent.EASY, 10, 19, 600) {
            @Override
            protected void second(int elapsed) {
                if (elapsed < 300) return;
                players().filter(p -> {
                    World w = p.getWorld();
                    double y = p.getLocation().getY();
                    return !w.equals(Bukkit.getWorlds().get(0)) || (up ? y < 250 : y > -50);
                }).forEach(p -> hurt(p, 2, DamageType.GENERIC));
            }

            // La barra va por fase (llegar / quedarse), igual que el tiempo del texto
            @Override
            protected float progress(int elapsed) {
                return 1f - (elapsed % 300) / 300f;
            }

            @Override
            protected String label(int elapsed) {
                String goal = up ? "capa 250" : "capa -50";
                return elapsed < 300
                        ? name + ": llega a la " + goal + " <white>" + time(300 - elapsed)
                        : name + ": quédate en la " + goal + " <white>" + time(600 - elapsed);
            }
        };
    }

    /**
     * Mismo calculo que el cielo de Minecraft: angulo celeste de la hora del dia; el sol va de este (+X) a oeste y la
     * luna esta en el lado opuesto. La luna nueva (fase 4) no se ve y la lluvia la tapa.
     */
    static boolean looksAtMoon(Player p) {
        World w = p.getWorld();
        if (!w.equals(Bukkit.getWorlds().get(0)) || w.hasStorm() || w.getFullTime() / 24000 % 8 == 4) return false;
        double f = ((w.getTime() / 24000.0 - 0.25) % 1 + 1) % 1;
        double angle = (f + (1 - (Math.cos(f * Math.PI) + 1) / 2 - f) / 3) * 2 * Math.PI;
        Vector moon = new Vector(Math.sin(angle), -Math.cos(angle), 0);
        if (moon.getY() < 0.05) return false;
        Location eye = p.getEyeLocation();
        if (eye.getDirection().dot(moon) < 0.9945) return false; // ~6 grados: el tamano de la luna
        return w.rayTraceBlocks(eye, moon, 320, FluidCollisionMode.NEVER, true) == null;
    }
}
