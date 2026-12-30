package HM.LuckyDemon.hmevent;

import HM.LuckyDemon.HMPlugin;
import HM.LuckyDemon.events.PlayerListener;
import org.bukkit.GameMode;
import HM.LuckyDemon.managers.GameManager;
import HM.LuckyDemon.managers.LivesManager;
import HM.LuckyDemon.managers.Participants;
import HM.LuckyDemon.utils.EventSlot;
import HM.LuckyDemon.utils.MessageUtils;
import com.destroystokyo.paper.event.player.PlayerJumpEvent;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.NamespacedKey;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityAirChangeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.map.MapFont;
import org.bukkit.map.MinecraftFont;
import org.bukkit.scheduler.BukkitRunnable;

import java.io.File;
import java.io.IOException;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Eventos de dificultad. Antes del dia 75 cada evento sale una sola vez, en un dia al azar de su rango (como mucho
 * uno por dia; si hay menos eventos que dias, hay dias sin evento) y cuando esten conectados la mayor cantidad de
 * jugadores. Desde el 75 se repiten y se juntan: 2 tandas por dia de 1-2 faciles + 1 mediano y a veces 1 dificil.
 * Quien estaba conectado al girar la tragamonedas y se va durante el evento pierde una vida si no vuelve en 2 min.
 * Estado en plugins/HMPlugin/events.yml.
 */
public final class EventManager implements Listener {

    private static final int REPEAT_DAY = 75;
    private static final int TANDAS_75 = 2;
    private static final int MIN_PLAYERS = 5;               // conectados con vidas, a cualquier hora, con 10 o mas vivos (Nacho)
    // Con menos de 10 vivos el minimo baja (indice = vivos): 9 -> 4, 5 -> 3 (Nacho); nunca 1 si quedan 2 o mas
    private static final int[] MIN_BY_ALIVE = {1, 1, 2, 2, 2, 3, 3, 3, 4, 4};
    private static final long TANDA_GAP_MS = 2 * 3600_000L; // desde el 75, entre una tanda y otra
    private static final long LEAVE_MS = 120_000;           // desconectado durante un evento: castigo de corazones
    private static final int LEAVE_HEARTS = 4;              // corazones perdidos por abandonar (Nacho; antes una vida)
    private static final long LEAVE_PENALTY_MS = 2 * EventPenalty.HOUR; // contados desde que vuelve a entrar
    private static final int HARD_EVERY = 10;               // desde el 75, 1 de cada 10 tandas lleva un dificil
    private static final int REMINDER_AFTER = 10;           // s: desde ahi sale arriba a la izquierda que hace el evento
    private static final int REMINDER_MIN = 60;             // solo en los eventos que duran mas que esto (o sin fin)
    private static final int FADE_TICKS = 20;
    private static final int WRAP = 190;                    // ancho maximo de una linea del recordatorio
    private static final Key BACK = Key.key("hmplugin", "back");
    private static final Key REMINDER = Key.key("hmplugin", "reminder");

    private static EventManager instance;
    static final NamespacedKey EVENT_CREEPER = new NamespacedKey(HMPlugin.getInstance(), "event_creeper");

    private final File file;
    private final Map<String, HMEvent> events = new LinkedHashMap<>();
    private final Map<String, Active> active = new LinkedHashMap<>();
    private final List<String> used = new ArrayList<>();
    private final Set<UUID> participants = new HashSet<>();
    private final Map<UUID, Long> left = new HashMap<>();
    private final Set<UUID> abandoned = new HashSet<>(); // castigo pendiente hasta que vuelvan a entrar (events.yml)
    private int planDay, tandas;
    private long lastFire;
    private boolean launching;
    private int launchId; // sube al cancelar: la tragamonedas en curso ya no lanza su evento
    // Recordatorio: barra blanca (transparente en el pack) cuyo texto mueve a la esquina el shader text.vsh del pack
    private final BossBar reminder = BossBar.bossBar(Component.empty(), 0f, BossBar.Color.WHITE, BossBar.Overlay.PROGRESS);
    private boolean reminderShown, reminderDirty;

