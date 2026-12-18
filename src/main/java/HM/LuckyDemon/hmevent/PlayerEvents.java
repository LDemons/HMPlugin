package HM.LuckyDemon.hmevent;

import HM.LuckyDemon.HMPlugin;
import HM.LuckyDemon.utils.EventSlot;
import io.netty.channel.Channel;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelPromise;
import io.papermc.paper.chat.ChatRenderer;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Mannequin;
import org.bukkit.profile.PlayerTextures;
import io.papermc.paper.datacomponent.item.ResolvableProfile;
import org.bukkit.event.EventPriority;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import HM.LuckyDemon.managers.GameManager;
import HM.LuckyDemon.utils.MessageUtils;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import java.util.Set;
import java.util.EnumSet;
import org.bukkit.Tag;
import org.bukkit.Material;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.Chest;
import org.bukkit.block.DoubleChest;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Bee;
import org.bukkit.entity.Creeper;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Ghast;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.PufferFish;
import org.bukkit.entity.Vex;
import org.bukkit.entity.Wither;
import org.bukkit.entity.WitherSkeleton;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import static HM.LuckyDemon.hmevent.EasyEvents.hurt;
import static HM.LuckyDemon.hmevent.EasyEvents.players;

/**
 * Eventos de jugadores (Obsidian, "EVENTOS DE JUGADORES"): la tragamonedas cae en su cabeza. Rangos y detalles que no
 * dice la lista los eligio Claude.
 */
final class PlayerEvents {

    private PlayerEvents() {
    }

    static List<HMEvent> all() {
        return List.of(new AcidRain(), new Pelao(), new Diseases(), new PufferRain(), new Footsteps(), new Diets());
    }

    /** Palgato: 10 min de lluvia acida; bajo la lluvia, medio corazon por segundo. */
    private static final class AcidRain extends HMEvent {
        AcidRain() {
            super("palgato", "Lluvia ácida", "Durante 10 minutos llueve ácido en el Overworld: la lluvia quita medio "
                    + "corazón por segundo. Busquen refugio.", EASY, 5, 24, 600);
        }

        @Override
        protected String owner() {
            return "Palgato";
        }

        @Override
        protected void second(int elapsed) {
            World w = Bukkit.getWorlds().get(0);
            if (!w.hasStorm()) { // al empezar (y si algo la despejo)
                w.setStorm(true);
                w.setWeatherDuration((seconds - elapsed + 1) * 20);
            }
            players().filter(p -> p.getWorld().equals(w) && p.isInRain()).forEach(p -> {
                hurt(p, 1, DamageType.MAGIC);
                p.getWorld().spawnParticle(Particle.DUST, p.getLocation().add(0, 1, 0), 8, 0.3, 0.5, 0.3,
                        new Particle.DustOptions(org.bukkit.Color.fromRGB(120, 200, 40), 1f));
                p.playSound(p.getLocation(), Sound.BLOCK_FIRE_EXTINGUISH, 0.4f, 1.6f);
            });
        }

        @Override
        protected void end() {
            World w = Bukkit.getWorlds().get(0);
            // El Death Train (y el dia 80) se quedan su tormenta
            if (!HMPlugin.getInstance().getBeginningManager().isDeathTrain() && GameManager.getInstance().getDay() < 80)
                w.setStorm(false);
        }
    }

    /**
     * Pelaoordinario: 20 min de loot x3 en los cofres de The Beginning (tambien desde el 60, que no tiene loot), a
     * cambio de: cofres que explotan, creepers x3 de rapidos, ghasts x3 de grandes, withers boca abajo (Dinnerbone),
     * vex que pasan a abejas y wither skeletons que huyen de los creepers.
     */
    private static final class Pelao extends HMEvent implements Listener {
        private static final NamespacedKey MOD = new NamespacedKey(HMPlugin.getInstance(), "pelao");
        private static final NamespacedKey OLD_NAME = new NamespacedKey(HMPlugin.getInstance(), "pelao_name");
        private static final NamespacedKey SKIP = new NamespacedKey(HMPlugin.getInstance(), "skip_effects");
        private static final int CHEST_BLAST_PERCENT = 30, FLEE_RADIUS = 8;
        // A los 10 min se revela a cambio de que (Nacho: hasta ahi es un misterio)
        private static final int REVEAL = 600;
        private static final String REVEALED = "El precio del loot x3: los cofres pueden explotar, los creepers son 3 "
                + "veces más rápidos, los ghasts 3 veces más grandes, los withers están al revés, los vex son abejas y "
                + "los wither skeletons le tienen miedo a los creepers.";
        private int ticks;

        Pelao() {
            super("pelaoordinario", "Loot x3", "Durante 20 minutos los cofres de The Beginning tienen el triple de loot, a "
                    + "cambio de...", HARD, 50, 80, 1200);
        }

        @Override
        protected String owner() {
            return "Pelaoordinario";
        }

        @Override
        protected boolean available() {
            return world() != null;
        }

        private static World world() {
            return HMPlugin.getInstance().getBeginningManager().getWorld();
        }

        @Override
        protected String description(int elapsed) {
            return elapsed >= REVEAL ? REVEALED : description;
        }

