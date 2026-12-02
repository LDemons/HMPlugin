package HM.LuckyDemon.utils;

import HM.LuckyDemon.HMPlugin;
import HM.LuckyDemon.managers.GameManager;
import HM.LuckyDemon.managers.Participants;
import HM.LuckyDemon.managers.StatsManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.object.ObjectContents;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.OfflinePlayer;
import org.bukkit.SoundCategory;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.Duration;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Creditos finales (/hm creditos): una cancion para todos y tarjetas con fundido (titulo + subtitulo) repartidas
 * en lo que dura. Las canciones son los .ogg de plugins/HMPlugin/creditos/ (con derechos: no van al jar ni a git);
 * al arrancar se arma con ellas un pack aparte que ResourcePackServer manda desde el dia 80 y al lanzar los creditos.
 */
public final class Credits {

    public static final String DEFAULT_SONG = "luna";
    private static final int COUNTDOWN = 15;  // s para que baje el pack de musica a quien no lo tenga
    private static final int FADE = 20;       // ticks de fundido de cada tarjeta

    private static final Map<String, Integer> songs = new TreeMap<>(); // nombre -> duracion en ticks
    private static byte[] pack;
    private static BukkitTask task;
    private static String playing;

    private Credits() {
    }

    /** Arma el pack de musica con los .ogg de la carpeta (nombre del archivo = nombre de la cancion). */
    public static void load(File folder) {
        songs.clear();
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
                    songs.put(name, oggTicks(ogg));
                    put(zip, "assets/hmplugin/sounds/creditos/" + name + ".ogg", ogg);
                    if (sounds.length() > 1) sounds.append(',');
                    sounds.append("\"creditos.").append(name).append("\":{\"sounds\":[{\"name\":\"hmplugin:creditos/")
                            .append(name).append("\",\"stream\":true}]}");
                }
                put(zip, "assets/hmplugin/sounds.json", sounds.append('}').toString().getBytes(StandardCharsets.UTF_8));
                put(zip, "pack.mcmeta", ("{\"pack\":{\"description\":\"HM: musica de los creditos\",\"pack_format\":46,"
                        + "\"supported_formats\":[46,999],\"min_format\":46,\"max_format\":999}}").getBytes(StandardCharsets.UTF_8));
            }
            pack = bytes.toByteArray();
            HMPlugin.getInstance().getLogger().info("Musica de los creditos: " + songs.keySet());
        } catch (Exception e) {
            songs.clear();
            HMPlugin.getInstance().getLogger().warning("No se pudo armar la musica de los creditos: " + e.getMessage());
        }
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

    public static boolean start(String song) {
        Integer ticks = songs.get(song);
        if (ticks == null) return false;
        stop();
        playing = song;
        for (Player p : Bukkit.getOnlinePlayers()) ResourcePackServer.sendCredits(p);
        List<Component[]> cards = cards();
        int slot = Math.max(FADE * 3, (ticks - FADE * 2) / cards.size());

        task = new BukkitRunnable() {
            int t = -COUNTDOWN * 20;

            @Override
            public void run() {
                if (t < 0) {
                    if (t % 20 == 0) for (Player p : Bukkit.getOnlinePlayers())
                        p.sendActionBar(MessageUtils.format("<gray>Los créditos empiezan en <white>" + (-t / 20)));
                } else if (t == 0) {
                    for (Player p : Bukkit.getOnlinePlayers()) {
                        p.stopSound(SoundCategory.MUSIC);
                        p.playSound(p, "hmplugin:creditos." + song, SoundCategory.MASTER, 1f, 1f);
                    }
                }
                int i = t - FADE;
                if (i >= 0 && i % slot == 0 && i / slot < cards.size()) {
                    Component[] c = cards.get(i / slot);
                    Title title = Title.title(c[0], c[1], Title.Times.times(Duration.ofMillis(FADE * 50L),
                            Duration.ofMillis((slot - FADE * 2) * 50L), Duration.ofMillis(FADE * 50L)));
                    for (Player p : Bukkit.getOnlinePlayers()) {
                        p.showTitle(title);
                        if (c.length > 2) firework(p);
                    }
                }
                if (++t > ticks) stop();
            }
        }.runTaskTimer(HMPlugin.getInstance(), 0L, 1L);
        return true;
    }

    public static void stop() {
        if (task == null) return;
        task.cancel();
        task = null;
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.stopSound("hmplugin:creditos." + playing, SoundCategory.MASTER);
            p.clearTitle();
        }
    }

    // [titulo, subtitulo] (+ un tercero si lleva fuegos artificiales)
    private static List<Component[]> cards() {
        YamlConfiguration stats = StatsManager.get().data();
        List<Component[]> cards = new ArrayList<>();
        List<OfflinePlayer> all = Participants.all();
        cards.add(new Component[]{text("HM", NamedTextColor.DARK_RED, true),
                text("Día " + GameManager.getInstance().getDay() + " · " + all.size() + " participantes", NamedTextColor.GRAY, false)});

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
                    : Component.text().append(text("Día " + e.get("dia"), NamedTextColor.RED, false))
                            .append(text(" · " + (e.get("mensaje") != null ? e.get("mensaje") : e.get("causa")), NamedTextColor.GRAY, false))
                            .build();
            cards.add(new Component[]{head(p, NamedTextColor.WHITE), sub});
        }

        if (alive.size() == 1)
            cards.add(new Component[]{head(alive.get(0), NamedTextColor.GOLD), text("Campeón del HM", NamedTextColor.GOLD, true), null});
        else if (alive.isEmpty())
            cards.add(new Component[]{text("Nadie sobrevivió", NamedTextColor.DARK_RED, true), Component.empty()});
        else for (OfflinePlayer p : alive)
            cards.add(new Component[]{head(p, NamedTextColor.GREEN), text("Sobrevivió", NamedTextColor.GREEN, false)});

        int failed = 0;
        double train = 0;
        ConfigurationSection players = stats.getConfigurationSection("jugadores");
        if (players != null) for (String id : players.getKeys(false)) {
            failed += players.getInt(id + ".totems_fallados");
            train += players.getDouble(id + ".horas_death_train_causadas");
        }
        cards.add(new Component[]{text(stats.getMapList("registro_muertes").size() + " muertes", NamedTextColor.RED, true),
                text(failed + " tótems fallados · " + Math.round(train) + " h de Death Train", NamedTextColor.GRAY, false)});
        cards.add(new Component[]{text("Creado por LDemons", NamedTextColor.DARK_RED, true),
                text("Gracias por jugar", NamedTextColor.GRAY, false)});
        return cards;
    }

    private static Component text(String s, NamedTextColor color, boolean bold) {
        return Component.text(s, color).decoration(TextDecoration.BOLD, bold);
    }

    // Sin texturas (offline-mode) solo el nombre: el cliente busca la skin en Mojang
    private static Component head(OfflinePlayer p, NamedTextColor color) {
        Player online = p.getPlayer();
        ObjectContents head = online != null && online.getPlayerProfile().hasTextures()
                ? ObjectContents.playerHead(online) : ObjectContents.playerHead(p.getName());
        return Component.text().append(Component.object(head)).append(text(" " + p.getName(), color, true)).build();
    }

    private static void firework(Player p) {
        // 8 arriba: la explosion de un cohete con efectos hace dano cerca
        Firework fw = p.getWorld().spawn(p.getLocation().add(0, 8, 0), Firework.class);
        FireworkMeta meta = fw.getFireworkMeta();
        meta.addEffect(FireworkEffect.builder().with(FireworkEffect.Type.BALL_LARGE)
                .withColor(Color.ORANGE, Color.YELLOW).withFade(Color.RED).flicker(true).build());
        meta.setPower(1);
        fw.setFireworkMeta(meta);
    }
}
