package HM.LuckyDemon.utils;

import HM.LuckyDemon.hmevent.EventManager;
import HM.LuckyDemon.HMPlugin;
import HM.LuckyDemon.beginning.BeginningManager;
import HM.LuckyDemon.labyrinth.LabyrinthManager;
import HM.LuckyDemon.managers.GameManager;
import HM.LuckyDemon.managers.Participants;
import HM.LuckyDemon.managers.StatsManager;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.object.ObjectContents;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.FluidCollisionMode;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import com.destroystokyo.paper.event.player.PlayerStopSpectatingEntityEvent;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Creditos finales (/hm creditos): una cancion para todos y, por cada tarjeta (titulo + subtitulo con fundido), una
 * toma de camara que gira alrededor de un lugar: 0 0, donde murio cada caido, las dimensiones y el campeon. Los
 * jugadores miran en espectador pegados a un display vacio y al acabar vuelven a donde y como estaban.
 * Entre toma y toma, pantalla negra (fuente hmplugin:credits del pack) para cortar sin que se vea cargar el mundo.
 * Las canciones son los .ogg de plugins/HMPlugin/creditos/ (con derechos: no van al jar ni a git); al arrancar se
 * arma con ellas un pack aparte que ResourcePackServer manda junto al del plugin al entrar.
 */
public final class Credits implements Listener {

    public static final String DEFAULT_SONG = "luna";
    private static final int LEAD = 40;        // ticks de negro antes de la musica
    private static final int TEST_COUNTDOWN = 5; // s, solo en /hm creditos prueba
    private static final int FADE = 20;        // fundido de cada tarjeta
    private static final int BLACK_IN = 10, BLACK_HOLD = 20, BLACK_OUT = 15; // corte a negro entre tomas
    private static final int DIM_IN = 20, DIM_HOLD = 50; // al cambiar de dimension: fundido mas lento y mas negro
    private static final int OUTRO = 60;       // negro final y vuelta al juego
    private static final double SWEEP = Math.PI / 2; // la camara gira un cuarto de vuelta por toma
    private static final int MIN_SLOT = 140;   // ticks minimos por toma
    // El cliente corta todo sonido al cambiar de dimension: se guardan trozos de cada cancion que siguen desde un
    // punto (cada GRID ticks desde el primer cuarto) y los cambios de dimension caen justo en esos puntos.
    private static final int GRID = 300;
    private static final double GRID_FROM = 0.25;

    private static final String[] FAKE_NAMES = {"Kraken77", "Nubecita", "Tostadita", "ZorroGris", "MrCactus",
            "Lunatika", "Bloquecito", "Sombra_X", "Pancito", "ElTurbo"};
    private static final String[] FAKE_DEATHS = {"fue asesinado por Ultra Ravager", "explotó por Ender Quantum Creeper",
            "cayó desde muy alto", "se ahogó", "fue asesinado por Gato Supernova", "ardió hasta morir",
            "fue asesinado por Bruja Imposible", "fue disparado por Ultra Esqueleto Definitivo", "murió en el Death Train"};

    private static final Map<String, Integer> songs = new TreeMap<>(); // nombre -> duracion en ticks
    private static final Map<String, TreeMap<Integer, String>> resumes = new HashMap<>(); // cancion -> tick -> sonido
    private static byte[] pack;
    private static BukkitTask task;
    private static String playing;
    private static ItemDisplay camera; // display vacio: un armor stand invisible se ve en espectador
    private static double shotAngle, shotScale, shotLift; // encuadre de la toma actual, elegido para no quedar dentro de bloques
    private static boolean detaching;
    private static final Set<UUID> watching = new HashSet<>();
    private static final Map<UUID, Integer> arrived = new HashMap<>(); // tick del ultimo teleport a la camara
    private static final List<Chunk> tickets = new ArrayList<>();
    private static NamespacedKey returnKey;

    /** Una toma: tarjeta y lugar; la camara gira a r bloques y h de alto, subiendo rise en toda la toma. */
    /** finale: va al final de su dimension (o con el cierre si es del Overworld). */
    private record Card(Component title, Component sub, Location at, double r, double h, double rise, boolean champion,
                        boolean finale) {
    }

    public Credits(HMPlugin plugin) {
        returnKey = new NamespacedKey(plugin, "credits_return");
    }