    private static final class Active {
        final HMEvent ev;
        final BossBar bar;
        int elapsed;
        int fade = -1; // ticks de fade del recordatorio; -1 = todavia no sale
        String desc; // descripcion que muestra el recordatorio (cambia en las segundas partes)

        Active(HMEvent ev, int elapsed) {
            this.ev = ev;
            this.elapsed = elapsed;
            this.bar = BossBar.bossBar(MessageUtils.format("<red>" + ev.label(elapsed)), 1f, BossBar.Color.RED,
                    BossBar.Overlay.PROGRESS);
        }
    }

    public EventManager(HMPlugin plugin) {
        instance = this;
        file = new File(plugin.getDataFolder(), "events.yml");
        EasyEvents.all().forEach(e -> events.put(e.id, e));
        MediumEvents.all().forEach(e -> events.put(e.id, e));
        HardEvents.all().forEach(e -> events.put(e.id, e));
        PlayerEvents.all().forEach(e -> events.put(e.id, e));
        // Los eventos con listeners propios (Ragdoll, Simon dice...) miran isActive en cada handler
        events.values().forEach(e -> {
            if (e instanceof Listener l) Bukkit.getPluginManager().registerEvents(l, plugin);
        });
        load();
        new BukkitRunnable() {
            int t;

            @Override
            public void run() {
                for (Active a : List.copyOf(active.values())) a.ev.tick();
                updateReminder();
                if (++t % 20 == 0) second();
                if (t % 1200 == 0) {
                    minute();
                    save();
                }
            }
        }.runTaskTimer(plugin, 1L, 1L);
    }

    public static EventManager get() {
        return instance;
    }

    public static boolean isActive(String id) {
        return instance != null && instance.active.containsKey(id);
    }

    /** Fast Forward: cuantos segundos avanzan los temporizadores por segundo. */
    public static int timerSpeed() {
        return isActive("fastforward") ? 10 : 1;
    }

    /** Dimensiones toxicas, in extrema res y el de Pelaoordinario: The Beginning abierto aunque haya Death Train. */
    public static boolean opensBeginning() {
        return isActive("toxico") || isActive("extrema") || isActive("pelaoordinario");
    }

    // ---------------- Sorteo ----------------

    private void minute() {
        int day = GameManager.getInstance().getDay();
        if (planDay != day) {
            planDay = day;
            tandas = day >= REPEAT_DAY ? TANDAS_75
                    : ThreadLocalRandom.current().nextDouble() < eligible(day).stream().mapToDouble(e -> weight(e, day)).sum() ? 1 : 0;
            save();
        }
        if (tandas <= 0 || launching || EventSlot.isSpinning() || HM.LuckyDemon.utils.Credits.running() || System.currentTimeMillis() - lastFire < TANDA_GAP_MS)
            return;
        // Antes del 75 no se juntan: espera a que acabe el que dura (la Luna asesina no cuenta, puede durar dias)
        if (day < REPEAT_DAY && timedActive()) return;

        // La mayor cantidad de jugadores: antes de las 12:00 todos los que tienen vidas; de 12:00 a 20:00 un numero
        // al azar (fijo en el dia) entre mas de la mitad y todos (Nacho); desde las 20:00 la mitad y desde las 23:00 el minimo
        List<OfflinePlayer> aliveList = Participants.alive();
        long online = aliveList.stream().filter(OfflinePlayer::isOnline).count();
        long alive = aliveList.size();
        int hour = LocalTime.now().getHour();
        int min = alive < MIN_BY_ALIVE.length ? MIN_BY_ALIVE[(int) alive] : MIN_PLAYERS;
        long half = (alive + 1) / 2;
        long afternoon = Math.min(alive, half + 1 + (long) (new java.util.Random(day).nextDouble() * (alive - half)));
        long needed = Math.max(min, hour < 12 ? alive : hour < 20 ? afternoon : hour < 23 ? half : 0);
        if (online < needed || ThreadLocalRandom.current().nextInt(10) != 0) return;

        tandas--;
        fireNatural(day);
    }