        @Override
        protected void second(int elapsed) {
            if (elapsed == REVEAL) EventSlot.announce(owner(), name, REVEALED);
            World w = world();
            if (w == null) return;
            // Transitorios: no se guardan, se vuelven a poner a los que cargan y se van solos al descargar
            w.getEntitiesByClass(Creeper.class).forEach(c -> scale(c, Attribute.MOVEMENT_SPEED));
            w.getEntitiesByClass(Ghast.class).forEach(g -> scale(g, Attribute.SCALE));
            for (Wither wi : w.getEntitiesByClass(Wither.class)) {
                if (wi.getPersistentDataContainer().has(OLD_NAME)) continue;
                Component old = wi.customName();
                wi.getPersistentDataContainer().set(OLD_NAME, PersistentDataType.STRING,
                        old == null ? "" : GsonComponentSerializer.gson().serialize(old));
                // Boca abajo por el nombre; la fuente del pack lo deja sin ancho, asi no se ve
                wi.customName(Component.text("Dinnerbone").font(Key.key("hmplugin", "hidden")));
                wi.setCustomNameVisible(false);
            }
            for (Vex v : w.getEntitiesByClass(Vex.class)) {
                Location at = v.getLocation();
                v.remove();
                Player near = at.getNearbyPlayers(32).stream().findFirst().orElse(null);
                w.spawn(at, Bee.class, b -> {
                    b.getPersistentDataContainer().set(SKIP, PersistentDataType.BYTE, (byte) 1);
                    b.setAnger(Integer.MAX_VALUE);
                    if (near != null) b.setTarget(near);
                });
            }
        }

        private static void scale(LivingEntity e, Attribute attr) {
            AttributeInstance a = e.getAttribute(attr);
            if (a != null && a.getModifier(MOD) == null)
                a.addTransientModifier(new AttributeModifier(MOD, 2, AttributeModifier.Operation.MULTIPLY_SCALAR_1));
        }

        // Cada 5 ticks: los wither skeletons a menos de 8 de un creeper corren en direccion contraria
        @Override
        protected void tick() {
            World w = world();
            if (w == null || ++ticks % 5 != 0) return;
            for (WitherSkeleton ws : w.getEntitiesByClass(WitherSkeleton.class)) {
                Location l = ws.getLocation();
                l.getNearbyEntitiesByType(Creeper.class, FLEE_RADIUS).stream().findFirst().ifPresent(c -> {
                    var away = l.toVector().subtract(c.getLocation().toVector()).setY(0);
                    if (away.lengthSquared() < 0.01) away.setX(1);
                    ws.setTarget(null);
                    ws.getPathfinder().moveTo(l.clone().add(away.normalize().multiply(10)), 1.6);
                });
            }
        }

        @Override
        protected void end() {
            World w = world();
            if (w == null) return;
            w.getEntitiesByClass(Creeper.class).forEach(c -> unscale(c, Attribute.MOVEMENT_SPEED));
            w.getEntitiesByClass(Ghast.class).forEach(g -> unscale(g, Attribute.SCALE));
            w.getEntitiesByClass(Wither.class).forEach(Pelao::restoreName);
        }

        private static void unscale(LivingEntity e, Attribute attr) {
            AttributeInstance a = e.getAttribute(attr);
            if (a != null) a.removeModifier(MOD);
        }

        private static void restoreName(Entity e) {
            String old = e.getPersistentDataContainer().get(OLD_NAME, PersistentDataType.STRING);
            if (old == null) return;
            e.customName(old.isEmpty() ? null : GsonComponentSerializer.gson().deserialize(old));
            e.getPersistentDataContainer().remove(OLD_NAME);
        }

        // Withers que estaban descargados al acabar
        @EventHandler
        public void onLoad(EntitiesLoadEvent e) {
            if (!EventManager.isActive(id)) e.getEntities().stream().filter(en -> en instanceof Wither)
                    .forEach(Pelao::restoreName);
        }

        @EventHandler(ignoreCancelled = true)
        public void onChestOpen(InventoryOpenEvent e) {
            var holder = e.getInventory().getHolder();
            Location loc = e.getInventory().getLocation(); // dobles: el centro de los dos
            if (!EventManager.isActive(id) || !(holder instanceof Chest || holder instanceof DoubleChest)
                    || loc == null || !loc.getWorld().equals(world())
                    || ThreadLocalRandom.current().nextInt(100) >= CHEST_BLAST_PERCENT) return;
            e.setCancelled(true);
            if (holder instanceof Chest) loc = loc.getBlock().getLocation().add(0.5, 0.5, 0.5);
            loc.getWorld().createExplosion(loc, 3, false, true); // sin origen: tambien dana a quien lo abre
        }
    }

    /** Aire propio de quien tiene Asma (EventManager.onAirChange lo impone fuera del agua). */
    static final Map<UUID, Integer> asthmaAir = new ConcurrentHashMap<>();