    /** Arma el pack de musica con los .ogg de la carpeta (nombre del archivo = nombre de la cancion). */
    public static void load(File folder) {
        songs.clear();
        resumes.clear();
        pack = null;
        folder.mkdirs();
        File[] files = folder.listFiles((d, n) -> n.toLowerCase().endsWith(".ogg"));
        if (files == null || files.length == 0) return;
        Arrays.sort(files);
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            StringBuilder sounds = new StringBuilder("{");
            try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
                for (File f : files) {
                    String name = f.getName().substring(0, f.getName().length() - 4).toLowerCase().replaceAll("[^a-z0-9_]", "_");
                    byte[] ogg = Files.readAllBytes(f.toPath());
                    int ticks = oggTicks(ogg);
                    songs.put(name, ticks);
                    sound(zip, sounds, name, ogg);
                    TreeMap<Integer, String> parts = new TreeMap<>();
                    for (Map.Entry<Integer, byte[]> part : suffixes(ogg, ticks).entrySet()) {
                        String id = name + "_" + part.getKey();
                        sound(zip, sounds, id, part.getValue());
                        parts.put(part.getKey(), "creditos." + id);
                    }
                    resumes.put(name, parts);
                }
                put(zip, "assets/hmplugin/sounds.json", sounds.append('}').toString().getBytes(StandardCharsets.UTF_8));
                try (java.io.InputStream icon = HMPlugin.getInstance().getResource("server-icon.png")) {
                    if (icon != null) put(zip, "pack.png", icon.readAllBytes());
                }
                put(zip, "pack.mcmeta",("{\"pack\":{\"description\":\"HM: musica de los creditos\",\"pack_format\":46,"
                        + "\"supported_formats\":[46,999],\"min_format\":46,\"max_format\":999}}").getBytes(StandardCharsets.UTF_8));
            }
            pack = bytes.toByteArray();
            HMPlugin.getInstance().getLogger().info("Musica de los creditos: " + songs.keySet());
        } catch (Exception e) {
            songs.clear();
            HMPlugin.getInstance().getLogger().warning("No se pudo armar la musica de los creditos: " + e.getMessage());
        }
    }

    private static void sound(ZipOutputStream zip, StringBuilder sounds, String id, byte[] ogg) throws java.io.IOException {
        put(zip, "assets/hmplugin/sounds/creditos/" + id + ".ogg", ogg);
        if (sounds.length() > 1) sounds.append(',');
        // Alcance enorme: suena en un punto fijo y se tiene que oir en cualquier lado
        sounds.append("\"creditos.").append(id).append("\":{\"sounds\":[{\"name\":\"hmplugin:creditos/")
                .append(id).append("\",\"stream\":true,\"attenuation_distance\":1000000}]}");
    }

    /**
     * Trozos que siguen la cancion desde cada punto de la cuadricula (tick real de inicio -> ogg). Se copian paginas
     * enteras sin recodificar: encabezados + paginas desde la primera que empieza en ese punto, con numeracion,
     * posicion y CRC nuevos.
     */
    static TreeMap<Integer, byte[]> suffixes(byte[] b, int ticks) throws java.io.IOException {
        List<int[]> pages = new ArrayList<>(); // inicio, largo
        for (int i = 0; i + 27 <= b.length; ) {
            int segs = b[i + 26] & 0xFF, len = 27 + segs;
            for (int s = 0; s < segs; s++) len += b[i + 27 + s] & 0xFF;
            pages.add(new int[]{i, len});
            i += len;
        }
        int headers = 0, packets = 0; // paginas hasta cerrar los 3 paquetes de encabezado
        while (packets < 3 && headers < pages.size()) {
            int o = pages.get(headers++)[0], segs = b[o + 26] & 0xFF;
            for (int s = 0; s < segs; s++) if ((b[o + 27 + s] & 0xFF) < 255) packets++;
        }
        long rate = le(b, 27 + (b[26] & 0xFF) + 12, 4);
        TreeMap<Integer, byte[]> out = new TreeMap<>();
        int p = headers + 1;
        for (int g = (int) Math.ceil(ticks * GRID_FROM / GRID) * GRID; g <= ticks - OUTRO - MIN_SLOT; g += GRID) {
            long target = g * rate / 20;
            while (p < pages.size() && (le(b, pages.get(p - 1)[0] + 6, 8) < target   // -1 (sin paquete) tambien salta
                    || (b[pages.get(p)[0] + 5] & 1) != 0)) p++;                     // pagina que sigue un paquete
            if (p >= pages.size()) break;
            long base = le(b, pages.get(p - 1)[0] + 6, 8);
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            o.write(b, 0, pages.get(headers)[0]);
            int seq = headers;
            for (int q = p; q < pages.size(); q++) {
                byte[] page = Arrays.copyOfRange(b, pages.get(q)[0], pages.get(q)[0] + pages.get(q)[1]);
                long gr = le(page, 6, 8);
                if (gr != -1) putLe(page, 6, gr - base, 8);
                putLe(page, 18, seq++, 4);
                putLe(page, 22, 0, 4);
                putLe(page, 22, crc(page), 4);
                o.write(page);
            }
            out.putIfAbsent((int) Math.round(base * 20.0 / rate), o.toByteArray());
        }
        return out;
    }

    private static final int[] CRC = new int[256];

    static {
        for (int i = 0; i < 256; i++) {
            int r = i << 24;
            for (int j = 0; j < 8; j++) r = (r & 0x80000000) != 0 ? (r << 1) ^ 0x04C11DB7 : r << 1;
            CRC[i] = r;
        }
    }

    private static int crc(byte[] d) {
        int c = 0;
        for (byte x : d) c = (c << 8) ^ CRC[((c >>> 24) ^ (x & 0xFF)) & 0xFF];
        return c;
    }

    private static void putLe(byte[] b, int at, long v, int n) {
        for (int i = 0; i < n; i++) b[at + i] = (byte) (v >>> (8 * i));
    }

    // Fecha fija: si no, el sha1 cambia en cada arranque y todos vuelven a bajar los MB de musica
    private static void put(ZipOutputStream zip, String path, byte[] data) throws java.io.IOException {
        ZipEntry entry = new ZipEntry(path);
        entry.setTime(1767225600000L);
        zip.putNextEntry(entry);
        zip.write(data);
        zip.closeEntry();
    }

    /** Duracion de un Ogg Vorbis: posicion de la ultima pagina / frecuencia del encabezado. */
    static int oggTicks(byte[] b) {
        int id = 27 + (b[26] & 0xFF);                  // primer paquete: "\1vorbis", version, canales, frecuencia
        long rate = le(b, id + 12, 4);
        for (int i = b.length - 14; i >= 0; i--) {
            if (b[i] == 'O' && b[i + 1] == 'g' && b[i + 2] == 'g' && b[i + 3] == 'S')
                return (int) (le(b, i + 6, 8) * 20 / rate);
        }
        throw new IllegalArgumentException("no es un ogg");
    }

    private static long le(byte[] b, int at, int n) {
        long v = 0;
        for (int i = n - 1; i >= 0; i--) v = v << 8 | (b[at + i] & 0xFF);
        return v;
    }

    public static byte[] pack() {
        return pack;
    }

    public static Set<String> songs() {
        return songs.keySet();
    }

    public static boolean running() {
        return task != null;
    }

    /** test: 10 jugadores inventados para ver como queda, con cuenta atras (los creditos de verdad no la tienen). */
    public static boolean start(String song, boolean test) {
        Integer ticks = songs.get(song);
        if (ticks == null) return false;
        stop();
        if (HM.LuckyDemon.hmevent.EventManager.get() != null) HM.LuckyDemon.hmevent.EventManager.get().cancelAll();
        playing = song;
        List<Card> cards = order(test ? testCards() : cards());
        int n = cards.size();
        int end = Math.max(n * MIN_SLOT, ticks - OUTRO);
        int[] at = new int[n + 1]; // tick de inicio de cada toma
        at[n] = end;
        Map<Integer, String> plays = new HashMap<>();
        plays.put(0, "creditos." + song);
        TreeMap<Integer, String> resume = resumes.getOrDefault(song, new TreeMap<>());
        // Cada cambio de dimension cae en un trozo de la cancion, que suena 1 tick despues del corte (DIM_IN tras el
        // inicio de la toma), con el jugador ya en el otro mundo; entre cambio y cambio, tomas repartidas por igual
        boolean[] change = new boolean[n];
        List<Integer> bounds = new ArrayList<>();
        for (int b = 1; b < n; b++)
            if (cards.get(b).at().getWorld() != cards.get(b - 1).at().getWorld()) {
                bounds.add(b);
                change[b] = true;
            }
        int[] cutAt = assign(bounds, n, end, resume);
        bounds.add(n);
        int from = 0;
        for (int j = 0; j < bounds.size(); j++) {
            int b = bounds.get(j), t = b == n ? end : cutAt[j];
            if (b < n) {
                at[b] = t;
                Map.Entry<Integer, String> s = resume.ceilingEntry(t + DIM_IN + 1); // sin trozo justo: el siguiente
                if (s != null) plays.putIfAbsent(s.getKey(), s.getValue());
            }
            for (int i = from + 1; i < b; i++) at[i] = at[from] + (t - at[from]) * (i - from) / (b - from);
            from = b;
        }
        int last = Math.max(ticks, end + OUTRO);
        task = new BukkitRunnable() {
            int t = -LEAD - (test ? TEST_COUNTDOWN * 20 : 0);
            int i = -1;  // toma actual
            int shot;    // ticks desde el ultimo corte
            Card current;

            @Override
            public void run() {
                if (t < -LEAD) {
                    if (t % 20 == 0) for (Player p : Bukkit.getOnlinePlayers())
                        p.sendActionBar(MessageUtils.format("<gray>Prueba de créditos en <white>" + (-(t + LEAD) / 20)));
                } else if (t == -LEAD) {
                    showBlack(FADE, 100000, 0);
                } else if (t == -LEAD + FADE) {
                    for (Player p : Bukkit.getOnlinePlayers()) enter(p);
                }
                String sound = plays.get(t);
                if (sound != null) for (Player p : Bukkit.getOnlinePlayers()) {
                    if (t == 0) p.stopSound(SoundCategory.MUSIC);
                    // En un lugar fijo, no pegado al jugador (el cliente recrea al jugador al cambiar de mundo)
                    p.playSound(p.getLocation(), "hmplugin:" + sound, SoundCategory.MASTER, 1f, 1f);
                }
                if (t >= 0 && t < end) {
                    if (t == at[i + 1]) {
                        i++;
                        if (i == 0) showBlack(0, BLACK_IN + BLACK_HOLD, BLACK_OUT); // ya esta en negro
                        else if (change[i]) showBlack(DIM_IN, DIM_HOLD, BLACK_OUT);
                        else showBlack(BLACK_IN, BLACK_HOLD, BLACK_OUT);
                    }
                    int k = t - at[i], len = at[i + 1] - at[i];
                    int in = change[i] ? DIM_IN : BLACK_IN, cardAt = in + (change[i] ? DIM_HOLD : BLACK_HOLD) + BLACK_OUT;
                    if (k == in) {
                        current = cards.get(i);
                        cut(current);
                        shot = 0;
                    } else if (k == cardAt) {
                        Title title = Title.title(current.title(), current.sub(), times(FADE, len - cardAt - FADE * 2, FADE));
                        for (Player p : Bukkit.getOnlinePlayers()) p.showTitle(title);
                    }
                    if (current != null && current.champion() && (k == cardAt + 20 || k == cardAt + 45 || k == cardAt + 70))
                        fireworks(current.at());
                    if (current != null && camera != null) move(current, (double) shot++ / len);
                } else if (t == end) {
                    showBlack(BLACK_IN, 100000, 0);
                } else if (t == end + BLACK_IN) {
                    restoreAll();
                    showBlack(0, 10, 30);
                }
                if (camera != null && t < end + BLACK_IN) for (Player p : Bukkit.getOnlinePlayers()) follow(p);
                if (t > -LEAD + FADE && t < end + BLACK_IN) for (Player p : Bukkit.getOnlinePlayers()) hush(p);
                if (++t > last) stop();
            }
        }.runTaskTimer(HMPlugin.getInstance(), 0L, 1L);
        for (Card c : cards) preload(c.at());
        return true;
    }

    /**
     * Elige un trozo de la cancion para cada cambio de dimension (tick de inicio de esa toma): en orden, con al menos
     * minSlot por toma, lo mas cerca posible de un reparto parejo (programacion dinamica sobre los trozos). Si no
     * alcanzan, prueba con tomas mas cortas; si tampoco, reparto parejo y la musica salta al trozo siguiente.
     */
    private static int[] assign(List<Integer> breaks, int n, int end, TreeMap<Integer, String> resume) {
        int m = breaks.size();
        int[] times = resume.keySet().stream().mapToInt(k -> k - DIM_IN - 1).toArray();
        int g = times.length;
        for (int min : new int[]{MIN_SLOT, 100}) {
            if (m == 0) break;
            long[][] cost = new long[m][g];
            int[][] prev = new int[m][g];
            for (int j = 0; j < m; j++) {
                int b = breaks.get(j), before = b - (j == 0 ? 0 : breaks.get(j - 1));
                for (int k = 0; k < g; k++) {
                    cost[j][k] = Long.MAX_VALUE;
                    int t = times[k];
                    if (end - t < (n - b) * min) continue; // que quepan todas las tomas que faltan
                    long c = Math.abs(t - (long) end * b / n);
                    if (j == 0) {
                        if (t >= before * min) cost[j][k] = c;
                    } else for (int q = 0; q < k; q++)
                        if (cost[j - 1][q] != Long.MAX_VALUE && t - times[q] >= before * min && cost[j - 1][q] + c < cost[j][k]) {
                            cost[j][k] = cost[j - 1][q] + c;
                            prev[j][k] = q;
                        }
                }
            }
            int best = -1;
            for (int k = 0; k < g; k++)
                if (cost[m - 1][k] != Long.MAX_VALUE && (best < 0 || cost[m - 1][k] < cost[m - 1][best])) best = k;
            if (best < 0) continue;
            int[] out = new int[m];
            for (int j = m - 1; j >= 0; j--) {
                out[j] = times[best];
                best = prev[j][best];
            }
            return out;
        }
        int[] out = new int[m];
        for (int j = 0; j < m; j++) out[j] = (int) ((long) end * breaks.get(j) / n);
        return out;
    }

    /**
     * Agrupa las tomas por dimension (cada cambio corta la musica en el cliente): HM y caidos del Overworld, Nether,
     * End, The Beginning y The Labyrinth (cada una con sus caidos y, al final, el campeon si esta ahi) y el cierre en
     * el Overworld (campeon, muertes totales, creditos).
     */
    private static List<Card> order(List<Card> cards) {
        Card intro = cards.getFirst(), credit = cards.get(cards.size() - 2), last = cards.getLast();
        Map<Card, Integer> key = new IdentityHashMap<>();
        for (Card c : cards) {
            int d = dim(c.at().getWorld());
            key.put(c, c == intro ? -1 : c == credit ? 1000 : c == last ? 1001 : c.finale() && d == 0 ? 900 : d * 10 + (c.finale() ? 5 : 0));
        }
        List<Card> out = new ArrayList<>(cards);
        out.sort(Comparator.comparingInt(key::get));
        return out;
    }

    private static int dim(World w) {
        if (w.getName().equals(BeginningManager.WORLD_NAME)) return 3;
        if (w.getName().equals(LabyrinthManager.WORLD_NAME)) return 4;
        return switch (w.getEnvironment()) {
            case NORMAL -> 0;
            case NETHER -> 1;
            case THE_END -> 2;
            default -> 5;
        };
    }

    public static void stop() {
        if (task == null) return;
        task.cancel();
        task = null;
        restoreAll();
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.stopSound(SoundCategory.MASTER);
            p.clearTitle();
        }
        tickets.forEach(c -> c.removePluginChunkTicket(HMPlugin.getInstance()));
        tickets.clear();
    }

    // --- Camara ---

    private static void cut(Card c) {
        frame(c);
        ItemDisplay old = camera;
        camera = c.at().getWorld().spawn(camPos(c, 0), ItemDisplay.class, d -> {
            d.setPersistent(false);
            d.setTeleportDuration(3); // el cliente suaviza el movimiento (sin esto la camara va a saltitos)
        });
        if (old != null) old.remove();
    }

    /** Busca angulo y distancia donde toda la vuelta quede en el aire y con vista libre al punto. */
    private static void frame(Card c) {
        double base = Math.floorMod(c.at().hashCode(), 360) / 180.0 * Math.PI;
        // Si ninguna sirve (cerrado o lleno de picos), se sube toda la toma
        for (double lift : new double[]{0, 10, 25, 50})
            for (double scale : new double[]{1, 0.75, 0.5, 0.3})
                for (int i = 0; i < 12; i++) {
                    shotAngle = base + i * Math.PI / 6;
                    shotScale = scale;
                    shotLift = lift;
                    if (clear(c)) return;
                }
        shotAngle = base;
        shotScale = 1;
        shotLift = 50;
    }

    private static boolean clear(Card c) {
        Location target = c.at().clone().add(0, 1 + shotLift, 0);
        for (int i = 0; i <= 4; i++) {
            Location pos = camPos(c, i / 4.0);
            if (!pos.getBlock().isPassable() || pos.getBlock().isLiquid()) return false;
            Vector to = target.toVector().subtract(pos.toVector());
            if (to.lengthSquared() > 0.01 && pos.getWorld().rayTraceBlocks(pos, to, to.length(), FluidCollisionMode.NEVER, true) != null)
                return false;
        }
        return true;
    }

    private static void move(Card c, double progress) {
        camera.teleport(camPos(c, progress));
    }

    private static Location camPos(Card c, double progress) {
        double a = shotAngle + SWEEP * progress, r = c.r() * shotScale;
        Location at = c.at().clone().add(0, shotLift, 0);
        Location pos = at.clone().add(Math.cos(a) * r, c.h() * shotScale + c.rise() * progress, Math.sin(a) * r);
        return pos.setDirection(at.toVector().subtract(pos.toVector()).add(new Vector(0, 1, 0)));
    }

    /** Espectador pegado a la camara; si sale con shift o la camara cambio de mundo, se lo vuelve a pegar. */
    private static void follow(Player p) {
        if (!watching.contains(p.getUniqueId())) return;
        int since = Bukkit.getCurrentTick() - arrived.getOrDefault(p.getUniqueId(), -1000);
        if (p.getSpectatorTarget() == camera) {
            // Tras cambiar de mundo el cliente puede seguir cargando e ignorar la camara (se quedaba pegada en el
            // Nether); el server cree que ya la sigue, asi que se le vuelve a mandar un par de veces
            if (since == 40 || since == 100) {
                detaching = true;
                p.setSpectatorTarget(null);
                detaching = false;
                p.setSpectatorTarget(camera);
            }
            return;
        }
        if (p.getWorld() != camera.getWorld() || p.getLocation().distanceSquared(camera.getLocation()) > 1024) {
            detaching = true;
            p.setSpectatorTarget(null);
            detaching = false;
            p.teleport(camera.getLocation());
            arrived.put(p.getUniqueId(), Bukkit.getCurrentTick());
        } else if (since >= 10 && camera.getTrackedBy().contains(p)) {
            // Solo cuando el cliente ya tiene la entidad: si no, ignora la orden y la camara se queda quieta
            p.setSpectatorTarget(camera);
        }
    }

    // Shift no suelta la camara
    @EventHandler
    public void onStopSpectating(PlayerStopSpectatingEntityEvent e) {
        if (!detaching && camera != null && camera.isValid() && e.getSpectatorTarget() == camera
                && watching.contains(e.getPlayer().getUniqueId())) e.setCancelled(true);
    }

    // Carga los chunks de las tomas antes de llegar (los corta el negro, pero un chunk sin generar tarda)
    private static void preload(Location l) {
        l.getWorld().getChunkAtAsync(l, true).thenAccept(ch -> {
            if (task != null && ch.addPluginChunkTicket(HMPlugin.getInstance())) tickets.add(ch);
        });
    }

    private static void showBlack(int in, int stay, int out) {
        Title black = Title.title(Component.text("").font(Key.key("hmplugin", "credits")), Component.empty(),
                times(in, stay, out));
        for (Player p : Bukkit.getOnlinePlayers()) p.showTitle(black);
    }

    private static Title.Times times(int in, int stay, int out) {
        return Title.Times.times(Duration.ofMillis(in * 50L), Duration.ofMillis(stay * 50L), Duration.ofMillis(out * 50L));
    }

    // --- Jugadores: se guarda donde y como estaban para devolverlos, tambien si se desconectan a mitad ---

    /** Solo la musica: corta cada tick los demas sonidos (la cancion va en MASTER). */
    private static void hush(Player p) {
        if (!watching.contains(p.getUniqueId())) return;
        for (SoundCategory c : SoundCategory.values()) if (c != SoundCategory.MASTER) p.stopSound(c);
    }

    private static final java.util.Map<World, Boolean> locatorBar = new java.util.HashMap<>();

    private static void enter(Player p) {
        if (!p.getPersistentDataContainer().has(returnKey)) {
            Location l = p.getLocation();
            p.getPersistentDataContainer().set(returnKey, PersistentDataType.STRING, String.join(";",
                    l.getWorld().getName(), "" + l.getX(), "" + l.getY(), "" + l.getZ(), "" + l.getYaw(), "" + l.getPitch(),
                    p.getGameMode().name()));
        }
        watching.add(p.getUniqueId());
        // Sin la barra de localizacion (puntos de los jugadores) en el centro de la pantalla
        if (locatorBar.isEmpty()) for (World w : Bukkit.getWorlds()) {
            locatorBar.put(w, Boolean.TRUE.equals(w.getGameRuleValue(org.bukkit.GameRule.LOCATOR_BAR)));
            w.setGameRule(org.bukkit.GameRule.LOCATOR_BAR, false);
        }
        p.setGameMode(GameMode.SPECTATOR);
        p.setPlayerWeather(org.bukkit.WeatherType.CLEAR); // sin lluvia ni su ruido (Death Train)
    }

    private static void restoreAll() {
        for (Player p : Bukkit.getOnlinePlayers()) restore(p);
        watching.clear();
        locatorBar.forEach((w, v) -> w.setGameRule(org.bukkit.GameRule.LOCATOR_BAR, v));
        locatorBar.clear();
        if (camera != null) camera.remove();
        camera = null;
    }

    private static void restore(Player p) {
        p.resetPlayerWeather();
        String saved = p.getPersistentDataContainer().get(returnKey, PersistentDataType.STRING);
        if (saved == null) return;
        p.getPersistentDataContainer().remove(returnKey);
        String[] s = saved.split(";");
        World w = Bukkit.getWorld(s[0]);
        Location l = w == null ? Bukkit.getWorlds().get(0).getSpawnLocation()
                : new Location(w, Double.parseDouble(s[1]), Double.parseDouble(s[2]), Double.parseDouble(s[3]),
                Float.parseFloat(s[4]), Float.parseFloat(s[5]));
        p.setGameMode(GameMode.valueOf(s[6]));
        p.teleport(l);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        // Al tick siguiente, despues de lo que haga PlayerListener al entrar
        Bukkit.getScheduler().runTask(HMPlugin.getInstance(), () -> {
            if (!p.isOnline()) return;
            if (task != null && camera != null) enter(p);
            else if (task == null) restore(p);
        });
    }

    // --- Tarjetas ---

    private static List<Card> cards() {
        YamlConfiguration stats = StatsManager.get().data();
        List<Card> cards = new ArrayList<>();
        List<OfflinePlayer> all = Participants.all();
        World over = Bukkit.getWorlds().get(0);
        cards.add(new Card(text("HM", NamedTextColor.DARK_RED, true),
                text("Día " + GameManager.getInstance().getDay() + " · " + all.size() + " participantes", NamedTextColor.GRAY, false),
                surface(over, 0, 0), 35, 25, 0, false, false));
        cards.addAll(thanks(over));
        cards.addAll(dimensions()); // antes que los caidos: order() es estable, la presentacion abre cada dimension

        // Ultima muerte sin vidas de cada uno (registro de StatsManager, por nombre)
        Map<String, Map<?, ?>> lastDeath = new HashMap<>();
        for (Map<?, ?> e : stats.getMapList("registro_muertes"))
            if (e.get("vidas_restantes") instanceof Number n && n.intValue() == 0) lastDeath.put(String.valueOf(e.get("jugador")), e);

        List<OfflinePlayer> alive = new ArrayList<>(), dead = new ArrayList<>();
        for (OfflinePlayer p : all) (Participants.lives(p) > 0 ? alive : dead).add(p);
        dead.sort(Comparator.comparing(p -> {
            Map<?, ?> e = lastDeath.get(p.getName());
            return e == null ? "~" : String.valueOf(e.get("fecha")); // sin registro, al final de los caidos
        }));
        for (OfflinePlayer p : dead) {
            Map<?, ?> e = lastDeath.get(p.getName());
            Component sub = e == null ? text("Se quedó sin vidas", NamedTextColor.GRAY, false)
                    : deathLine(e.get("dia"), e.get("mensaje") != null ? e.get("mensaje") : e.get("causa"));
            cards.add(site(head(p, NamedTextColor.WHITE), sub, deathPlace(p, e), false, false));
        }


        if (alive.size() == 1)
            cards.add(site(head(alive.get(0), NamedTextColor.GOLD), text("Campeón del HM", NamedTextColor.GOLD, true),
                    lastPlace(alive.get(0)), true, true));
        else if (alive.isEmpty())
            cards.add(new Card(text("Nadie sobrevivió", NamedTextColor.DARK_RED, true), Component.empty(),
                    over.getSpawnLocation(), 20, 12, 0, false, true));
        else for (OfflinePlayer p : alive)
            cards.add(site(head(p, NamedTextColor.GREEN), text("Sobrevivió", NamedTextColor.GREEN, false), lastPlace(p), false, true));

        int failed = 0;
        double train = 0;
        ConfigurationSection players = stats.getConfigurationSection("jugadores");
        if (players != null) for (String id : players.getKeys(false)) {
            failed += players.getInt(id + ".totems_fallados");
            train += players.getDouble(id + ".horas_death_train_causadas");
        }
        cards.add(statsCard(stats.getMapList("registro_muertes").size(), failed, Math.round(train)));
        cards.addAll(endCards());
        return cards;
    }

    /** /hm creditos prueba: lo mismo con 10 jugadores inventados (cabezas por nombre) repartidos cerca del spawn. */
    private static List<Card> testCards() {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        World over = Bukkit.getWorlds().get(0);
        World nether = env(World.Environment.NETHER), end = endWorld(), beginning = Bukkit.getWorld(BeginningManager.WORLD_NAME);
        Location spawn = over.getSpawnLocation();
        List<Card> cards = new ArrayList<>();
        cards.add(new Card(text("HM", NamedTextColor.DARK_RED, true),
                text("Día 81 · " + FAKE_NAMES.length + " participantes", NamedTextColor.GRAY, false),
                surface(over, 0, 0), 35, 25, 0, false, false));
        cards.addAll(thanks(over));
        cards.addAll(dimensions()); // antes que los caidos: order() es estable, la presentacion abre cada dimension
        int day = 2;
        for (int i = 0; i < FAKE_NAMES.length - 1; i++) {
            day += r.nextInt(2, 10);
            String name = FAKE_NAMES[i];
            Location at = nether != null && i % 4 == 3 ? netherFloor(nether, r.nextInt(-100, 100), r.nextInt(-100, 100))
                    : end != null && i == 1 ? land(end, r.nextInt(-70, 70), r.nextInt(-70, 70), surface(end, 0, 0))
                    : beginning != null && i == 4 ? land(beginning, 50 + r.nextInt(-60, 60), 50 + r.nextInt(-60, 60),
                    new Location(beginning, 50, 140, 50))
                    : surface(over, spawn.getBlockX() + r.nextInt(-250, 250), spawn.getBlockZ() + r.nextInt(-250, 250));
            cards.add(site(fakeHead(name, NamedTextColor.WHITE),
                    deathLine(Math.min(day, 80), name + " " + FAKE_DEATHS[r.nextInt(FAKE_DEATHS.length)]), at, false, false));
        }
        cards.add(site(fakeHead(FAKE_NAMES[FAKE_NAMES.length - 1], NamedTextColor.GOLD),
                text("Campeón del HM", NamedTextColor.GOLD, true), spawn, true, true));
        cards.add(statsCard(137, 12, 431));
        cards.addAll(endCards());
        return cards;
    }

    /** Nether, End, The Beginning y The Labyrinth (si existen), sin nombre (Nacho). */
    private static List<Card> dimensions() {
        List<Card> cards = new ArrayList<>();
        World nether = env(World.Environment.NETHER);
        if (nether != null) cards.add(new Card(Component.empty(), Component.empty(),
                netherFloor(nether, 0, 0), 10, 4, 0, false, false));
        World end = endWorld();
        if (end != null) cards.add(new Card(Component.empty(), Component.empty(),
                surface(end, 0, 0), 45, 30, 0, false, false));
        World beginning = Bukkit.getWorld(BeginningManager.WORLD_NAME);
        if (beginning != null) cards.add(new Card(Component.empty(),
                Component.empty(), new Location(beginning, 50, 140, 50), 25, 12, 0, false, false));
        World labyrinth = Bukkit.getWorld(LabyrinthManager.WORLD_NAME);
        if (labyrinth != null) cards.add(new Card(Component.empty(),
                Component.empty(), new Location(labyrinth, 30.5, 78, 30.5), 30, 2, 0, false, false)); // casi horizontal: se ven las murallas
        return cards;
    }

    private static Card statsCard(int deaths, int failed, long train) {
        return new Card(text(deaths + " muertes", NamedTextColor.RED, true),
                text(failed + " tótems fallados · " + train + " h de Death Train", NamedTextColor.GRAY, false),
                Bukkit.getWorlds().get(0).getSpawnLocation(), 25, 15, 0, false, true);
    }

    // Ultimas tomas: suben sobre 0 0 (las dos ultimas de la lista, order las deja al final)
    private static List<Card> endCards() {
        Location zero = surface(Bukkit.getWorlds().get(0), 0, 0);
        return List.of(new Card(text("Creado por LDemons", NamedTextColor.DARK_RED, false), Component.empty(), zero, 20, 8, 60, false, false),
                new Card(text("Infinitas gracias", NamedTextColor.GOLD, true), text("por jugar", NamedTextColor.GOLD, false), zero, 20, 68, 60, false, false));
    }

    /** Despues de HM: inspiracion, host y ayuda (siempre, tambien en la prueba). */
    private static List<Card> thanks(World over) {
        Location spawn = over.getSpawnLocation();
        int x = spawn.getBlockX(), z = spawn.getBlockZ();
        return List.of(
                // La frase arriba (titulo con letra chica) y "Permadeath" abajo (subtitulo con letra grande)
                new Card(Component.text().append(scaled("Server inspirado en la serie de ", NamedTextColor.WHITE, true))
                        .append(scaled("ElRichMC", NamedTextColor.GRAY, true)).build(),
                        scaled("Permadeath", NamedTextColor.RED, false),
                        surface(over, x, z), 25, 14, 0, false, false),
                new Card(text("Server Hosteado Por:", NamedTextColor.GREEN, false), text("palgato", NamedTextColor.GRAY, false),
                        surface(over, x + 80, z), 20, 10, 0, false, false),
                new Card(text("Con la ayuda de", NamedTextColor.GOLD, false),
                        Component.text().append(text("Pelaoordinario", NamedTextColor.GRAY, false))
                                .append(text(" y ", NamedTextColor.WHITE, false))
                                .append(text("MrSkeletoon", NamedTextColor.GRAY, false)).build(),
                        surface(over, x - 60, z + 60), 20, 10, 0, false, false));
    }

    /** Toma de un lugar: cerca y bajo si es una cueva del Overworld (si no, la camara quedaria dentro de la roca). */
    private static Card site(Component title, Component sub, Location at, boolean champion, boolean finale) {
        boolean cave = at.getWorld().getEnvironment() == World.Environment.NORMAL
                && at.getWorld().getHighestBlockYAt(at) > at.getY() + 4;
        boolean nether = at.getWorld().getEnvironment() == World.Environment.NETHER;
        return new Card(title, sub, at, cave ? 4 : nether ? 8 : 12, cave ? 1.5 : nether ? 3 : 7, 0, champion, finale);
    }

    private static Location deathPlace(OfflinePlayer p, Map<?, ?> e) {
        if (e != null) {
            World w = Bukkit.getWorld(String.valueOf(e.get("mundo")));
            String[] c = String.valueOf(e.get("coordenadas")).split(" ");
            if (w != null && c.length == 3)
                return new Location(w, Integer.parseInt(c[0]) + 0.5, Integer.parseInt(c[1]), Integer.parseInt(c[2]) + 0.5);
        }
        Location l = p.getLastDeathLocation();
        return l != null ? l : Bukkit.getWorlds().get(0).getSpawnLocation();
    }

    private static Location lastPlace(OfflinePlayer p) {
        Location l = p.getPlayer() != null ? p.getPlayer().getLocation() : p.getLocation();
        return l != null && l.getWorld() != null ? l : Bukkit.getWorlds().get(0).getSpawnLocation();
    }

    // El punto mas alto a 8 bloques: en un pozo (p. ej. cavado por el dragon) la camara quedaba dentro de la roca
    private static Location surface(World w, int x, int z) {
        int y = w.getMinHeight();
        for (int dx = -8; dx <= 8; dx += 4)
            for (int dz = -8; dz <= 8; dz += 4) y = Math.max(y, w.getHighestBlockYAt(x + dx, z + dz));
        return new Location(w, x + 0.5, y + 1, z + 0.5);
    }

    // Primer hueco con suelo bajando desde el techo del Nether
    private static Location netherFloor(World w, int x, int z) {
        for (int y = 120; y > 32; y--)
            if (w.getBlockAt(x, y, z).isEmpty() && w.getBlockAt(x, y + 1, z).isEmpty() && w.getBlockAt(x, y - 1, z).isSolid())
                return new Location(w, x + 0.5, y, z + 0.5);
        return new Location(w, x + 0.5, 64, z + 0.5);
    }

    private static World endWorld() {
        return Bukkit.getWorlds().stream().filter(w -> w.getEnvironment() == World.Environment.THE_END
                && !w.getName().equals(BeginningManager.WORLD_NAME)).findFirst().orElse(null);
    }

    // Suelo en x z, o fallback si ahi hay vacio (End y The Beginning son islas)
    private static Location land(World w, int x, int z, Location fallback) {
        return w.getHighestBlockYAt(x, z) > w.getMinHeight() + 5 ? surface(w, x, z) : fallback;
    }

    private static World env(World.Environment env) {
        return Bukkit.getWorlds().stream().filter(w -> w.getEnvironment() == env).findFirst().orElse(null);
    }

    // El titulo se ve a x4 y el subtitulo a x2: con escala de interfaz 4 en 1080p caben ~120 y ~240 px de texto
    private static final int SUB_MAX = 220;

    private static Component deathLine(Object day, Object msg) {
        String line = " · " + msg, head = "Día " + day;
        if (EventManager.width(head + line, false) > SUB_MAX) {
            while (line.length() > 4 && EventManager.width(head + line + "...", false) > SUB_MAX)
                line = line.substring(0, line.length() - 1);
            line = line.stripTrailing() + "...";
        }
        return Component.text().append(text(head, NamedTextColor.RED, false))
                .append(text(line, NamedTextColor.GRAY, false)).build();
    }

    /** Texto con la fuente del juego a la mitad (small) o al doble, de generar_pack.py; solo ASCII. */
    private static Component scaled(String s, NamedTextColor color, boolean small) {
        StringBuilder b = new StringBuilder();
        for (char c : s.toCharArray()) {
            b.append(c);
            if (c == ' ') continue;
            var sprite = org.bukkit.map.MinecraftFont.Font.getChar(c);
            int w = sprite == null ? 5 : sprite.getWidth();
            // El juego avanza int(0.5 + ancho * escala) + 1: sobra 1 (ancho impar) o 0.5 a la mitad y falta 1 al doble
            b.append(small ? (w % 2 == 1 ? '' : '') : '');
        }
        return Component.text(b.toString(), color).font(Key.key("hmplugin", small ? "credits_small" : "credits_big"));
    }

    private static Component text(String s, NamedTextColor color, boolean bold) {
        return Component.text(s, color).decoration(TextDecoration.BOLD, bold);
    }

    // Sin texturas (offline-mode) solo el nombre: el cliente busca la skin en Mojang
    private static Component head(OfflinePlayer p, NamedTextColor color) {
        Player online = p.getPlayer();
        ObjectContents head = online != null && online.getPlayerProfile().hasTextures()
                ? ObjectContents.playerHead(online) : ObjectContents.playerHead(p.getName());
        return Component.text().append(Component.object(head)).append(text(" " + p.getName(), color, false)).build();
    }

    private static Component fakeHead(String name, NamedTextColor color) {
        return Component.text().append(Component.object(ObjectContents.playerHead(name))).append(text(" " + name, color, false)).build();
    }

    // Fuegos artificiales que estallan al momento delante de la camara (los que miran estan en espectador: no les dana)
    private static void fireworks(Location at) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (int i = 0; i < 2; i++) {
            Firework fw = at.getWorld().spawn(at.clone().add(r.nextDouble(-4, 4), r.nextDouble(5, 9), r.nextDouble(-4, 4)), Firework.class);
            FireworkMeta meta = fw.getFireworkMeta();
            meta.addEffect(FireworkEffect.builder().with(i == 0 ? FireworkEffect.Type.BALL_LARGE : FireworkEffect.Type.STAR)
                    .withColor(Color.ORANGE, Color.YELLOW).withFade(Color.RED).flicker(true).build());
            fw.setFireworkMeta(meta);
            Bukkit.getScheduler().runTaskLater(HMPlugin.getInstance(), fw::detonate, 2L);
        }
    }
}