    /** Sortea y lanza como el sorteo natural: segun el dia, marcado como salido. Devuelve false si no habia ninguno. */
    private boolean fireNatural(int day) {
        List<HMEvent> list = day >= REPEAT_DAY ? combo() : pickWeighted(day).map(List::of).orElse(List.of());
        if (list.isEmpty()) return false;
        lastFire = System.currentTimeMillis();
        // Desde el 75 se repiten: ahi solo sirve para /hm evento lista
        list.stream().filter(e -> !used.contains(e.id)).forEach(e -> used.add(e.id));
        save();
        launch(list);
        return true;
    }

    /**
     * /hm evento forzar [id]: como uno natural (al azar segun el dia, sale de la lista) y gasta la tanda del dia si
     * quedaba. Con id lanza ese aunque no toque ese dia o ya haya salido.
     */
    public String launchForced(String id) {
        if (launching || EventSlot.isSpinning()) return "Ya hay un evento de dificultad girando.";
        int day = GameManager.getInstance().getDay();
        if (id != null) {
            String error = launchManual(id);
            if (error != null) return error;
            if (!used.contains(id.toLowerCase())) used.add(id.toLowerCase());
            lastFire = System.currentTimeMillis();
        } else if (!fireNatural(day)) return "No queda ningún evento para el día " + day + ".";
        tandas = Math.max(0, tandas - 1);
        save();
        return null;
    }

    private List<HMEvent> eligible(int day) {
        return events.values().stream().filter(e -> e.minDay <= day && day <= e.maxDay && !used.contains(e.id) && e.available()).toList();
    }

    // Los que estan por acabar su rango pesan mas: el ultimo dia de su rango sale seguro
    private static double weight(HMEvent e, int day) {
        return 1.0 / (Math.min(e.maxDay, REPEAT_DAY - 1) - day + 1);
    }

    private Optional<HMEvent> pickWeighted(int day) {
        List<HMEvent> list = eligible(day);
        double r = ThreadLocalRandom.current().nextDouble() * list.stream().mapToDouble(e -> weight(e, day)).sum();
        for (HMEvent e : list) {
            r -= weight(e, day);
            if (r < 0) return Optional.of(e);
        }
        return list.isEmpty() ? Optional.empty() : Optional.of(list.getLast());
    }

    // Desde el 75: los faciles son los que mejor se juntan
    private List<HMEvent> combo() {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        List<HMEvent> list = new ArrayList<>();
        pick(HMEvent.EASY, list);
        if (r.nextBoolean()) pick(HMEvent.EASY, list);
        pick(HMEvent.MEDIUM, list);
        if (r.nextInt(HARD_EVERY) == 0) pick(HMEvent.HARD, list);
        return list;
    }

    private void pick(int tier, List<HMEvent> list) {
        List<HMEvent> options = events.values().stream()
                .filter(e -> e.tier == tier && !active.containsKey(e.id) && !list.contains(e) && e.available()).toList();
        if (!options.isEmpty()) list.add(options.get(ThreadLocalRandom.current().nextInt(options.size())));
    }

    // Una tragamonedas por evento, una detras de otra; cada evento empieza al cerrarse la suya
    private void launch(List<HMEvent> list) {
        launching = true;
        EasyEvents.players().forEach(p -> participants.add(p.getUniqueId()));
        spinFrom(list, 0);
    }

    private void spinFrom(List<HMEvent> list, int i) {
        HMEvent ev = list.get(i);
        int id = launchId;
        boolean ok = EventSlot.spin(ev.owner(), ev.name, ev.description, () -> {
            if (id != launchId) return; // parado con /hm evento parar mientras giraba
            start(ev, 0);
            if (i + 1 < list.size()) spinFrom(list, i + 1);
            else launching = false;
        });
        if (!ok) launching = false;
    }

    // ---------------- Eventos activos ----------------