    /**
     * Eledimins: 10 min; al empezar y cada 2 min 30 s a cada jugador le toca una enfermedad al azar (sin repetir), hasta
     * 4 (s 1, 150, 300 y 450). Duran hasta el final del evento. Lista de Nacho en Obsidian.
     */
    private static final class Diseases extends HMEvent implements Listener {
        private static final String[][] LIST = {
                {"Gripe", "#9ACD32", "El virus te deja sin fuerzas (Debilidad) y los estornudos te hacen soltar lo que tienes en la mano."},
                {"Hipo", "#87CEEB", "Tu diafragma se contrae solo: saltas sin querer cada pocos segundos."},
                {"Artritis", "#A0522D", "Tus articulaciones están inflamadas: te mueves y picas más lento (Lentitud y Fatiga minera)."},
                {"Fiebre", "#FF4500", "Tu temperatura está por las nubes: te sientes débil (Debilidad) y a veces te prendes fuego."},
                {"Anemia", "#F4A6A6", "Te faltan glóbulos rojos y tu cuerpo pide energía todo el rato (Hambre)."},
                {"Esquizofrenia", "#9932CC", "Tiendes a tener alucinaciones visuales y auditivas: ves y oyes mobs que no están ahí."},
                {"Meningitis", "#FF69B4", "Tienes inflamadas las meninges: girar la cámara muy rápido te hace daño."},
                {"Miopía", "#4682B4", "No enfocas de lejos: solo ves hasta 4 chunks."},
                {"Cáncer", "#8B0000", "Las células enfermas te desgastan por dentro: recibes daño cada 30 segundos."},
                {"Enanismo", "#DAA520", "Tu cuerpo dejó de crecer: mides 1 bloque de alto."},
                {"Hidrofobia", "#1E90FF", "Le tienes pánico al agua: el agua y la lluvia te hacen daño."},
                {"Osteoporosis", "#F5F5DC", "Tienes los huesos frágiles: el daño de caída es x3."},
                {"Hipotermia", "#AFEEEE", "Tu cuerpo pierde calor: te congelas poco a poco, salvo cerca de fuego, lava o una fogata."},
                {"Dislexia", "#FFD700", "Se te mezclan las letras: el chat te llega con las letras revueltas."},
                {"Fotofobia", "#FFFF66", "La luz te irrita los ojos: al sol a cielo abierto te da Oscuridad y Lentitud."},
                {"Sordera", "#808080", "Tus oídos no captan nada: no oyes ningún sonido."},
                {"Asma", "#20B2AA", "Al hacer esfuerzo te falta el aire: si corres te bajan las burbujas, y se recuperan cuando te quedas quieto."},
                {"Hemofilia", "#DC143C", "Tu sangre no coagula: cada golpe te deja sangrando unos segundos."},
                {"Obesidad", "#CD853F", "Tu cuerpo pesa más de la cuenta: eres más lento, saltas menos y por huecos de 2 bloques tienes que pasar agachado y despacio."},
                {"Hiperactividad", "#FF8C00", "No puedes estarte quieto: si te quedas parado más de 3 segundos recibes daño, y a veces cambias de casilla sin querer."}};
        private static final int GRIPE = 0, HIPO = 1, ARTRITIS = 2, FIEBRE = 3, ESQUIZOFRENIA = 5, MENINGITIS = 6,
                MIOPIA = 7, CANCER = 8, ENANISMO = 9, HIDROFOBIA = 10, OSTEOPOROSIS = 11, HIPOTERMIA = 12, DISLEXIA = 13,
                FOTOFOBIA = 14, SORDERA = 15, ASMA = 16, HEMOFILIA = 17, OBESIDAD = 18, HIPERACTIVIDAD = 19;
        private static final int RESTLESS_SECONDS = 3;
        private static final int EVERY = 150, MAX_DISEASES = 4;
        private static final int MYOPIA_CHUNKS = 4, HEAT_RADIUS = 4, BLEED_MS = 5000;
        private static final float MENINGITIS_DEGREES = 40; // giro en un solo movimiento (~1 tick)
        private static final NamespacedKey DWARF = new NamespacedKey(HMPlugin.getInstance(), "disease_dwarf");
        private static final NamespacedKey FAT = new NamespacedKey(HMPlugin.getInstance(), "disease_fat");
        private static final NamespacedKey SKIP = new NamespacedKey(HMPlugin.getInstance(), "skip_effects");
        private static final EntityType[] GHOSTS = {EntityType.CREEPER, EntityType.WITHER_SKELETON,
                EntityType.VINDICATOR, EntityType.RAVAGER, EntityType.WARDEN, EntityType.EVOKER, EntityType.CAVE_SPIDER,
                EntityType.BLAZE, EntityType.ENDERMAN, EntityType.PIGLIN_BRUTE};
        private static final Sound[] GHOST_SOUNDS = {Sound.ENTITY_CREEPER_PRIMED, Sound.ENTITY_ZOMBIE_AMBIENT,
                Sound.ENTITY_SKELETON_AMBIENT, Sound.ENTITY_ENDERMAN_STARE, Sound.ENTITY_WARDEN_HEARTBEAT,
                Sound.ENTITY_GHAST_SCREAM, Sound.ENTITY_SPIDER_AMBIENT, Sound.ENTITY_WITHER_AMBIENT,
                Sound.ENTITY_RAVAGER_ROAR};

        // El chat (Dislexia) lo lee desde otro hilo
        private final Map<UUID, List<Integer>> sick = new ConcurrentHashMap<>();
        private final Map<UUID, Integer> cold = new HashMap<>();
        private final Map<UUID, Long> bleedUntil = new HashMap<>(), lastMeningitis = new HashMap<>();
        private final Map<UUID, Location> lastPos = new HashMap<>(), restPos = new HashMap<>();
        private final Map<UUID, Integer> stillSeconds = new HashMap<>();
        private final List<Ghost> ghosts = new ArrayList<>();
        private boolean bleeding, ownFreeze;
        private int ticks;

        private record Ghost(Entity entity, UUID viewer, int from, int until, boolean runner, boolean herobrine) {
        }

        // Easter egg (Nacho): Herobrine de pie a lo lejos, mirandote; se esfuma al mirarlo o al acercarte
        private static final int HEROBRINE_ODDS = 400; // 1 de cada 400 s por jugador con Esquizofrenia
        private static final Key HEROBRINE_SKIN = Key.key("hmplugin", "entity/herobrine");

        Diseases() {
            super("eledimins", "Enfermedades", "Los jugadores comenzarán a recibir enfermedades al azar durante 10 "
                    + "minutos.", MEDIUM, 25, 49, 600);
        }

        @Override
        protected String owner() {
            return "Eledimins";
        }

        private boolean has(Player p, int d) {
            List<Integer> l = sick.get(p.getUniqueId());
            return l != null && l.contains(d);
        }