    private void start(HMEvent ev, int elapsed) {
        Active old = active.remove(ev.id);
        if (old != null) Bukkit.getServer().hideBossBar(old.bar);
        reminderDirty = true;
        Active a = new Active(ev, elapsed);
        active.put(ev.id, a);
        if (elapsed == 0) {
            List<Player> playing = EasyEvents.players().toList();
            playing.forEach(HM.LuckyDemon.managers.StatsManager.get()::eventStarted);
            HM.LuckyDemon.managers.StatsManager.get().eventStart(ev.id, ev.name, ev.owner(),
                    HM.LuckyDemon.managers.GameManager.getInstance().getDay(), playing.stream().map(Player::getName).toList());
        }
        if (ev.bar()) Bukkit.getServer().showBossBar(a.bar);
        save();
    }

    private void stop(Active a) {
        HM.LuckyDemon.managers.StatsManager.get().eventEnd(a.ev.id, "parado"); // no hace nada si second() ya lo cerro
        a.ev.end();
        Bukkit.getServer().hideBossBar(a.bar);
        active.remove(a.ev.id);
        reminderDirty = true;
        Bukkit.getServer().sendActionBar(MessageUtils.format("<gray>Terminó el evento <red>" + a.ev.name));
        save();
    }

    private void second() {
        for (Active a : List.copyOf(active.values())) {
            a.elapsed++;
            a.ev.second(a.elapsed);
            if ((a.ev.seconds > 0 && a.elapsed >= a.ev.seconds) || a.ev.done()) {
                HM.LuckyDemon.managers.StatsManager.get().eventEnd(a.ev.id,
                        a.ev.seconds > 0 && a.elapsed >= a.ev.seconds ? "tiempo" : "completado");
                a.ev.finish();
                EasyEvents.players().filter(p -> !diedInEvent.contains(p.getUniqueId()))
                        .forEach(HM.LuckyDemon.events.AchievementListener::eventSurvived);
                stop(a);
                continue;
            }
            if (a.fade < 0 && a.elapsed >= REMINDER_AFTER && (a.ev.seconds == 0 || a.ev.seconds > REMINDER_MIN))
                a.fade = 0;
            a.bar.name(MessageUtils.format("<red>" + a.ev.label(a.elapsed)));
            if (a.ev.seconds > 0) a.bar.progress(Math.max(0f, Math.min(1f, a.ev.progress(a.elapsed))));
        }

        // Corazones de las penalizaciones: se devuelven solos al vencer
        Bukkit.getOnlinePlayers().stream().filter(EventPenalty::has).forEach(PlayerListener::updateHealth);

        long now = System.currentTimeMillis();
        left.entrySet().removeIf(entry -> {
            if (now - entry.getValue() < LEAVE_MS) return false;
            OfflinePlayer p = Bukkit.getOfflinePlayer(entry.getKey());
            if (LivesManager.getInstance().getLives(p) > 0) {
                abandoned.add(entry.getKey());
                save();
                Bukkit.broadcast(MessageUtils.format("<dark_red>" + p.getName()
                        + " <red>abandonó un evento de dificultad: perderá " + LEAVE_HEARTS + " corazones por 2 horas al volver."));
            }
            participants.remove(entry.getKey());
            return true;
        });
        if (!launching && !timedActive()) {
            participants.clear();
            left.clear(); // ya acabo: quien no volvio a tiempo no abandono nada
            diedInEvent.clear();
            PlayerListener.releaseEventDead();
        }
    }

    // Quien muere durante un evento no recibe sus castigos (morir ya es castigo); se limpia al no quedar eventos con tiempo
    private static final Set<UUID> diedInEvent = new HashSet<>();

    public static boolean diedDuringEvent(UUID id) {
        return diedInEvent.contains(id);
    }

    /** Mientras gira la tragamonedas o dura un evento con tiempo, los que mueren esperan en espectador. */
    public static boolean holdsDead() {
        return instance != null && (instance.launching || instance.timedActive());
    }

    // Los eventos sin fin fijo (Luna asesina) no atan a nadie al server
    private boolean timedActive() {
        return active.values().stream().anyMatch(a -> a.ev.seconds > 0);
    }

    // ---------------- Recordatorio ----------------

    /**
     * Arriba a la izquierda, el nombre y la descripcion de cada evento que lleva 1 min, con fade in. Cada linea va
     * con el color (253, linea + 32 si es titulo, opacidad) y vuelve a su inicio con espacios negativos (fuente
     * hmplugin:back), asi el texto mide 0 y el shader sabe donde empieza. Sin el pack se ve arriba en el centro.
     */
    private void updateReminder() {
        boolean changed = reminderDirty;
        for (Active a : active.values()) {
            String d = a.ev.description(a.elapsed);
            if (!d.equals(a.desc)) {
                a.desc = d;
                changed = true;
            }
            if (a.fade >= 0 && a.fade < FADE_TICKS) {
                a.fade++;
                changed = true;
            }
        }
        if (!changed) return;
        reminderDirty = false;

        Component text = Component.empty();
        int line = 0;
        for (Active a : active.values()) {
            if (a.fade < 0) continue;
            if (line > 0) line++; // linea en blanco entre eventos
            int alpha = 255 * a.fade / FADE_TICKS;
            List<String> lines = new ArrayList<>(List.of(a.ev.name));
            lines.addAll(wrap(a.desc));
            int box = width(a.ev.name, true);
            for (String l : lines.subList(1, lines.size())) box = Math.max(box, width(l, false));
            int blocks = (box + 4 + 8) / 9; // fondo de bloques de 9 con 2 de margen a cada lado
            for (int i = 0; i < lines.size(); i++) {
                text = text.append(reminderLine(lines.get(i), line++, i == 0, i == lines.size() - 1, alpha, blocks));
            }
        }
        if (line == 0) {
            if (reminderShown) Bukkit.getServer().hideBossBar(reminder);
            reminderShown = false;
            return;
        }
        reminder.name(text.shadowColor(ShadowColor.none()));
        if (!reminderShown) Bukkit.getServer().showBossBar(reminder);
        reminderShown = true;
    }

    /**
     * Una linea del recordatorio: fondo negro (y la linea roja de arriba en la primera y la de abajo en la ultima),
     * vuelta al inicio, 2 de margen, el texto y vuelta al inicio otra vez: la linea entera mide 0.
     */
    private static Component reminderLine(String s, int line, boolean first, boolean last, int alpha, int blocks) {
        int l = Math.min(line, 31);
        Component c = Component.empty()
                .append(glyphs('', blocks, l | 64, alpha)).append(back(blocks * 9));
        if (first) c = c.append(glyphs('', blocks, l | 96, alpha)).append(back(blocks * 9));
        if (last) c = c.append(glyphs('', blocks, l | 96, alpha)).append(back(blocks * 9));
        return c.append(Component.text("").font(REMINDER))
                .append(Component.text(s, TextColor.color(253, l | (first ? 32 : 0), alpha))
                        .decoration(TextDecoration.BOLD, first))
                .append(back(width(s, first) + 2));
    }

    // n bloques de 9 pegados (cada glyph avanza 10: -1 despues de cada uno)
    private static Component glyphs(char glyph, int n, int g, int alpha) {
        return Component.text((glyph + "").repeat(n), TextColor.color(253, g, alpha)).font(REMINDER);
    }

    private static Component back(int w) {
        StringBuilder sb = new StringBuilder();
        for (; w > 511; w -= 256) sb.append('');
        for (int i = 0; i < 9; i++) if ((w >> i & 1) != 0) sb.append((char) (0xE400 + i));
        return Component.text(sb.toString()).font(BACK);
    }

    // Avance real (con el +1) de las letras que la fuente de los mapas mide distinto que el juego (comparado con
    // ascii.png y accented.png de 26.3): las tildes median 3 de mas y el recordatorio se corria a la izquierda
    private static final Map<Character, Integer> REAL_WIDTH = Map.ofEntries(
            Map.entry('"', 4), Map.entry('\'', 2), Map.entry('(', 4), Map.entry(')', 4), Map.entry('*', 4),
            Map.entry('`', 3), Map.entry('{', 4), Map.entry('}', 4), Map.entry('·', 2),
            Map.entry('Á', 6), Map.entry('É', 6), Map.entry('Í', 4), Map.entry('Ó', 6), Map.entry('Ú', 6),
            Map.entry('Ñ', 6), Map.entry('á', 6), Map.entry('é', 6), Map.entry('í', 3), Map.entry('ó', 6),
            Map.entry('ú', 6), Map.entry('ñ', 6), Map.entry('ü', 6));