        @Override
        protected void second(int elapsed) {
            ThreadLocalRandom r = ThreadLocalRandom.current();
            int count = Math.min(MAX_DISEASES, 1 + (elapsed - 1) / EVERY);
            players().forEach(p -> {
                // Tambien a quien entra tarde o tras reiniciar: se pone al dia
                List<Integer> l = sick.computeIfAbsent(p.getUniqueId(), u -> new CopyOnWriteArrayList<>());
                while (l.size() < count) {
                    int n;
                    do n = r.nextInt(LIST.length); while (l.contains(n));
                    l.add(n);
                    // Cada enfermedad con su color: {nombre, color, explicacion}
                    String c = "<" + LIST[n][1] + ">";
                    p.showTitle(Title.title(MessageUtils.format(c + LIST[n][0]),
                            // la explicacion no cabe en el subtitulo (Nacho): va solo en el chat
                            MessageUtils.format("<gray>Te enfermaste, mira el chat"),
                            Title.Times.times(Duration.ofMillis(500), Duration.ofSeconds(4), Duration.ofMillis(500))));
                    p.sendMessage(MessageUtils.format("<gray>Te enfermaste: " + c + "<bold>" + LIST[n][0]
                            + "</bold><gray>. " + c + LIST[n][2]));
                    p.playSound(p.getLocation(), Sound.ENTITY_ZOMBIE_VILLAGER_CURE, 0.6f, 0.6f);
                }
                for (int d : l) apply(p, d, elapsed, r);
            });
        }