    // Ancho en la fuente del juego (MinecraftFont es la de los mapas, casi los mismos anchos); negrita +1 por letra
    public static int width(String s, boolean bold) {
        int w = 0;
        for (char c : s.toCharArray()) {
            Integer real = REAL_WIDTH.get(c);
            if (real != null) { w += real + (bold ? 1 : 0); continue; }
            MapFont.CharacterSprite sprite = MinecraftFont.Font.getChar(c);
            w += (sprite == null ? 5 : sprite.getWidth()) + 1 + (bold ? 1 : 0);
        }
        return w;
    }

    private static List<String> wrap(String text) {
        List<String> lines = new ArrayList<>();
        String cur = "";
        for (String word : text.split(" ")) {
            String next = cur.isEmpty() ? word : cur + " " + word;
            if (!cur.isEmpty() && width(next, false) > WRAP) {
                lines.add(cur);
                next = word;
            }
            cur = next;
        }
        if (!cur.isEmpty()) lines.add(cur);
        return lines;
    }

    // ---------------- Comando ----------------

    /** /hm evento [id]: lanza ese evento o uno al azar, sin mirar el dia ni marcarlo como salido. */
    public String launchManual(String id) {
        if (launching || EventSlot.isSpinning()) return "Ya hay un evento de dificultad girando.";
        HMEvent ev;
        if (id == null) {
            List<HMEvent> options = events.values().stream().filter(e -> !active.containsKey(e.id) && e.available()).toList();
            if (options.isEmpty()) return "Todos los eventos ya están activos.";
            ev = options.get(ThreadLocalRandom.current().nextInt(options.size()));
        } else {
            ev = events.get(id.toLowerCase());
            if (ev == null) return "Eventos: " + String.join(", ", events.keySet());
        }
        launch(List.of(ev));
        return null;
    }

    public void stopAll() {
        List.copyOf(active.values()).forEach(this::stop);
    }

    /** /hm evento parar: acaba los activos y la tragamonedas que este girando no empieza nada. */
    public void cancelAll() {
        launchId++;
        launching = false;
        stopAll();
    }

    /** /hm evento lista: todos por dificultad; tachados los que ya salieron (los lanzados a mano con su id no cuentan). */
    public void sendList(org.bukkit.command.CommandSender to) {
        MessageUtils.send(to, "<gold><bold>Eventos de dificultad</bold> <gray>(ya salieron " + events.keySet().stream()
                .filter(used::contains).count() + " de " + events.size() + ")");
        String[] titles = {"<green>Fáciles", "<yellow>Medianos", "<red>Difíciles"};
        for (int tier = HMEvent.EASY; tier <= HMEvent.HARD; tier++) {
            int t = tier;
            MessageUtils.send(to, titles[tier] + ": " + events.values().stream().filter(e -> e.tier == t)
                    .map(e -> "<hover:show_text:'<gray>" + e.id + " (días " + e.minDay + " a " + e.maxDay + ")'>"
                            + (used.contains(e.id) ? "<dark_gray><st>" + e.name + "</st></dark_gray>" : "<white>" + e.name + "</white>")
                            + "</hover>")
                    .collect(java.util.stream.Collectors.joining("<gray>, </gray>")));
        }
    }

    public Set<String> ids() {
        return events.keySet();
    }