        private void apply(Player p, int d, int elapsed, ThreadLocalRandom r) {
            switch (d) {
                case GRIPE -> {
                    effect(p, PotionEffectType.WEAKNESS, 0, 200);
                    if (r.nextInt(20) == 0) {
                        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_PANDA_SNEEZE, 1f, 1f);
                        if (!p.getInventory().getItemInMainHand().isEmpty()) p.dropItem(true);
                    }
                }
                case HIPO -> {
                    if (r.nextInt(5) == 0 && p.isOnGround()) {
                        p.setVelocity(p.getVelocity().setY(0.5));
                        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_PLAYER_BURP, 1f, 1.8f);
                    }
                }
                case ARTRITIS -> {
                    effect(p, PotionEffectType.SLOWNESS, 0, 200);
                    effect(p, PotionEffectType.MINING_FATIGUE, 1, 200);
                }
                case FIEBRE -> {
                    effect(p, PotionEffectType.WEAKNESS, 0, 200);
                    if (r.nextInt(30) == 0) p.setFireTicks(60);
                }
                case ESQUIZOFRENIA -> hallucinate(p, r);
                case MIOPIA -> {
                    if (p.getSendViewDistance() != MYOPIA_CHUNKS) p.setSendViewDistance(MYOPIA_CHUNKS);
                }
                case CANCER -> {
                    if (elapsed % 30 == 0) hurt(p, 2, DamageType.MAGIC);
                }
                case ENANISMO -> {
                    AttributeInstance a = p.getAttribute(Attribute.SCALE);
                    // 1.8 x 0.55 = 1 bloque
                    if (a != null && a.getModifier(DWARF) == null)
                        a.addTransientModifier(new AttributeModifier(DWARF, -0.45, AttributeModifier.Operation.ADD_NUMBER));
                }
                case HIDROFOBIA -> {
                    if (p.isInWaterOrRainOrBubbleColumn()) hurt(p, 2, DamageType.MAGIC);
                }
                case HIPOTERMIA -> {
                    int c = cold.merge(p.getUniqueId(), nearHeat(p) ? -5 : 1, Integer::sum);
                    c = Math.max(0, Math.min(c, 30));
                    cold.put(p.getUniqueId(), c);
                    p.lockFreezeTicks(true); // el juego la bajaria sola fuera de la nieve polvo
                    p.setFreezeTicks(Math.min(p.getMaxFreezeTicks(), c * 7)); // congelado del todo a los 20 s
                    // El dano lo hacemos aqui (el del juego se cancela en onDamage): asi tambien congela con cuero
                    if (p.isFrozen() && elapsed % 2 == 0) {
                        ownFreeze = true;
                        hurt(p, 1, DamageType.FREEZE);
                        ownFreeze = false;
                    }
                }
                case FOTOFOBIA -> {
                    World w = p.getWorld();
                    if (w.getEnvironment() == World.Environment.NORMAL && w.isDayTime() && !w.hasStorm()
                            && p.getEyeLocation().getBlock().getLightFromSky() == 15) {
                        effect(p, PotionEffectType.DARKNESS, 0, 60);
                        effect(p, PotionEffectType.SLOWNESS, 0, 60);
                    }
                }
                case HEMOFILIA -> {
                    if (bleedUntil.getOrDefault(p.getUniqueId(), 0L) > System.currentTimeMillis()) {
                        bleeding = true;
                        hurt(p, 1, DamageType.MAGIC);
                        bleeding = false;
                        p.getWorld().spawnParticle(Particle.DUST, p.getLocation().add(0, 1, 0), 15, 0.3, 0.5, 0.3,
                                new Particle.DustOptions(org.bukkit.Color.fromRGB(150, 0, 0), 1.2f));
                    }
                }
                case OBESIDAD -> {
                    effect(p, PotionEffectType.SLOWNESS, 0, 200);
                    // x1.15 mide 2,07: en huecos de 2 el juego lo obliga a agacharse (se pasa, pero despacio)
                    fat(p, Attribute.SCALE, 0.15);
                    fat(p, Attribute.JUMP_STRENGTH, -0.08); // todavia sube 1 bloque
                    fat(p, Attribute.SNEAKING_SPEED, -0.5);
                }
                case HIPERACTIVIDAD -> {
                    UUID u = p.getUniqueId();
                    Location now = p.getLocation(), before = restPos.put(u, now);
                    boolean still = before != null && before.getWorld().equals(now.getWorld())
                            && before.toVector().setY(0).distanceSquared(now.toVector().setY(0)) < 0.25;
                    int s = still ? stillSeconds.merge(u, 1, Integer::sum) : 0;
                    if (!still) stillSeconds.remove(u);
                    if (s >= RESTLESS_SECONDS) hurt(p, 2, DamageType.MAGIC);
                    if (r.nextInt(15) == 0) p.getInventory().setHeldItemSlot(r.nextInt(9));
                }
                default -> {
                    if (d == 4) effect(p, PotionEffectType.HUNGER, 0, 200); // Anemia
                }
            }
        }

        private static void fat(Player p, Attribute attr, double amount) {
            AttributeInstance a = p.getAttribute(attr);
            if (a != null && a.getModifier(FAT) == null) a.addTransientModifier(new AttributeModifier(FAT, amount,
                    attr == Attribute.SCALE ? AttributeModifier.Operation.ADD_NUMBER
                            : AttributeModifier.Operation.ADD_SCALAR));
        }

        private static boolean nearHeat(Player p) {
            org.bukkit.block.Block c = p.getLocation().getBlock();
            for (int x = -HEAT_RADIUS; x <= HEAT_RADIUS; x++)
                for (int y = -HEAT_RADIUS; y <= HEAT_RADIUS; y++)
                    for (int z = -HEAT_RADIUS; z <= HEAT_RADIUS; z++) {
                        org.bukkit.block.Block b = c.getRelative(x, y, z);
                        switch (b.getType()) {
                            case FIRE, SOUL_FIRE, LAVA -> {
                                return true;
                            }
                            case CAMPFIRE, SOUL_CAMPFIRE -> {
                                if (b.getBlockData() instanceof org.bukkit.block.data.type.Campfire f && f.isLit())
                                    return true;
                            }
                            default -> {
                            }
                        }
                    }
            return false;
        }

        // Mobs que solo ve el enfermo: destellos de medio segundo o que corren hacia el y se esfuman antes de tocarlo
        private void hallucinate(Player p, ThreadLocalRandom r) {
            if (r.nextInt(HEROBRINE_ODDS) == 0) {
                herobrine(p, r);
                return;
            }
            if (r.nextInt(6) == 0) p.playSound(p.getLocation().add(r.nextDouble(-8, 8), 0, r.nextDouble(-8, 8)),
                    GHOST_SOUNDS[r.nextInt(GHOST_SOUNDS.length)], 1f, 1f);
            boolean runner = r.nextInt(12) == 0;
            if (!runner && r.nextInt(5) != 0) return;
            double dist = runner ? 14 : r.nextDouble(6, 12), ang = r.nextDouble(Math.PI * 2);
            Location at = ground(p.getLocation().add(Math.cos(ang) * dist, 0, Math.sin(ang) * dist));
            if (at == null) return;
            at.setDirection(p.getLocation().toVector().subtract(at.toVector()));
            EntityType type = GHOSTS[r.nextInt(GHOSTS.length)];
            Entity g = p.getWorld().spawn(at, type.getEntityClass(), e -> {
                e.setVisibleByDefault(false);
                e.setPersistent(false);
                e.setSilent(true);
                e.setInvulnerable(true);
                e.getPersistentDataContainer().set(SKIP, PersistentDataType.BYTE, (byte) 1);
                if (e instanceof Mob m) {
                    m.setAI(false);
                    m.setCollidable(false);
                }
                if (e instanceof Creeper c) c.setPowered(true);
            });
            p.showEntity(HMPlugin.getInstance(), g);
            ghosts.add(new Ghost(g, p.getUniqueId(), ticks, ticks + (runner ? 60 : 10), runner, false));
        }

        private void herobrine(Player p, ThreadLocalRandom r) {
            double ang = r.nextDouble(Math.PI * 2), dist = r.nextDouble(16, 24);
            Location at = ground(p.getLocation().add(Math.cos(ang) * dist, 0, Math.sin(ang) * dist));
            if (at == null) return;
            at.setDirection(p.getEyeLocation().toVector().subtract(at.clone().add(0, 1.6, 0).toVector()));
            Mannequin h = p.getWorld().spawn(at, Mannequin.class, m -> {
                m.setVisibleByDefault(false);
                m.setPersistent(false);
                m.setSilent(true);
                m.setInvulnerable(true);
                m.setCollidable(false);
                m.setImmovable(true);
                m.setDescription(null); // sin el "NPC" de debajo
                m.setProfile(ResolvableProfile.resolvableProfile().skinPatch(sp -> sp.body(HEROBRINE_SKIN)
                        .model(PlayerTextures.SkinModel.CLASSIC)).build());
                m.getPersistentDataContainer().set(SKIP, PersistentDataType.BYTE, (byte) 1);
            });
            p.showEntity(HMPlugin.getInstance(), h);
            ghosts.add(new Ghost(h, p.getUniqueId(), ticks, ticks + 200, false, true));
        }

        private static Location ground(Location l) {
            for (int dy = 3; dy >= -3; dy--) {
                Location c = l.clone().add(0, dy, 0);
                if (c.getBlock().isPassable() && !c.getBlock().isLiquid()
                        && c.clone().add(0, -1, 0).getBlock().getType().isSolid())
                    return c.getBlock().getLocation().add(0.5, 0, 0.5);
            }
            return null;
        }

        @Override
        protected void tick() {
            ticks++;
            for (Iterator<Ghost> it = ghosts.iterator(); it.hasNext(); ) {
                Ghost g = it.next();
                Player p = Bukkit.getPlayer(g.viewer());
                boolean gone = !g.entity().isValid() || p == null || ticks >= g.until()
                        || !p.getWorld().equals(g.entity().getWorld());
                if (!gone && g.herobrine()) {
                    Location l = g.entity().getLocation().add(0, 1.6, 0);
                    var toHim = l.toVector().subtract(p.getEyeLocation().toVector());
                    // Al mirarlo (tras medio segundo) o al acercarse a menos de 10, desaparece
                    gone = toHim.lengthSquared() < 100 || ticks - g.from() > 10
                            && p.getEyeLocation().getDirection().angle(toHim) < Math.toRadians(12);
                    if (gone) HM.LuckyDemon.events.AchievementListener.grant(p, "lo_viste");
                    else { // siempre mirandote
                        Location look = l.clone().setDirection(toHim.clone().multiply(-1));
                        g.entity().setRotation(look.getYaw(), look.getPitch());
                    }
                }
                if (!gone && g.runner()) {
                    Location l = g.entity().getLocation();
                    var dir = p.getLocation().toVector().subtract(l.toVector()).setY(0);
                    if (dir.lengthSquared() < 1.8 * 1.8) gone = true; // justo antes de tocarlo
                    else {
                        l.add(dir.normalize().multiply(0.4));
                        l.setDirection(dir);
                        g.entity().teleport(l);
                    }
                }
                if (gone) {
                    g.entity().remove();
                    it.remove();
                }
            }
            players().forEach(p -> {
                if (has(p, SORDERA)) {
                    deafen(p, true);
                    p.stopAllSounds(); // los que pone el propio cliente (pasos, romper bloques)
                }
                if (has(p, ASMA)) asthma(p);
            });
        }

        // Sordera: los sonidos que manda el servidor no llegan (antes solo se cortaban 1 tick despues y se oian un poco)
        private static final String DEAF = "hm_deaf";
        private static boolean deafFailed;

        private static void deafen(Player p, boolean on) {
            if (deafFailed) return;
            try {
                Object handle = p.getClass().getMethod("getHandle").invoke(p);
                Object listener = field(handle.getClass(), "connection").get(handle);
                Object conn = field(listener.getClass(), "connection").get(listener);
                Channel ch = (Channel) field(conn.getClass(), "channel").get(conn);
                if (on && ch.pipeline().get(DEAF) == null && ch.pipeline().get("packet_handler") != null)
                    ch.pipeline().addBefore("packet_handler", DEAF, new Muffler());
                else if (!on && ch.pipeline().get(DEAF) != null) ch.pipeline().remove(DEAF);
            } catch (ReflectiveOperationException | RuntimeException ex) {
                deafFailed = true; // queda solo el stopAllSounds de cada tick
                HMPlugin.getInstance().getLogger().warning("Sordera: no se pudieron quitar los sonidos (" + ex + ")");
            }
        }

        private static java.lang.reflect.Field field(Class<?> c, String name) throws NoSuchFieldException {
            for (Class<?> k = c; k != null; k = k.getSuperclass())
                try {
                    java.lang.reflect.Field f = k.getDeclaredField(name);
                    f.setAccessible(true);
                    return f;
                } catch (NoSuchFieldException ignored) {
                }
            throw new NoSuchFieldException(name);
        }

        private static final class Muffler extends ChannelDuplexHandler {
            @Override
            public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) throws Exception {
                String n = msg.getClass().getSimpleName();
                if (n.equals("ClientboundSoundPacket") || n.equals("ClientboundSoundEntityPacket")) {
                    promise.trySuccess();
                    return;
                }
                super.write(ctx, msg, promise);
            }
        }

        // Correr gasta aire, quieto se recupera; sin aire, dano de ahogarse cada segundo y no puede correr
        private void asthma(Player p) {
            UUID u = p.getUniqueId();
            Location now = p.getLocation(), before = lastPos.put(u, now);
            if (p.isUnderWater()) { // bajo el agua manda el juego
                asthmaAir.remove(u);
                return;
            }
            int air = asthmaAir.getOrDefault(u, p.getRemainingAir());
            boolean still = before != null && before.getWorld().equals(now.getWorld())
                    && before.toVector().setY(0).distanceSquared(now.toVector().setY(0)) < 0.0001;
            if (p.isSprinting()) air -= 3;
            else if (still) air += 4;
            air = Math.max(0, Math.min(p.getMaximumAir(), air));
            if (air == 0) {
                p.setSprinting(false);
                if (ticks % 20 == 0) hurt(p, 2, DamageType.DROWN);
            }
            asthmaAir.put(u, air);
            p.setRemainingAir(air);
        }

        // Meningitis: girar rapido duele
        @EventHandler(ignoreCancelled = true)
        public void onTurn(PlayerMoveEvent e) {
            if (!EventManager.isActive(id) || !has(e.getPlayer(), MENINGITIS)) return;
            float yaw = Math.abs(((e.getTo().getYaw() - e.getFrom().getYaw()) % 360 + 540) % 360 - 180);
            float pitch = Math.abs(e.getTo().getPitch() - e.getFrom().getPitch());
            if (yaw + pitch < MENINGITIS_DEGREES) return;
            long now = System.currentTimeMillis();
            if (now - lastMeningitis.getOrDefault(e.getPlayer().getUniqueId(), 0L) < 500) return;
            lastMeningitis.put(e.getPlayer().getUniqueId(), now);
            hurt(e.getPlayer(), 2, DamageType.MAGIC);
        }

        // Osteoporosis x3 de caida y Hemofilia: cada golpe (menos el propio sangrado) te deja sangrando
        @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
        public void onDamage(EntityDamageEvent e) {
            if (!EventManager.isActive(id) || !(e.getEntity() instanceof Player p)) return;
            if (e.getCause() == EntityDamageEvent.DamageCause.FREEZE && !ownFreeze && has(p, HIPOTERMIA)) {
                e.setCancelled(true);
                return;
            }
            if (e.getCause() == EntityDamageEvent.DamageCause.FALL && has(p, OSTEOPOROSIS))
                e.setDamage(e.getDamage() * 3);
            if (!bleeding && has(p, HEMOFILIA)) bleedUntil.put(p.getUniqueId(), System.currentTimeMillis() + BLEED_MS);
        }

        // El bloqueo de congelacion se guarda con el jugador: si se va con Hipotermia y el evento acaba, quedaria congelado
        @EventHandler
        public void onQuit(PlayerQuitEvent e) {
            if (e.getPlayer().isFreezeTickingLocked()) e.getPlayer().lockFreezeTicks(false);
        }

        // Morir cura el frio, el asma y el sangrado (si no, reaparece sin aire o congelado); las enfermedades siguen
        @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
        public void onDeath(PlayerDeathEvent e) {
            UUID u = e.getPlayer().getUniqueId();
            cold.remove(u);
            asthmaAir.remove(u);
            bleedUntil.remove(u);
        }

        // Dislexia: el que la tiene lee el chat con las letras de cada palabra revueltas (despues del formato de ChatListener)
        @EventHandler(priority = EventPriority.HIGHEST)
        public void onChat(AsyncChatEvent e) {
            if (!EventManager.isActive(id)) return;
            ChatRenderer base = e.renderer();
            e.renderer((source, name, message, viewer) -> viewer instanceof Player p && has(p, DISLEXIA)
                    ? base.render(source, name, Component.text(scramble(
                    PlainTextComponentSerializer.plainText().serialize(message))), viewer)
                    : base.render(source, name, message, viewer));
        }

        private static String scramble(String text) {
            ThreadLocalRandom r = ThreadLocalRandom.current();
            StringBuilder out = new StringBuilder();
            for (String w : text.split("(?<= )|(?= )")) {
                List<Character> c = new ArrayList<>();
                for (char ch : w.toCharArray()) c.add(ch);
                if (c.size() > 3) Collections.shuffle(c.subList(1, c.size() - 1), r); // primera y ultima en su sitio
                else if (c.size() > 1) Collections.shuffle(c, r);
                c.forEach(out::append);
            }
            return out.toString();
        }

        private static void effect(Player p, PotionEffectType type, int amp, int ticks) {
            PotionEffect cur = p.getPotionEffect(type);
            if (cur == null || !cur.isInfinite() && cur.getDuration() < ticks / 2)
                p.addPotionEffect(new PotionEffect(type, ticks, amp, false, false));
        }

        @Override
        protected void end() {
            ghosts.forEach(g -> g.entity().remove());
            ghosts.clear();
            for (Player p : Bukkit.getOnlinePlayers()) {
                AttributeInstance a = p.getAttribute(Attribute.SCALE);
                if (a != null) a.removeModifier(DWARF);
                for (Attribute attr : new Attribute[]{Attribute.SCALE, Attribute.JUMP_STRENGTH, Attribute.SNEAKING_SPEED}) {
                    AttributeInstance f = p.getAttribute(attr);
                    if (f != null) f.removeModifier(FAT);
                }
                if (has(p, SORDERA)) deafen(p, false);
                if (has(p, MIOPIA)) p.setSendViewDistance(p.getWorld().getSendViewDistance());
                if (has(p, HIPOTERMIA)) {
                    p.lockFreezeTicks(false);
                    p.setFreezeTicks(0);
                }
            }
            sick.clear();
            cold.clear();
            bleedUntil.clear();
            lastMeningitis.clear();
            lastPos.clear();
            restPos.clear();
            stillSeconds.clear();
            asthmaAir.clear();
        }
    }

    /** Rar_in_black: 3 min de peces globo inflados cayendo del cielo alrededor de cada jugador (envenenan al tocarlos). */
    private static final class PufferRain extends HMEvent implements Listener {
        private static final NamespacedKey MARK = new NamespacedKey(HMPlugin.getInstance(), "rar_fish");
        private static final int PER_SECOND = 2, MAX_NEAR = 20, RADIUS = 8;

        PufferRain() {
            super("rar_in_black", "Lluvia de peces globo", "Durante 3 minutos caen peces globo inflados del cielo. Si te tocan, "
                    + "te envenenan.", EASY, 5, 24, 180);
        }

        @Override
        protected String owner() {
            return "Rar_in_black";
        }

        @Override
        protected void second(int elapsed) {
            ThreadLocalRandom r = ThreadLocalRandom.current();
            players().forEach(p -> {
                long near = p.getLocation().getNearbyEntitiesByType(PufferFish.class, 24).stream()
                        .filter(f -> f.getPersistentDataContainer().has(MARK)).count();
                for (int i = 0; i < PER_SECOND && near + i < MAX_NEAR; i++) {
                    Location at = p.getLocation().add(r.nextDouble(-RADIUS, RADIUS), 10 + r.nextInt(6),
                            r.nextDouble(-RADIUS, RADIUS));
                    if (!at.getBlock().isPassable()) continue; // bajo techo no llueven
                    p.getWorld().spawn(at, PufferFish.class, f -> {
                        f.getPersistentDataContainer().set(MARK, PersistentDataType.BYTE, (byte) 1);
                        f.setPersistent(false);
                        f.setPuffState(2);
                    });
                }
            });
        }

        // Sin dano de caida: si no, mueren al tocar el suelo. Fuera del agua se ahogan solos en unos 15 s
        @EventHandler(ignoreCancelled = true)
        public void onFall(EntityDamageEvent e) {
            if (e.getCause() == EntityDamageEvent.DamageCause.FALL && e.getEntity() instanceof PufferFish
                    && e.getEntity().getPersistentDataContainer().has(MARK)) e.setCancelled(true);
        }

        // No sueltan el pez globo (ni nada)
        @EventHandler
        public void onFishDeath(org.bukkit.event.entity.EntityDeathEvent e) {
            if (e.getEntity() instanceof PufferFish && e.getEntity().getPersistentDataContainer().has(MARK))
                e.getDrops().clear();
        }

        @Override
        protected void end() {
            Bukkit.getWorlds().forEach(w -> w.getEntitiesByClass(PufferFish.class).stream()
                    .filter(f -> f.getPersistentDataContainer().has(MARK)).forEach(Entity::remove));
        }
    }

    /**
     * Tuskaxetes12 (Bruno): 10 min en que caminar hace dano; agachado no. Medio corazon por cada segundo caminado.
     * Cabeza: skin de EuCaos (no hay cuenta de Mojang con ese nombre; Nacho).
     */
    private static final class Footsteps extends HMEvent {
        private final Map<UUID, Location> last = new HashMap<>();
        private final Map<UUID, Integer> walked = new HashMap<>(); // ticks caminados sin agacharse

        Footsteps() {
            super("tuskaxetes12", "Pasos de plomo", "Durante 10 minutos caminar hace daño. Si caminas agachado no te "
                    + "pasa nada.", MEDIUM, 25, 49, 600);
        }

        @Override
        protected String owner() {
            return "EuCaos";
        }

        @Override
        protected void tick() {
            players().forEach(p -> {
                Location now = p.getLocation(), before = last.put(p.getUniqueId(), now);
                if (before == null || !before.getWorld().equals(now.getWorld()) || p.isSneaking() || p.isGliding()
                        || p.isInsideVehicle() || p.isFlying()) return;
                double dx = now.getX() - before.getX(), dz = now.getZ() - before.getZ();
                if (dx * dx + dz * dz < 0.0025 || dx * dx + dz * dz > 25) return; // quieto, o teletransportado
                int t = walked.merge(p.getUniqueId(), 1, Integer::sum);
                if (t % 20 == 0) {
                    hurt(p, 1, DamageType.GENERIC);
                    p.sendActionBar(MessageUtils.format("<red>Agáchate para caminar sin dañarte."));
                }
            });
        }

        @Override
        protected void end() {
            last.clear();
            walked.clear();
        }
    }

    /**
     * Maxi: 10 min; a cada jugador le toca una dieta y comer algo fuera de ella hace 2 corazones de dano (la comida se
     * come igual). La tarta se come desde el bloque, sin item: se mira con PlayerInteractEvent. Cabeza: skin de Misters111.
     */
    private static final class Diets extends HMEvent implements Listener {
        private static final Set<Material> MEAT = EnumSet.of(Material.BEEF, Material.COOKED_BEEF, Material.PORKCHOP,
                Material.COOKED_PORKCHOP, Material.CHICKEN, Material.COOKED_CHICKEN, Material.MUTTON,
                Material.COOKED_MUTTON, Material.RABBIT, Material.COOKED_RABBIT, Material.RABBIT_STEW, Material.COD,
                Material.COOKED_COD, Material.SALMON, Material.COOKED_SALMON, Material.TROPICAL_FISH,
                Material.PUFFERFISH, Material.ROTTEN_FLESH);
        private static final Set<Material> SOFT = EnumSet.of(Material.CAKE, Material.MUSHROOM_STEW,
                Material.BEETROOT_SOUP, Material.RABBIT_STEW, Material.SUSPICIOUS_STEW, Material.HONEY_BOTTLE);
        // {nombre, color, explicacion}; el orden es el de allowed()
        private static final String[][] DIETS = {
                {"Dieta Celíaca", "#E3C16F", "No puedes comer pan ni galletas."},
                {"Dieta Proteica", "#C0392B", "Solo puedes comer carne (y pescado)."},
                {"Dieta Vegetariana", "#27AE60", "No puedes comer nada de carne (ni pescado)."},
                {"Dieta Blanda", "#F5CBA7", "Solo puedes comer tarta, sopas y miel."},
                {"Dieta Líquida", "#F1C40F", "Solo puedes comer miel."}};
        private final Map<UUID, Integer> diet = new ConcurrentHashMap<>();

        Diets() {
            super("maxi", "Dieta estricta", "Durante 10 minutos cada jugador tiene una dieta que debe seguir al pie de "
                    + "la letra: cualquier otra comida le hará daño.", MEDIUM, 25, 49, 600);
        }

        // Maxi aun no tiene nametag: su cabeza es la skin de Misters111 (Nacho)
        @Override
        protected String owner() {
            return "Misters111";
        }

        @Override
        protected boolean available() { // desde el 70 casi toda comida ya hace daño (Nacho)
            return GameManager.getInstance().getDay() < 70;
        }

        private static boolean allowed(int d, Material food) {
            return switch (d) {
                case 0 -> food != Material.BREAD && food != Material.COOKIE;
                case 1 -> MEAT.contains(food);
                case 2 -> !MEAT.contains(food);
                case 3 -> SOFT.contains(food);
                default -> food == Material.HONEY_BOTTLE;
            };
        }

        @Override
        protected void second(int elapsed) {
            players().forEach(p -> diet.computeIfAbsent(p.getUniqueId(), u -> { // al empezar, o el que entra despues
                int d = ThreadLocalRandom.current().nextInt(DIETS.length);
                String c = "<" + DIETS[d][1] + ">";
                p.showTitle(Title.title(MessageUtils.format(c + DIETS[d][0]), MessageUtils.format("<gray>" + DIETS[d][2]),
                        Title.Times.times(Duration.ofMillis(500), Duration.ofSeconds(4), Duration.ofMillis(500))));
                p.sendMessage(MessageUtils.format("<gray>Te tocó la " + c + "<bold>" + DIETS[d][0] + "</bold><gray>. "
                        + c + DIETS[d][2]));
                return d;
            }));
        }

        private void ate(Player p, Material food) {
            Integer d = diet.get(p.getUniqueId());
            if (d == null || allowed(d, food)) return;
            hurt(p, 4, DamageType.MAGIC);
            p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_HURT_DROWN, 1f, 0.6f);
            p.sendActionBar(MessageUtils.format("<" + DIETS[d][1] + ">Eso no está en tu " + DIETS[d][0] + "."));
        }

        @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
        public void onEat(PlayerItemConsumeEvent e) {
            if (EventManager.isActive(id) && e.getItem().getType().isEdible()) ate(e.getPlayer(), e.getItem().getType());
        }

        // Tarta (y tartas con vela): se come si el jugador tiene hambre o esta en creativo
        @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
        public void onCake(PlayerInteractEvent e) {
            if (!EventManager.isActive(id) || e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getClickedBlock() == null
                    || e.getHand() != EquipmentSlot.HAND || e.getPlayer().getFoodLevel() >= 20) return;
            Material m = e.getClickedBlock().getType();
            if (m == Material.CAKE || Tag.CANDLE_CAKES.isTagged(m)) ate(e.getPlayer(), Material.CAKE);
        }

        @Override
        protected void end() {
            diet.clear();
        }
    }
}