    // ---------------- Listeners ----------------

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        left.remove(e.getPlayer().getUniqueId());
        if (abandoned.remove(e.getPlayer().getUniqueId())) {
            save();
            HM.LuckyDemon.managers.StatsManager.get().eventAbandoned(e.getPlayer());
            EventPenalty.add(e.getPlayer(), LEAVE_HEARTS, System.currentTimeMillis() + LEAVE_PENALTY_MS,
                    "Abandonaste un evento de dificultad: pierdes " + LEAVE_HEARTS + " corazones por 2 horas.");
        }
        active.values().stream().filter(a -> a.ev.bar()).forEach(a -> e.getPlayer().showBossBar(a.bar));
        if (reminderShown) e.getPlayer().showBossBar(reminder);
    }

    // ignoreCancelled: la vida celestial cancela la muerte y esa no cuenta
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeath(PlayerDeathEvent e) {
        // La Luna asesina (sin fin) solo cuenta si mata ella: las demas muertes de esos dias no son del evento
        Map<String, String> names = new LinkedHashMap<>();
        active.values().stream().filter(a -> a.ev.seconds > 0 || e.getPlayer() == EasyEvents.moonVictim)
                .forEach(a -> names.put(a.ev.id, a.ev.name));
        if (launching || !names.isEmpty()) {
            diedInEvent.add(e.getPlayer().getUniqueId());
            HM.LuckyDemon.events.AchievementListener.diedInEvent(e.getPlayer());
            // si aun gira la tragamonedas no hay evento activo: cuenta como "Tragamonedas"
            if (names.isEmpty()) names.put("tragamonedas", "Tragamonedas");
            HM.LuckyDemon.managers.StatsManager.get().eventDeath(e.getPlayer(), names);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        // Los muertos que esperan en espectador no pierden vida por irse
        if (participants.contains(id) && e.getPlayer().getGameMode() != GameMode.SPECTATOR
                && (launching || timedActive())) left.put(id, System.currentTimeMillis());
    }

    // Creepers de 1 de vida de los eventos: mueren de un golpe aunque tengan Resistencia (Death Train, dias 40+)
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEventCreeperHit(EntityDamageByEntityEvent e) {
        if (!e.getEntity().getPersistentDataContainer().has(EVENT_CREEPER)) return;
        Entity d = e.getDamager();
        if (d instanceof Player || d instanceof Projectile pr && pr.getShooter() instanceof Player) e.setDamage(1000);
    }

    /** Saltar duele: medio corazon por salto. */
    @EventHandler(ignoreCancelled = true)
    public void onJump(PlayerJumpEvent e) {
        if (isActive("salto") && EasyEvents.players().anyMatch(p -> p == e.getPlayer()))
            EasyEvents.hurt(e.getPlayer(), 1, DamageType.GENERIC);
    }

    /** Branquias: fuera del agua manda el aire del evento (pisa la recarga del juego y el aire rapido del 50/60). */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onAirChange(EntityAirChangeEvent e) {
        Entity en = e.getEntity();
        Integer air = EasyEvents.gillAir.get(en.getUniqueId());
        if (air != null && isActive("branquias") && en instanceof Player p && !p.isUnderWater()) e.setAmount(air);
        Integer asthma = PlayerEvents.asthmaAir.get(en.getUniqueId());
        if (asthma != null && isActive("eledimins") && en instanceof Player p && !p.isUnderWater()) e.setAmount(asthma);
    }

    // ---------------- Guardado ----------------

    private void load() {
        YamlConfiguration y = HM.LuckyDemon.utils.SafeYaml.load(file);
        used.addAll(y.getStringList("used"));
        planDay = y.getInt("plan_day");
        tandas = y.getInt("tandas");
        lastFire = y.getLong("last_fire");
        y.getStringList("abandoned").forEach(id -> abandoned.add(UUID.fromString(id)));
        ConfigurationSection sec = y.getConfigurationSection("active");
        if (sec != null) for (String id : sec.getKeys(false)) {
            HMEvent ev = events.get(id);
            if (ev != null) start(ev, sec.getInt(id));
        }
    }

    public void save() {
        YamlConfiguration y = new YamlConfiguration();
        y.set("used", used);
        y.set("plan_day", planDay);
        y.set("tandas", tandas);
        y.set("last_fire", lastFire);
        y.set("abandoned", abandoned.stream().map(UUID::toString).toList());
        active.values().forEach(a -> y.set("active." + a.ev.id, a.elapsed));
        try {
            HM.LuckyDemon.utils.SafeYaml.save(y, file);
        } catch (IOException ex) {
            HMPlugin.getInstance().getLogger().warning("No se pudo guardar events.yml: " + ex.getMessage());
        }
    }
}
