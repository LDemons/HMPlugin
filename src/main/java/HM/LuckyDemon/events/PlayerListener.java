package HM.LuckyDemon.events;

import HM.LuckyDemon.HMPlugin;
import HM.LuckyDemon.utils.MessageUtils;
import HM.LuckyDemon.utils.WebhookUtils;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.block.Skull;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

import HM.LuckyDemon.managers.GameManager;
import HM.LuckyDemon.managers.ScoreboardManager;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerBedEnterEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

public class PlayerListener implements Listener {

    // Set para rastrear jugadores que ya vieron el mensaje de PvP
    private final Set<UUID> pvpMessageShown = new HashSet<>();
    // Día 30: tope de Blazes / Guardianes cerca para los que salen de murciélagos y calamares
    private static final int MAX_TRANSFORMED = 4;
    private static final double TRANSFORM_RADIUS = 64;
    // Día 10+: tope de magma cubes naturales alrededor del jugador más cercano (con el tope de mobs doble los Basalt
    // Deltas se llenaban); desde el 40 vale también para los Ender Creepers del Nether. Se cuenta en todo el radio
    // donde nacen mobs (128): contando alrededor del spawn, cada zona de 32 bloques tenía sus 8
    private static final int MAX_MAGMA_CUBES = 8;
    private static final int MAX_SULFUR_CUBES = 12;
    private static final double MAGMA_CUBE_RADIUS = 128;
    private final java.util.Random random = new java.util.Random();

    // Marca en el jugador: murio con vidas y todavia no volvio a supervivencia
    private static NamespacedKey pendingRevive() {
        return new NamespacedKey(HMPlugin.getInstance(), "pending_revive");
    }

    public static final String NO_LIVES_KICK = "<red><bold>TE QUEDASTE SIN VIDAS<br><br><yellow>Has perdido todas tus vidas.<br><gray>Contacta a un administrador para volver.";

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        e.joinMessage(MessageUtils.format("<gray>[<green>+<gray>] <yellow>" + p.getName()));
        updateHealth(p);
        HM.LuckyDemon.items.HMItems.updateTextures(p.getInventory());
        HM.LuckyDemon.items.HMItems.updateTextures(p.getEnderChest());
        if (GameManager.getInstance().getDay() == 1 && !p.isOp()) HM.LuckyDemon.managers.Participants.add(p);
        if (p.isOp()) HM.LuckyDemon.managers.Participants.checkEnd();
        int lost = HMPlugin.getInstance().getConfig().getInt(INACTIVITY_LOST + p.getUniqueId());
        if (lost > 0) {
            HMPlugin.getInstance().getConfig().set(INACTIVITY_LOST + p.getUniqueId(), null);
            HMPlugin.getInstance().saveConfig();
            Bukkit.broadcast(MessageUtils.format("<red>" + p.getName() + " perdió " + lost
                    + (lost == 1 ? " vida" : " vidas") + " por no jugar " + (lost * 7) + " días seguidos."));
            p.playSound(p.getLocation(), Sound.ENTITY_ELDER_GUARDIAN_CURSE, 1f, 0.8f);
        }
        // Si se desconecto durante los 5 s de espectador tras morir, el paso a supervivencia nunca se aplico
        backToGame(p);
        WebhookUtils.sendPlayerEvent("player_join", p);
    }

    /** config.yml: "pendiente" (ya tiene la vida, falta que vuelva) o "usada". Una sola vez por jugador. */
    public static final String LAST_CHANCE = "last_chance.";

    private static boolean lastChancePending(Player p) {
        return "pendiente".equals(HMPlugin.getInstance().getConfig().getString(LAST_CHANCE + p.getUniqueId()));
    }

    /** Última Oportunidad: vuelve con 1 vida, al momento si está conectado o la próxima vez que entre. */
    public static void giveLastChance(OfflinePlayer p) {
        var config = HMPlugin.getInstance().getConfig();
        config.set(LAST_CHANCE + p.getUniqueId(), "pendiente");
        // El tiempo que estuvo sin poder entrar no cuenta como inactividad (le quitaría la vida al volver)
        config.set("inactivity_checked." + p.getUniqueId(), System.currentTimeMillis());
        HM.LuckyDemon.managers.LivesManager.getInstance().setLives(p, 1); // guarda config.yml
        if (p.getPlayer() != null) backToGame(p.getPlayer());
    }

    private static boolean waitsRevive(Player p) {
        return (p.getPersistentDataContainer().has(pendingRevive()) || lastChancePending(p))
                && HM.LuckyDemon.managers.LivesManager.getInstance().getLives(p) > 0;
    }

    private static void backToGame(Player p) {
        if (waitsRevive(p)) {
            if (HM.LuckyDemon.hmevent.EventManager.holdsDead()) {
                heldByEvent.putIfAbsent(p.getUniqueId(), Bukkit.getWorlds().get(0).getSpawnLocation());
                p.setGameMode(GameMode.SPECTATOR);
                MessageUtils.send(p, "<red>Hay un evento de dificultad en curso: volverás al juego cuando termine.");
            } else revive(p);
        }
    }

    // Muertos durante un evento de dificultad: esperan en espectador hasta que acabe, asi el mismo evento no mata
    // varias veces a la misma persona. Se guarda donde reaparecieron (si no, volverian donde volaron en espectador).
    private static final java.util.Map<UUID, Location> heldByEvent = new java.util.HashMap<>();

    /** EventManager lo llama cada segundo cuando ya no hay evento: devuelve al juego a los que esperaban. */
    public static void releaseEventDead() {
        if (heldByEvent.isEmpty()) return;
        for (UUID id : List.copyOf(heldByEvent.keySet())) {
            Player p = Bukkit.getPlayer(id);
            if (p == null) continue; // al entrar, onJoin
            if (waitsRevive(p)) revive(p);
            else heldByEvent.remove(id);
        }
    }

    private static void revive(Player player) {
        HM.LuckyDemon.managers.LivesManager lm = HM.LuckyDemon.managers.LivesManager.getInstance();
        int lives = lm.getLives(player);
        player.getPersistentDataContainer().remove(pendingRevive());
        Location back = heldByEvent.remove(player.getUniqueId());
        boolean lastChance = lastChancePending(player);
        if (lastChance) { // quedó volando en espectador: vuelve a su cama o al spawn
            HMPlugin.getInstance().getConfig().set(LAST_CHANCE + player.getUniqueId(), "usada");
            HMPlugin.getInstance().saveConfig();
            back = player.getRespawnLocation();
            if (back == null) back = Bukkit.getWorlds().get(0).getSpawnLocation();
        }
        if (back != null) player.teleport(back);
        player.setGameMode(GameMode.SURVIVAL);
        // Vida maxima real (el dia 40 son 12, con 20 fijo saltaba excepcion y no salia la animacion)
        player.setHealth(player.getAttribute(Attribute.MAX_HEALTH).getValue());
        player.setFoodLevel(20);
        player.setSaturation(20.0f);
        if (lastChance) {
            MessageUtils.send(player, "<aqua>¡Te dieron una última oportunidad! <gray>Te queda <yellow>1 vida<gray>: no habrá otra.");
            return;
        }
        HM.LuckyDemon.utils.HeartAnimation.play(player, lives, lm.getMaxLives());
        MessageUtils.send(player, "<green>¡Has regresado al juego! <gray>Te quedan <yellow>" + lives + " vidas<gray>.");
    }

    // Inactividad: 1 vida menos por cada 7 dias seguidos sin entrar (se avisa en onJoin)
    private static final long INACTIVE_MS = 7L * 24 * 60 * 60 * 1000;
    private static final String INACTIVITY_LOST = "inactivity_lost."; // config.yml: vidas perdidas que faltan por anunciar

    /** Vidas que se le cobrarian por inactividad al entrar (0 si esta conectado o nunca entro). */
    public static int inactivityPending(OfflinePlayer p) {
        // El regalito no tiene vidas: si vuelve a ser jugador, sigue con las que tenia
        if (p.isOnline() || !p.hasPlayedBefore() || HM.LuckyDemon.managers.ScoreboardManager.isGuest(p)) return 0;
        return (int) ((System.currentTimeMillis() - inactiveSince(p)) / INACTIVE_MS);
    }

    // La ultima salida, el inicio del HM o hasta donde ya se cobro (si no, tras /hm resetlives se castigaria otra vez)
    private static long inactiveSince(OfflinePlayer p) {
        long checked = HMPlugin.getInstance().getConfig().getLong("inactivity_checked." + p.getUniqueId(), 0);
        return Math.max(p.getLastSeen(), Math.max(editionStart(), checked));
    }

    private static long editionStart() {
        return GameManager.getInstance().getStartDate().atStartOfDay(java.time.ZoneId.systemDefault())
                .toInstant().toEpochMilli();
    }

    /** Tarea cada 10 min: la vida se cobra (y se avisa a Discord) al cumplirse el plazo, sin esperar a que entre. */
    public static void checkInactivity() {
        for (OfflinePlayer p : HM.LuckyDemon.managers.Participants.all()) chargeInactivity(p, p.getName());
    }

    // Solo en el hilo principal: config y tab no son seguros fuera
    private static void chargeInactivity(OfflinePlayer p, String name) {
        int weeks = inactivityPending(p);
        if (weeks <= 0) return;
        var config = HMPlugin.getInstance().getConfig();
        var lives = HM.LuckyDemon.managers.LivesManager.getInstance();
        int before = lives.getLives(p);
        int left = Math.max(0, before - weeks);
        // Hasta la ultima semana cobrada y no hasta ahora: asi no se regalan los dias que sobran
        config.set("inactivity_checked." + p.getUniqueId(), inactiveSince(p) + weeks * INACTIVE_MS);
        if (left == before) { // ya no tenia vidas: nada que cobrar ni avisar
            HMPlugin.getInstance().saveConfig();
            return;
        }
        // Se suma: puede perder varias, una por semana, antes de volver (onJoin lo anuncia y lo borra)
        String lostPath = INACTIVITY_LOST + p.getUniqueId();
        config.set(lostPath, config.getInt(lostPath) + before - left);
        int days = (int) ((System.currentTimeMillis() - Math.max(p.getLastSeen(), editionStart())) / (24L * 60 * 60 * 1000));
        lives.setLives(p, left); // guarda config.yml
        WebhookUtils.sendInactivity(name, p.getUniqueId(), before - left, left, days);
    }

    // Sin vidas no se vuelve a entrar (los op si, para poder usar /hm resetlives)
    @EventHandler
    public void onPreLogin(org.bukkit.event.player.AsyncPlayerPreLoginEvent e) {
        OfflinePlayer p = Bukkit.getOfflinePlayer(e.getUniqueId());
        try {
            // La tarea ya cobra a los participantes; aqui el resto, o si se cumplio con el server apagado
            if (inactivityPending(p) > 0) Bukkit.getScheduler().callSyncMethod(HMPlugin.getInstance(), () -> {
                chargeInactivity(p, e.getName());
                return null;
            }).get();
        } catch (Exception ex) {
            HMPlugin.getInstance().getLogger().warning("No se pudo revisar la inactividad de " + e.getName() + ": " + ex);
        }
        if (lockedOut(p)) {
            e.disallow(org.bukkit.event.player.AsyncPlayerPreLoginEvent.Result.KICK_BANNED,
                    MessageUtils.format(NO_LIVES_KICK));
        }
    }

    /** Sin vidas no se puede estar en el server (los op y el regalito si). */
    public static boolean lockedOut(org.bukkit.OfflinePlayer p) {
        return HMPlugin.getInstance().getConfig().getBoolean("game.ban_enabled", true) && !p.isOp()
                && !HM.LuckyDemon.managers.ScoreboardManager.isGuest(p)
                && HM.LuckyDemon.managers.LivesManager.getInstance().getLives(p) <= 0;
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        e.quitMessage(MessageUtils.format("<gray>[<red>-<gray>] <yellow>" + e.getPlayer().getName()));
        // Limpiar el registro cuando el jugador sale
        pvpMessageShown.remove(e.getPlayer().getUniqueId());
        // Sin vidas ya se aviso con player_permadeath: no repetir el evento como leave
        if (HM.LuckyDemon.managers.LivesManager.getInstance().getLives(e.getPlayer()) > 0) {
            WebhookUtils.sendPlayerEvent("player_leave", e.getPlayer());
        }
    }

    // Aplicar scoreboard de vida
    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent e) {
        Player player = e.getPlayer();

        ScoreboardManager.getInstance().applyScoreboard(player);
    }

    @EventHandler
    public void onBedEnter(PlayerBedEnterEvent e) {
        // DÍA 70: 1% de pesadilla (10 s en el Nether)
        if (Day70Listener.nightmare(e.getPlayer())) {
            e.setCancelled(true);
            return;
        }
        // Verificar si se puede saltar la noche según el día
        if (!HMPlugin.getInstance().getDifficultyManager().canSkipNight()) {
            e.setCancelled(true);
            // DÍA 50: solo un 10% de reiniciar el contador de phantoms (antes, siempre)
            if (GameManager.getInstance().getDay() >= 50 && random.nextInt(100) >= 10) {
                MessageUtils.send(e.getPlayer(),
                        "<red>☠ La noche no se puede saltar... <gray>(Y no logras relajarte: <red>los Phantoms siguen<gray>)");
                e.getPlayer().playSound(e.getPlayer().getLocation(), Sound.ENTITY_PLAYER_BREATH, 1.0f, 0.8f);
                return;
            }
            // Resetear el contador de phantoms aunque no se pueda dormir
            e.getPlayer().setStatistic(org.bukkit.Statistic.TIME_SINCE_REST, 0);
            MessageUtils.send(e.getPlayer(),
                    "<red>☠ La noche no se puede saltar... <gray>(Pero te has relajado, <green>los Phantoms se han reiniciado<gray>)");
            e.getPlayer().playSound(e.getPlayer().getLocation(), Sound.ENTITY_PLAYER_BREATH, 1.0f, 0.8f);
            return;
        }

        if (e.getPlayer().getWorld().hasStorm()) {
            e.setCancelled(true);
            e.getPlayer().setStatistic(org.bukkit.Statistic.TIME_SINCE_REST, 0);
            MessageUtils.send(e.getPlayer(),
                    "<aqua>El estruendo de la tormenta no te deja dormir... <gray>(Pero te has relajado, <green>los Phantoms se han reiniciado<gray>)");
            e.getPlayer().playSound(e.getPlayer().getLocation(), Sound.ENTITY_PLAYER_BREATH, 1.0f, 0.8f);
            return;
        }

        // Verificar jugadores mínimos requeridos según dificultad
        int minPlayers = HMPlugin.getInstance().getDifficultyManager().getMinimumPlayersRequired();
        long onlinePlayers = Bukkit.getOnlinePlayers().stream()
                .filter(p -> p.getGameMode() == GameMode.SURVIVAL || p.getGameMode() == GameMode.ADVENTURE)
                .count();

        if (onlinePlayers < minPlayers) {
            e.setCancelled(true);
            // Aunque no se pueda pasar la noche, tocar la cama reinicia los phantoms
            e.getPlayer().setStatistic(org.bukkit.Statistic.TIME_SINCE_REST, 0);
            MessageUtils.send(e.getPlayer(),
                    "<red>⚠ Se requieren al menos <bold>" + minPlayers
                            + " jugadores</bold> durmiendo para pasar la noche.");
            MessageUtils.send(e.getPlayer(),
                    "<gray>Actualmente hay <yellow>" + onlinePlayers + "<gray> jugador(es) conectado(s). (Pero te has relajado, <green>los Phantoms se han reiniciado<gray>)");
            e.getPlayer().playSound(e.getPlayer().getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 1.0f);
            return;
        }

        // La noche se pasa con minPlayers durmiendo (1 hasta el dia 9, 4 del 10 al 19), no con todos como en vanilla.
        // 101% = el juego nunca la pasa solo; la pasa sleepCheck
        World world = e.getPlayer().getWorld();
        world.setGameRule(org.bukkit.GameRule.PLAYERS_SLEEPING_PERCENTAGE, 101);
        if (minPlayers > 1) {
            Bukkit.broadcast(MessageUtils.format("<gray>" + e.getPlayer().getName() + " se fue a dormir <yellow>("
                    + (sleeping(world) + 1) + "/" + minPlayers + ")"));
        }
        // 101 ticks: los que se acaban de acostar ya estan en sueno profundo (100 ticks)
        Bukkit.getScheduler().runTaskLater(HMPlugin.getInstance(), () -> sleepCheck(world, minPlayers), 101L);
    }

    private static long sleeping(World world) {
        return world.getPlayers().stream().filter(Player::isSleeping).count();
    }

    private static void sleepCheck(World world, int minPlayers) {
        // Con tormenta (Death Train) no se duerme: si empezo mientras dormian, no se pasa la noche ni se toca
        if (world.isDayTime() || world.hasStorm()) return;
        if (world.getPlayers().stream().filter(p -> p.isDeeplySleeping()
                && !HM.LuckyDemon.managers.ScoreboardManager.isGuest(p)).count() < minPlayers) return;
        // Al amanecer el juego despierta a los que siguen en la cama
        world.setFullTime((world.getFullTime() / 24000 + 1) * 24000);
    }

    @EventHandler
    public void onEnderEyePlace(PlayerInteractEvent e) {
        // Verificar si el jugador está haciendo clic derecho
        if (e.getAction() != org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK) {
            return;
        }

        // Verificar si el bloque clickeado es un End Portal Frame
        if (e.getClickedBlock() == null || e.getClickedBlock().getType() != Material.END_PORTAL_FRAME) {
            return;
        }

        // Verificar si el jugador tiene un Ender Eye en la mano
        ItemStack item = e.getItem();
        if (item == null || item.getType() != Material.ENDER_EYE) {
            return;
        }

        // Verificar el día actual
        int currentDay = GameManager.getInstance().getDay();

        // Bloquear hasta el día 29 (solo permitir desde el día 30)
        if (currentDay < 30) {
            e.setCancelled(true);
            MessageUtils.send(e.getPlayer(),
                    "<red>⚠ El portal al End está bloqueado hasta el <bold>Día 30</bold>.");
            MessageUtils.send(e.getPlayer(),
                    "<gray>Día actual: <yellow>" + currentDay + "<gray>/30");
            e.getPlayer().playSound(e.getPlayer().getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 0.5f, 0.5f);
        }
    }

    @EventHandler
    public void onPvP(EntityDamageByEntityEvent e) {
        // DÍA 40+: Fuego amigo habilitado (PvP permitido)
        int currentDay = HM.LuckyDemon.managers.GameManager.getInstance().getDay();

        // Quien lo causo, no solo quien golpea: flechas, tridentes, pociones y TNT tambien son PvP
        if (e.getDamageSource().getCausingEntity() instanceof Player attacker && e.getEntity() instanceof Player victim
                && attacker != victim) {
            if (currentDay >= 40) {
                // PvP habilitado en día 40+

                // Mostrar mensaje la primera vez que atacan
                if (!pvpMessageShown.contains(attacker.getUniqueId())) {
                    MessageUtils.send(attacker,
                            "<red>⚔ <gold>¡FUEGO AMIGO HABILITADO! <gray>Ten cuidado con tus ataques...");
                    pvpMessageShown.add(attacker.getUniqueId());
                }

                // NO cancelar - permitir el daño
                return;
            }

            // Antes del día 40: Cancelar PvP
            e.setCancelled(true);

            // Mostrar mensaje solo la primera vez en la sesión
            if (!pvpMessageShown.contains(attacker.getUniqueId())) {
                MessageUtils.send(attacker, "<red>⚔ El PvP está deshabilitado en este servidor.");
                pvpMessageShown.add(attacker.getUniqueId());
            }
        }
    }

    // Antes del 40: las pociones malas de un jugador (veneno, debilidad...) tampoco afectan a otros; las buenas si
    @EventHandler(ignoreCancelled = true)
    public void onPvPSplash(org.bukkit.event.entity.PotionSplashEvent e) {
        if (GameManager.getInstance().getDay() >= 40 || !(e.getPotion().getShooter() instanceof Player thrower)
                || !harmful(e.getPotion().getEffects())) return;
        for (org.bukkit.entity.LivingEntity hit : e.getAffectedEntities())
            if (hit instanceof Player && hit != thrower) e.setIntensity(hit, 0);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPvPCloud(org.bukkit.event.entity.AreaEffectCloudApplyEvent e) {
        org.bukkit.entity.AreaEffectCloud cloud = e.getEntity();
        if (GameManager.getInstance().getDay() >= 40 || !(cloud.getSource() instanceof Player thrower)) return;
        List<org.bukkit.potion.PotionEffect> effects = new ArrayList<>(cloud.getCustomEffects());
        if (cloud.getBasePotionType() != null) effects.addAll(cloud.getBasePotionType().getPotionEffects());
        if (harmful(effects)) e.getAffectedEntities().removeIf(hit -> hit instanceof Player && hit != thrower);
    }

    private static boolean harmful(java.util.Collection<org.bukkit.potion.PotionEffect> effects) {
        return effects.stream().anyMatch(x -> x.getType().getCategory() == org.bukkit.potion.PotionEffectTypeCategory.HARMFUL);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onCreatureSpawn(CreatureSpawnEvent e) {
        // SKIP mobs marcados
        NamespacedKey skipKey = new NamespacedKey(HMPlugin.getInstance(), "skip_effects");
        NamespacedKey transformedKey = new NamespacedKey(HMPlugin.getInstance(), "transformed_mob");

        if (e.getEntity().getPersistentDataContainer().has(skipKey, PersistentDataType.BYTE)) {
            return;
        }

        if (e.getEntity().getPersistentDataContainer().has(transformedKey, PersistentDataType.BYTE)) {
            return;
        }

        // IMPORTANTE: Ignorar spawns personalizados (CUSTOM)
        if (e.getSpawnReason() == CreatureSpawnEvent.SpawnReason.CUSTOM) {
            return;
        }

        int currentDay = GameManager.getInstance().getDay();

        // DÍA 40: el Nautilus no llega a existir (reemplazarlo un tick después se veía aparecer y desaparecer):
        // sale el Zombie Nautilus en su lugar, o nada si ya está el tope
        if (currentDay >= 40 && e.getEntityType() == EntityType.NAUTILUS) {
            e.setCancelled(true);
            HM.LuckyDemon.managers.DifficultyManager difficulty = HMPlugin.getInstance().getDifficultyManager();
            if (!difficulty.zombieNautilusCapReached(e.getLocation())) {
                difficulty.applyMobEffects((LivingEntity) e.getLocation().getWorld()
                        .spawnEntity(e.getLocation(), EntityType.ZOMBIE_NAUTILUS)); // el Drowned se lo pone el día 40
            }
            return;
        }

        // DÍA 60: ya no salen pigmans en el Nether
        if (currentDay >= 60 && e.getEntityType() == EntityType.ZOMBIFIED_PIGLIN
                && e.getLocation().getWorld().getEnvironment() == org.bukkit.World.Environment.NETHER) {
            e.setCancelled(true);
            return;
        }

        // DÍA 60: Snow Golems hostiles, el 20% de los monstruos naturales de biomas nevados del Overworld
        if (currentDay >= 60 && e.getSpawnReason() == CreatureSpawnEvent.SpawnReason.NATURAL
                && e.getEntity() instanceof org.bukkit.entity.Enemy
                && e.getLocation().getWorld().getEnvironment() == org.bukkit.World.Environment.NORMAL
                && e.getLocation().getBlock().getTemperature() < 0.15
                && java.util.concurrent.ThreadLocalRandom.current().nextInt(5) == 0) {
            e.setCancelled(true);
            HMPlugin.getInstance().getDifficultyManager().makeHostileSnowGolem(e.getLocation());
            return;
        }

        // DÍA 70: glow squid -> Warden (antes de los calamares: GlowSquid también es Squid)
        if (currentDay >= 70 && e.getEntityType() == EntityType.GLOW_SQUID) {
            e.setCancelled(true);
            HMPlugin.getInstance().getDifficultyManager().spawnGlowWarden(e.getLocation());
            return;
        }

        // DÍA 30+: murciélago -> Blaze Infernal, calamar -> Guardián Acuático. El original no llega a existir, así que
        // su tope (ambiente / agua) nunca se llena y el juego sigue intentando: con 4 cerca ya no sale nada más
        if (currentDay >= 30 && (e.getEntity() instanceof Bat || e.getEntity() instanceof Squid)) {
            e.setCancelled(true);
            Location loc = e.getLocation();
            if (e.getEntity() instanceof Bat) {
                if (loc.getNearbyEntitiesByType(Blaze.class, TRANSFORM_RADIUS).size() < MAX_TRANSFORMED) {
                    Blaze blaze = (Blaze) loc.getWorld().spawnEntity(loc, EntityType.BLAZE);
                    blaze.getPersistentDataContainer().set(transformedKey, PersistentDataType.BYTE, (byte) 1);
                    blaze.getPersistentDataContainer().set(skipKey, PersistentDataType.BYTE, (byte) 1);
                    blaze.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, Integer.MAX_VALUE, 1));
                    blaze.customName(net.kyori.adventure.text.Component.text("Blaze Infernal")
                            .color(net.kyori.adventure.text.format.NamedTextColor.GOLD)
                            .decorate(net.kyori.adventure.text.format.TextDecoration.BOLD));
                    blaze.setCustomNameVisible(false);
                }
            } else if (loc.getNearbyEntitiesByType(Guardian.class, TRANSFORM_RADIUS).size() < MAX_TRANSFORMED) {
                // DÍA 60: los guardianes son Elder Guardians
                Guardian guardian = (Guardian) loc.getWorld().spawnEntity(loc,
                        currentDay >= 60 ? EntityType.ELDER_GUARDIAN : EntityType.GUARDIAN);
                guardian.getPersistentDataContainer().set(transformedKey, PersistentDataType.BYTE, (byte) 1);
                guardian.getPersistentDataContainer().set(skipKey, PersistentDataType.BYTE, (byte) 1);
                // Día 40: Speed III y Resistencia II
                guardian.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, Integer.MAX_VALUE,
                        currentDay >= 40 ? 2 : 1));
                if (currentDay >= 40) {
                    guardian.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, Integer.MAX_VALUE, 1));
                }
                guardian.customName(net.kyori.adventure.text.Component.text("Guardián Acuático")
                        .color(net.kyori.adventure.text.format.NamedTextColor.AQUA)
                        .decorate(net.kyori.adventure.text.format.TextDecoration.BOLD));
                guardian.setCustomNameVisible(false);
            }
            return;
        }

        // DÍA 10+: con 8 magma cubes cerca no salen más naturales (las divisiones al matarlos sí).
        // DÍA 40+: lo mismo con los endermans del Nether, que pasan a Ender Creepers (llenaban los Warped Forest)
        if (e.getSpawnReason() == CreatureSpawnEvent.SpawnReason.NATURAL) {
            Class<? extends LivingEntity> capped = null;
            int max = MAX_MAGMA_CUBES;
            if (e.getEntityType() == EntityType.SULFUR_CUBE) {
                // Salian a montones en las cuevas y pueden laguear
                capped = org.bukkit.entity.SulfurCube.class;
                max = MAX_SULFUR_CUBES;
            } else if (currentDay >= 10 && e.getEntity() instanceof MagmaCube) {
                capped = MagmaCube.class;
            } else if (currentDay >= 40 && e.getEntityType() == EntityType.ENDERMAN
                    && e.getLocation().getWorld().getEnvironment() == org.bukkit.World.Environment.NETHER) {
                capped = Creeper.class;
            }
            if (capped != null) {
                Location center = e.getLocation();
                double best = Double.MAX_VALUE;
                for (Player p : e.getLocation().getNearbyPlayers(MAGMA_CUBE_RADIUS)) {
                    double d = p.getLocation().distanceSquared(e.getLocation());
                    if (d < best) {
                        best = d;
                        center = p.getLocation();
                    }
                }
                if (center.getNearbyEntitiesByType(capped, MAGMA_CUBE_RADIUS).size() >= max) {
                    e.setCancelled(true);
                    return;
                }
            }
        }

        // DÍA 25+: Marcar slimes de división
        if (currentDay >= 25) {
            if (e.getEntity() instanceof Slime) {
                Slime slime = (Slime) e.getEntity();

                if (e.getSpawnReason() == CreatureSpawnEvent.SpawnReason.SLIME_SPLIT) {
                    Slime parent = findParentSlime(slime);

                    if (parent != null) {
                        if (slime instanceof MagmaCube) {
                            NamespacedKey gigaKey = new NamespacedKey(HMPlugin.getInstance(), "giga_magma");
                            if (parent.getPersistentDataContainer().has(gigaKey, PersistentDataType.BYTE)) {
                                slime.getPersistentDataContainer().set(gigaKey, PersistentDataType.BYTE, (byte) 1);
                            }
                            slime.getPersistentDataContainer().set(
                                    new NamespacedKey(HMPlugin.getInstance(), "magma_division"),
                                    PersistentDataType.BYTE, (byte) 1);
                        } else {
                            NamespacedKey gigaKey = new NamespacedKey(HMPlugin.getInstance(), "giga_slime");
                            if (parent.getPersistentDataContainer().has(gigaKey, PersistentDataType.BYTE)) {
                                slime.getPersistentDataContainer().set(gigaKey, PersistentDataType.BYTE, (byte) 1);
                            }
                            slime.getPersistentDataContainer().set(
                                    new NamespacedKey(HMPlugin.getInstance(), "slime_division"),
                                    PersistentDataType.BYTE, (byte) 1);
                        }
                    }
                }
            }
        }

        // SPAWNS ESPECIALES EN EL END (DÍA 30+). Solo reemplaza endermans (antes podía tocarle al dragón)
        if (currentDay >= 30 && e.getEntity() instanceof Enderman
                && e.getLocation().getWorld().getEnvironment() == org.bukkit.World.Environment.THE_END) {
            // Spawn Ender Ghast (1% de los endermans; los cristales de los pilares sacan más)
            if (random.nextInt(100) < 1) {
                Location loc = e.getLocation();
                e.setCancelled(true);
                Bukkit.getScheduler().runTaskLater(HMPlugin.getInstance(), () -> spawnEnderGhast(loc), 2L);
                return;
            }

            // Spawn Ender Creeper (10% probabilidad cuando spawneaCREEPER o realizado
            // manualmente)
            if (random.nextInt(100) < 10 && e.getSpawnReason() != CreatureSpawnEvent.SpawnReason.CUSTOM) {
                Location loc = e.getLocation();
                e.setCancelled(true);

                Bukkit.getScheduler().runTaskLater(HMPlugin.getInstance(), () -> {
                    Creeper enderCreeper = (Creeper) loc.getWorld().spawnEntity(loc, EntityType.CREEPER);
                    HMPlugin.getInstance().getDifficultyManager().applyMobEffects(enderCreeper);
                }, 2L);
                return;
            }
        }

        // Aplicar efectos normales con delay
        Bukkit.getScheduler().runTaskLater(HMPlugin.getInstance(), () -> {
            if (e.getEntity().isValid() && !e.getEntity().isDead()) {
                HMPlugin.getInstance().getDifficultyManager().applyMobEffects(e.getEntity());
            }
        }, 1L);
    }

    /**
     * DÍA 40: Nautilus guardados en chunks viejos (de antes del 40, o con la marca del día 30, que los salta) se
     * cambian al cargarse. Un tick después: crear entidades mientras el chunk carga las suyas no es seguro.
     */
    @EventHandler
    public void onEntitiesLoad(org.bukkit.event.world.EntitiesLoadEvent e) {
        if (GameManager.getInstance().getDay() < 40) {
            return;
        }
        List<LivingEntity> nautilus = new ArrayList<>();
        for (Entity entity : e.getEntities()) {
            if (entity.getType() == EntityType.NAUTILUS) {
                nautilus.add((LivingEntity) entity);
            }
        }
        if (!nautilus.isEmpty()) {
            Bukkit.getScheduler().runTask(HMPlugin.getInstance(), () -> nautilus.stream().filter(Entity::isValid)
                    .forEach(HMPlugin.getInstance().getDifficultyManager()::replaceNautilus));
        }
    }

    /**
     * Mobs que nacen con un chunk nuevo (casi todos los animales): Paper los mete en el chunk sin lanzar
     * CreatureSpawnEvent, así que se procesan al cargar el chunk nuevo, cuando ya están en el mundo.
     */
    @EventHandler
    public void onNewChunkLoad(org.bukkit.event.world.ChunkLoadEvent e) {
        if (!e.isNewChunk()) {
            return;
        }
        org.bukkit.Chunk chunk = e.getChunk();
        NamespacedKey transformedKey = new NamespacedKey(HMPlugin.getInstance(), "transformed_mob");
        // shortcut: 2 ticks a ojo para que las entidades del chunk ya estén cargadas; subir si alguna se escapa
        Bukkit.getScheduler().runTaskLater(HMPlugin.getInstance(), () -> {
            if (!chunk.isLoaded()) {
                return;
            }
            for (org.bukkit.entity.Entity entity : chunk.getEntities()) {
                // Los ya procesados (spawn natural en esos 2 ticks) llevan la marca del día 30
                if (entity instanceof LivingEntity living && !(entity instanceof Player) && living.isValid()
                        && !living.getPersistentDataContainer().has(transformedKey, PersistentDataType.BYTE)) {
                    HMPlugin.getInstance().getDifficultyManager().applyMobEffects(living);
                }
            }
        }, 2L);
    }

    private void spawnEnderGhast(Location loc) {
        Ghast enderGhast = (Ghast) loc.getWorld().spawnEntity(loc, EntityType.GHAST);
        HMPlugin.getInstance().getDifficultyManager().applyMobEffects(enderGhast);
    }

    /** DÍA 30+: al romper un cristal de los pilares del dragón (sobre bedrock) sale un Ender Ghast encima. */
    @EventHandler(ignoreCancelled = true)
    public void onEndCrystalExplode(org.bukkit.event.entity.EntityExplodeEvent e) {
        if (e.getEntityType() != EntityType.END_CRYSTAL || GameManager.getInstance().getDay() < 30
                || e.getLocation().getWorld().getEnvironment() != org.bukkit.World.Environment.THE_END
                || e.getLocation().getBlock().getRelative(org.bukkit.block.BlockFace.DOWN)
                        .getType() != org.bukkit.Material.BEDROCK) {
            return;
        }
        spawnEnderGhast(e.getLocation().clone().add(0, 10, 0));
    }

    /**
     * Encontrar el slime padre más cercano (para heredar marcadores)
     */
    private org.bukkit.entity.Slime findParentSlime(org.bukkit.entity.Slime child) {
        // Buscar slimes cercanos (radio de 5 bloques)
        for (org.bukkit.entity.Entity nearby : child.getNearbyEntities(5, 5, 5)) {
            if (nearby instanceof org.bukkit.entity.Slime) {
                org.bukkit.entity.Slime potentialParent = (org.bukkit.entity.Slime) nearby;

                // El padre debe ser del mismo tipo y más grande
                if (potentialParent.getClass().equals(child.getClass()) &&
                        potentialParent.getSize() > child.getSize()) {
                    return potentialParent;
                }
            }
        }
        return null;
    }

    @EventHandler
    public void onEntityDeath(EntityDeathEvent e) {
        // Verificar si la entidad debe soltar drops según el día actual
        if (!HMPlugin.getInstance().getDifficultyManager().shouldDropItems(e.getEntity())) {
            e.getDrops().clear();
            e.setDroppedExp(0);
        }

        // Ravager especial con Tótem de Inmortalidad (DÍA 50: los de raids ya no; los evokers no sueltan nada desde el 20)
        if (e.getEntity() instanceof org.bukkit.entity.Ravager raidCheck
                && !(GameManager.getInstance().getDay() >= 50 && raidCheck.getRaid() != null)) {
            org.bukkit.entity.Ravager ravager = (org.bukkit.entity.Ravager) e.getEntity();

            // Verificar si tiene chance de drop configurado (Día 25+)
            org.bukkit.NamespacedKey key = new org.bukkit.NamespacedKey(HMPlugin.getInstance(), "totem_drop_chance");
            if (ravager.getPersistentDataContainer().has(key, org.bukkit.persistence.PersistentDataType.INTEGER)) {
                int chance = ravager.getPersistentDataContainer().get(key,
                        org.bukkit.persistence.PersistentDataType.INTEGER);

                if (new java.util.Random().nextInt(100) < chance) {
                    e.getDrops().add(new org.bukkit.inventory.ItemStack(org.bukkit.Material.TOTEM_OF_UNDYING));
                }
            }
            // Compatibilidad con día 20 (1% chance si tiene nombre especial)
            else if (ravager.customName() != null && ravager.customName().toString().contains("Ravager Especial")) {
                if (new java.util.Random().nextInt(100) == 0) {
                    e.getDrops().add(new org.bukkit.inventory.ItemStack(org.bukkit.Material.TOTEM_OF_UNDYING));
                }
            }
        }

        // DÍA 25+: Drops de armadura de Netherite especial
        if (HMPlugin.getInstance().getDifficultyManager().isDay25OrLater()) {
            handleDay25ArmorDrops(e);
        }
    }

    @EventHandler
    public void onShulkerDeath(EntityDeathEvent e) {
        if (!(e.getEntity() instanceof org.bukkit.entity.Shulker)) {
            return;
        }

        org.bukkit.entity.Shulker shulker = (org.bukkit.entity.Shulker) e.getEntity();
        org.bukkit.NamespacedKey explosiveKey = new org.bukkit.NamespacedKey(HMPlugin.getInstance(),
                "explosive_shulker");

        // Verificar si es un Shulker Explosivo
        if (shulker.getPersistentDataContainer().has(explosiveKey, org.bukkit.persistence.PersistentDataType.BYTE)) {
            // Limpiar drops normales (para evitar duplicados)
            e.getDrops().clear();

            // Spawnear TNT activa en la ubicación del shulker
            org.bukkit.entity.TNTPrimed tnt = (org.bukkit.entity.TNTPrimed) shulker.getWorld()
                    .spawnEntity(shulker.getLocation(), org.bukkit.entity.EntityType.TNT);
            tnt.setFuseTicks(40); // 2 segundos de fusión

            // Drop de Shulker Shell NORMAL pero protegida de explosiones: 20%, y 2% desde el dia 40
            int shellChance = GameManager.getInstance().getDay() >= 40 ? 2 : 20;
            if (new Random().nextInt(100) < shellChance) {
                // Crear item normal
                org.bukkit.inventory.ItemStack shulkerShell = new org.bukkit.inventory.ItemStack(
                        org.bukkit.Material.SHULKER_SHELL, 1);

                // Marcar el item como protegido de explosiones
                org.bukkit.inventory.meta.ItemMeta meta = shulkerShell.getItemMeta();
                if (meta != null) {
                    org.bukkit.NamespacedKey protectedKey = new org.bukkit.NamespacedKey(HMPlugin.getInstance(),
                            "explosion_proof");
                    meta.getPersistentDataContainer().set(protectedKey, org.bukkit.persistence.PersistentDataType.BYTE,
                            (byte) 1);
                    shulkerShell.setItemMeta(meta);
                }

                // Dropear el item
                shulker.getWorld().dropItemNaturally(shulker.getLocation(), shulkerShell);
            }
        }
    }

    @EventHandler
    public void onAllayAttackPlayer(org.bukkit.event.entity.EntityDamageByEntityEvent e) {
        // Verificar si el atacante es un Allay
        if (!(e.getDamager() instanceof org.bukkit.entity.Allay)) {
            return;
        }

        org.bukkit.entity.Allay allay = (org.bukkit.entity.Allay) e.getDamager();
        org.bukkit.NamespacedKey explosiveKey = new org.bukkit.NamespacedKey(HMPlugin.getInstance(),
                "explosive_allay");

        // Verificar si es un Allay Explosivo
        if (allay.getPersistentDataContainer().has(explosiveKey, org.bukkit.persistence.PersistentDataType.BYTE)) {
            // Cancelar el daño normal
            e.setCancelled(true);

            // Spawnear TNT activa en la ubicación del allay
            org.bukkit.entity.TNTPrimed tnt = (org.bukkit.entity.TNTPrimed) allay.getWorld()
                    .spawnEntity(allay.getLocation(), org.bukkit.entity.EntityType.TNT);
            tnt.setFuseTicks(1); // Explota casi instantáneamente

            // Remover el allay (se sacrifica)
            allay.remove();
        }
    }

    @EventHandler
    public void onItemDamage(org.bukkit.event.entity.EntityDamageEvent e) {
        // Solo procesar items
        if (!(e.getEntity() instanceof org.bukkit.entity.Item)) {
            return;
        }

        // Solo proteger de explosiones
        if (e.getCause() != org.bukkit.event.entity.EntityDamageEvent.DamageCause.ENTITY_EXPLOSION
                && e.getCause() != org.bukkit.event.entity.EntityDamageEvent.DamageCause.BLOCK_EXPLOSION) {
            return;
        }

        org.bukkit.entity.Item item = (org.bukkit.entity.Item) e.getEntity();
        org.bukkit.inventory.ItemStack itemStack = item.getItemStack();

        // Verificar si el item tiene la marca de protección
        if (itemStack.hasItemMeta()) {
            org.bukkit.inventory.meta.ItemMeta meta = itemStack.getItemMeta();
            org.bukkit.NamespacedKey protectedKey = new org.bukkit.NamespacedKey(HMPlugin.getInstance(),
                    "explosion_proof");

            if (meta.getPersistentDataContainer().has(protectedKey,
                    org.bukkit.persistence.PersistentDataType.BYTE)) {
                // Cancelar el daño (el item no desaparece)
                e.setCancelled(true);
            }
        }
    }

    @EventHandler
    public void onShulkerBulletHit(org.bukkit.event.entity.EntityDamageByEntityEvent e) {
        // Verificar si el daño es causado por un proyectil de Shulker
        if (!(e.getDamager() instanceof org.bukkit.entity.ShulkerBullet)) {
            return;
        }

        org.bukkit.entity.ShulkerBullet bullet = (org.bukkit.entity.ShulkerBullet) e.getDamager();

        // Verificar si el proyectil fue lanzado por un Shulker Explosivo
        if (bullet.getShooter() instanceof org.bukkit.entity.Shulker) {
            org.bukkit.entity.Shulker shulker = (org.bukkit.entity.Shulker) bullet.getShooter();
            org.bukkit.NamespacedKey explosiveKey = new org.bukkit.NamespacedKey(HMPlugin.getInstance(),
                    "explosive_shulker");

            if (shulker.getPersistentDataContainer().has(explosiveKey,
                    org.bukkit.persistence.PersistentDataType.BYTE)) {
                // Solo spawnear TNT si golpea a un jugador
                if (e.getEntity() instanceof Player) {
                    org.bukkit.entity.TNTPrimed tnt = (org.bukkit.entity.TNTPrimed) bullet.getWorld()
                            .spawnEntity(bullet.getLocation(), org.bukkit.entity.EntityType.TNT);
                    tnt.setFuseTicks(40); // 2 segundos de fusión

                    // Remover el proyectil
                    bullet.remove();
                }
            }
        }
    }

    @EventHandler
    public void onShulkerBulletDestroyed(org.bukkit.event.entity.ProjectileHitEvent e) {
        // Verificar si es un proyectil de Shulker
        if (!(e.getEntity() instanceof org.bukkit.entity.ShulkerBullet)) {
            return;
        }

        org.bukkit.entity.ShulkerBullet bullet = (org.bukkit.entity.ShulkerBullet) e.getEntity();

        // Verificar si el proyectil fue lanzado por un Shulker Explosivo
        if (bullet.getShooter() instanceof org.bukkit.entity.Shulker) {
            org.bukkit.entity.Shulker shulker = (org.bukkit.entity.Shulker) bullet.getShooter();
            org.bukkit.NamespacedKey explosiveKey = new org.bukkit.NamespacedKey(HMPlugin.getInstance(),
                    "explosive_shulker");

            if (shulker.getPersistentDataContainer().has(explosiveKey,
                    org.bukkit.persistence.PersistentDataType.BYTE)) {
                // Siempre spawnear TNT cuando el proyectil impacta (sin importar qué golpee)
                org.bukkit.entity.TNTPrimed tnt = (org.bukkit.entity.TNTPrimed) bullet.getWorld()
                        .spawnEntity(bullet.getLocation(), org.bukkit.entity.EntityType.TNT);
                tnt.setFuseTicks(40); // 2 segundos de fusión
            }
        }
    }

    @EventHandler
    public void onShulkerBulletDamaged(org.bukkit.event.entity.EntityDamageEvent e) {
        // Verificar si es un proyectil de Shulker siendo destruido
        if (!(e.getEntity() instanceof org.bukkit.entity.ShulkerBullet)) {
            return;
        }

        org.bukkit.entity.ShulkerBullet bullet = (org.bukkit.entity.ShulkerBullet) e.getEntity();

        // Verificar si el proyectil fue lanzado por un Shulker Explosivo
        if (bullet.getShooter() instanceof org.bukkit.entity.Shulker) {
            org.bukkit.entity.Shulker shulker = (org.bukkit.entity.Shulker) bullet.getShooter();
            org.bukkit.NamespacedKey explosiveKey = new org.bukkit.NamespacedKey(HMPlugin.getInstance(),
                    "explosive_shulker");

            if (shulker.getPersistentDataContainer().has(explosiveKey,
                    org.bukkit.persistence.PersistentDataType.BYTE)) {
                // Spawnear TNT antes de que el proyectil desaparezca
                org.bukkit.entity.TNTPrimed tnt = (org.bukkit.entity.TNTPrimed) bullet.getWorld()
                        .spawnEntity(bullet.getLocation(), org.bukkit.entity.EntityType.TNT);
                tnt.setFuseTicks(40); // 2 segundos de fusión
            }
        }
    }

    @EventHandler
    public void onEnderGhastArrowHit(org.bukkit.event.entity.EntityDamageByEntityEvent e) {
        // Solo procesar daño por flechas
        if (!(e.getDamager() instanceof org.bukkit.entity.Arrow)) {
            return;
        }

        // Solo procesar si es un Ghast
        if (!(e.getEntity() instanceof org.bukkit.entity.Ghast)) {
            return;
        }

        org.bukkit.entity.Ghast ghast = (org.bukkit.entity.Ghast) e.getEntity();
        org.bukkit.NamespacedKey enderGhastKey = new org.bukkit.NamespacedKey(HMPlugin.getInstance(),
                "ender_ghast");

        // Verificar si es un Ender Ghast
        if (ghast.getPersistentDataContainer().has(enderGhastKey,
                org.bukkit.persistence.PersistentDataType.BYTE)) {
            // Teletransportar 20% de las veces
            Random random = new Random();
            if (random.nextInt(100) < 20) {
                Location teleportLoc = ghast.getLocation().add(
                        (random.nextDouble() - 0.5) * 30,
                        random.nextDouble() * 15,
                        (random.nextDouble() - 0.5) * 30);
                ghast.teleport(teleportLoc);
                ghast.getWorld().playSound(ghast.getLocation(), org.bukkit.Sound.ENTITY_ENDERMAN_TELEPORT, 1.0f, 1.0f);
            }
        }
    }

    @EventHandler
    public void onGhastFireballDamage(org.bukkit.event.entity.EntityDamageByEntityEvent e) {
        // Solo procesar daño por Fireball
        if (!(e.getDamager() instanceof org.bukkit.entity.Fireball)) {
            return;
        }

        org.bukkit.entity.Fireball fireball = (org.bukkit.entity.Fireball) e.getDamager();

        // Verificar si fue lanzada por un Ghast especial
        if (fireball.getShooter() instanceof org.bukkit.entity.Ghast) {
            org.bukkit.entity.Ghast ghast = (org.bukkit.entity.Ghast) fireball.getShooter();
            org.bukkit.NamespacedKey explosionKey = new org.bukkit.NamespacedKey(HMPlugin.getInstance(),
                    "explosion_power");

            // Si tiene ExplosionPower configurado, multiplicar el daño
            if (ghast.getPersistentDataContainer().has(explosionKey,
                    org.bukkit.persistence.PersistentDataType.INTEGER)) {
                int explosionPower = ghast.getPersistentDataContainer().get(explosionKey,
                        org.bukkit.persistence.PersistentDataType.INTEGER);

                // Multiplicar el daño base según el ExplosionPower
                // ExplosionPower 8-10 = multiplicador de 1.6-2x
                double multiplier = 1.6 + (explosionPower / 2.0);
                e.setDamage(e.getDamage() * multiplier);
            }
        }
    }

    @EventHandler
    public void onEnderGhastFireball(org.bukkit.event.entity.ProjectileLaunchEvent e) {
        if (!(e.getEntity() instanceof org.bukkit.entity.Fireball)) {
            return;
        }

        org.bukkit.entity.Fireball fireball = (org.bukkit.entity.Fireball) e.getEntity();

        // Verificar si fue lanzada por un Ghast
        if (fireball.getShooter() instanceof org.bukkit.entity.Ghast) {
            org.bukkit.entity.Ghast ghast = (org.bukkit.entity.Ghast) fireball.getShooter();
            org.bukkit.NamespacedKey explosionKey = new org.bukkit.NamespacedKey(HMPlugin.getInstance(),
                    "explosion_power");

            // Verificar si el Ghast tiene ExplosionPower configurado
            if (ghast.getPersistentDataContainer().has(explosionKey,
                    org.bukkit.persistence.PersistentDataType.INTEGER)) {
                int explosionPower = ghast.getPersistentDataContainer().get(explosionKey,
                        org.bukkit.persistence.PersistentDataType.INTEGER);

                // Usar NMS/Reflexión para establecer el ExplosionPower
                try {
                    // Obtener el handle de la fireball (NMS)
                    Object nmsFireball = fireball.getClass().getMethod("getHandle").invoke(fireball);

                    // Establecer el explosionPower usando reflexión
                    nmsFireball.getClass().getField("explosionPower").setInt(nmsFireball, explosionPower);

                } catch (Exception ex) {
                    ex.printStackTrace();
                }
            }
        }
    }

    @EventHandler(ignoreCancelled = true) // vida celestial (CelestialLifeListener) cancela la muerte
    public void onDeath(PlayerDeathEvent e) {
        Player player = e.getEntity();
        String victim = player.getName();
        Location deathLocation = player.getLocation();

        Bukkit.getScheduler().runTaskLater(HMPlugin.getInstance(), () -> {
            player.spigot().respawn();
        }, 1L);

        // Regalito: muere como en vanilla y solo el se entera (sin vidas, Death Train, titulos, sonidos ni webhook)
        if (HM.LuckyDemon.managers.ScoreboardManager.isGuest(player)) {
            Component own = e.deathMessage();
            e.deathMessage(null);
            if (own != null) player.sendMessage(own);
            return;
        }

        HM.LuckyDemon.managers.LivesManager livesManager = HM.LuckyDemon.managers.LivesManager.getInstance();
        int remainingLives = livesManager.removeLife(player);
        if (remainingLives > 0) {
            player.getPersistentDataContainer().set(pendingRevive(), PersistentDataType.BOOLEAN, true);
        }

        // Crear monumento de muerte solo cuando el jugador pierde todas sus vidas
        if (remainingLives == 0) {
            createDeathMonument(player, deathLocation);
            // DÍA 70: deja un Maniquí con su skin y sus cosas que ataca a los vivos
            MannequinListener.spawn(player, deathLocation, e);
        }

        // Determinar qué vida se perdió (3 - remaining = vida perdida)
        int lostLifeNumber = livesManager.getMaxLives() - remainingLives;

        // Obtener el mensaje correspondiente
        String customMessage = null;
        if (lostLifeNumber == 1) {
            customMessage = HMPlugin.getInstance().getConfig()
                    .getString("death_messages." + player.getUniqueId().toString() + ".life1", null);
        } else if (lostLifeNumber == 2) {
            customMessage = HMPlugin.getInstance().getConfig()
                    .getString("death_messages." + player.getUniqueId().toString() + ".life2", null);
        } else if (lostLifeNumber == 3) {
            // Mensaje final del admin (/hm finalmsg), segun el caso de muerte, o predeterminado
            customMessage = HM.LuckyDemon.managers.FinalMessages.pick(player, e);
            if (customMessage == null) customMessage = "Este es tu final... no hay vuelta atrás.";
        }

        // Obtener la causa de muerte ANTES de modificar el mensaje
        Component originalDeathMessage = e.deathMessage();
        String deathCauseText = "";
        if (originalDeathMessage != null) {
            String plainText = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText()
                    .serialize(originalDeathMessage);
            // Extraer solo la parte después del nombre del jugador (la causa)
            if (plainText.contains(victim)) {
                deathCauseText = plainText.substring(plainText.indexOf(victim) + victim.length()).trim();
            }
        }

        // Mensaje de cabecera dependiendo de si fue permabaneado o perdió una vida
        Component headerMsg;
        if (remainingLives <= 0) { // como el original: se avisa el permaban
            headerMsg = MessageUtils.format(
                    "<red>¡Este es el comienzo del sufrimiento eterno de <dark_red><bold>" + victim + "</bold><red>! "
                            + "<dark_red><bold>¡HA SIDO PERMABANEADO!");
        } else {
            headerMsg = MessageUtils.format(
                    "<red>¡Este es el comienzo del sufrimiento eterno de <dark_red><bold>" + victim + "</bold><red>!");
        }

        // Como el original: su mensaje (o el de por defecto) solo en su linea, en gris, con mayuscula y punto final
        String line = customMessage != null && !customMessage.isEmpty()
                ? customMessage.replace("%player%", victim)
                : victim + " ha muerto y ahora descansa en paz";
        line = Character.toUpperCase(line.charAt(0)) + line.substring(1) + (line.endsWith(".") ? "" : ".");
        HM.LuckyDemon.managers.StatsManager.get().deathText(player, line);
        Component deathMsg = MessageUtils.format("<gray><italic>" + line);

        // Hacer el mensaje de muerte de Minecraft en blanco
        Component whiteDeathMessage = originalDeathMessage != null
                ? Component.text("").color(net.kyori.adventure.text.format.NamedTextColor.WHITE).append(
                        originalDeathMessage.colorIfAbsent(net.kyori.adventure.text.format.NamedTextColor.WHITE))
                : null;

        // Construir mensaje completo: cabecera + mensaje MC + nuestro mensaje
        if (whiteDeathMessage != null) {
            e.deathMessage(headerMsg
                    .append(Component.newline())
                    .append(whiteDeathMessage)
                    .append(Component.newline())
                    .append(deathMsg));
        } else {
            e.deathMessage(headerMsg.append(Component.newline()).append(deathMsg));
        }

        // Enviar al webhook
        WebhookUtils.sendDeathNotification(
                player,
                deathCauseText.isBlank() ? "Causa desconocida" : deathCauseText,
                remainingLives,
                livesManager.getMaxLives(),
                customMessage != null ? customMessage : "");

        // Titulo en la pantalla de TODOS: cabeza del jugador recibiendo un golpe
        HM.LuckyDemon.utils.DeathTitle.play(player, remainingLives <= 0 ? "<red><bold>¡Permadeath!" : "<red><bold>Una vida menos");

        player.getWorld().strikeLightningEffect(player.getLocation());
        if (remainingLives > 0) {
            player.getWorld().playSound(player.getLocation(), Sound.ENTITY_WITHER_SPAWN, 1.0f, 1.0f);
        } else {
            // Permaban como el original: blaze en el tono mas grave a todo volumen y a los 5 s caballo esqueleto
            for (Player online : Bukkit.getOnlinePlayers())
                online.playSound(online.getLocation(), Sound.ENTITY_BLAZE_DEATH, Float.MAX_VALUE, 0.5f);
            Bukkit.getScheduler().runTaskLater(HMPlugin.getInstance(), () -> {
                for (Player online : Bukkit.getOnlinePlayers())
                    online.playSound(online.getLocation(), Sound.ENTITY_SKELETON_HORSE_DEATH, 10f, 1f);
            }, 100L);
        }
        // El Death Train vive en el Overworld aunque se muera en otro mundo (Nether, End, The Beginning)
        World world = Bukkit.getWorlds().get(0);

        // Usar el nuevo sistema de horas que resetea cada 25 días
        int addedSeconds = HMPlugin.getInstance().getDifficultyManager().getStormSecondsForCurrentDay();
        int addedTicks = addedSeconds * 20;

        if (GameManager.getInstance().getDay() >= 80) {
            // DÍA 80: el Death Train ya es para siempre (Day80Listener), no se alarga
        } else if (world.hasStorm()) {
            int currentDuration = world.getWeatherDuration();
            world.setWeatherDuration(currentDuration + addedTicks);
            world.setThunderDuration(currentDuration + addedTicks); // Extender también los rayos
            Bukkit.broadcast(MessageUtils.format("<blue>⛈ ¡La tormenta se ha extendido <bold>"
                    + MessageUtils.formatTime(addedSeconds) + "<reset><blue> más!"));
        } else {
            world.setStorm(true);
            world.setThundering(true); // ← ACTIVAR RAYOS
            world.setWeatherDuration(addedTicks);
            world.setThunderDuration(addedTicks); // ← DURACIÓN DE LOS RAYOS
            Bukkit.broadcast(MessageUtils.format("<dark_aqua>⛈ ¡Ha comenzado una tormenta de <bold>"
                    + MessageUtils.formatTime(addedSeconds) + "<reset><dark_aqua>!"));
        }
        HMPlugin.getInstance().getBeginningManager().startDeathTrain();

        Bukkit.getScheduler().runTaskLater(HMPlugin.getInstance(), () -> {
            Location respawnAt = player.getLocation(); // ya reaparecio (respawn al tick 1)
            player.setGameMode(GameMode.SPECTATOR);

            // Sonido de muerte personalizado para TODOS los jugadores (caballo esqueleto +
            // blaze)
            for (Player online : Bukkit.getOnlinePlayers()) {
                if (remainingLives <= 0) break; // el permaban ya tiene los suyos
                online.playSound(online.getLocation(), Sound.ENTITY_SKELETON_HORSE_DEATH, 1.0f, 0.8f);
                online.playSound(online.getLocation(), Sound.ENTITY_BLAZE_DEATH, 1.0f, 0.6f);
            }

            if (remainingLives > 0) {
                MessageUtils.send(player, "<yellow>Volverás al juego en 5 segundos...");

                Bukkit.getScheduler().runTaskLater(HMPlugin.getInstance(), () -> {
                    if (!player.isOnline()) return; // onJoin lo devuelve a supervivencia al volver
                    if (HM.LuckyDemon.hmevent.EventManager.holdsDead()) {
                        heldByEvent.put(player.getUniqueId(), respawnAt);
                        MessageUtils.send(player, "<red>Moriste durante un evento de dificultad: volverás al juego "
                                + "cuando termine.");
                        return;
                    }
                    revive(player);
                }, 100L);
            } else {
                MessageUtils.send(player, "<dark_red><bold>¡TE HAS QUEDADO SIN VIDAS!");
                // Igual que en las demas muertes: primero el titulo de Permadeath, a los 5 s el corazon
                Bukkit.getScheduler().runTaskLater(HMPlugin.getInstance(),
                        () -> HM.LuckyDemon.utils.HeartAnimation.play(player, 0, livesManager.getMaxLives()), 100L);

                if (HMPlugin.getInstance().getConfig().getBoolean("game.ban_enabled", true)) {
                    MessageUtils.send(player, "<gray>Te quedan 20 segundos para despedirte...");
                    // 20 s en espectador: titulo (5 s), animacion (~4 s) y un rato para mirar antes de la expulsion
                    Bukkit.getScheduler().runTaskLater(HMPlugin.getInstance(), () -> {
                        // Pudo recibir la Última Oportunidad en estos 20 s
                        if (livesManager.getLives(player) <= 0) player.kick(MessageUtils.format(NO_LIVES_KICK));
                    }, 400L);
                }
            }
        }, 2L);
    }

    /** Regalito: no le hace dano a otros jugadores (golpes, flechas, TNT encendida por el). */
    @EventHandler(priority = org.bukkit.event.EventPriority.LOWEST, ignoreCancelled = true)
    public void onGuestHit(org.bukkit.event.entity.EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof Player victim)) return;
        org.bukkit.entity.Entity d = e.getDamager();
        if (d instanceof org.bukkit.entity.Projectile pr && pr.getShooter() instanceof org.bukkit.entity.Entity s) d = s;
        if (d instanceof org.bukkit.entity.TNTPrimed t && t.getSource() != null) d = t.getSource();
        if (d instanceof Player p && p != victim && HM.LuckyDemon.managers.ScoreboardManager.isGuest(p)) e.setCancelled(true);
    }

    @EventHandler
    public void onConsume(PlayerItemConsumeEvent e) {
        ItemStack item = e.getItem();
        if (item.getType() != Material.GOLDEN_APPLE)
            return;
        if (!item.hasItemMeta())
            return;

        ItemMeta meta = item.getItemMeta();
        Player p = e.getPlayer();

        NamespacedKey key = new NamespacedKey(HMPlugin.getInstance(), "gap_type");

        if (!meta.getPersistentDataContainer().has(key, PersistentDataType.STRING))
            return;

        String gapType = meta.getPersistentDataContainer().get(key, PersistentDataType.STRING);

        if ("hyper".equals(gapType)) {
            // 1 vez en toda la partida; desde el día 60, una segunda y desde el 70 una tercera (la marca guarda
            // cuántas comió)
            int eaten = hyperEaten(p);
            int day = GameManager.getInstance().getDay();
            int max = day >= 70 ? 3 : day >= 60 ? 2 : 1;
            if (eaten >= max) {
                e.setCancelled(true);
                p.sendMessage(MessageUtils.format("<red>Ya comiste " + eaten
                        + " Hyper Golden Apple +, no puedes comer más."));
                return;
            }

            p.getPersistentDataContainer().set(hyperEatenKey(), PersistentDataType.BYTE, (byte) (eaten + 1));
            updateHealth(p);
            p.sendMessage(MessageUtils.format("<green>¡Has ganado 2 contenedores de vida permanentes!"));

            p.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 20 * 30, 2));
            p.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 20 * 120, 2));

        } else if ("super".equals(gapType)) {
            // Health Boost I por 5 minutos; volver a comerla solo reinicia el tiempo
            p.addPotionEffect(new PotionEffect(PotionEffectType.HEALTH_BOOST, 20 * 60 * 5, 0));
        }
    }

    private static final UUID DAY40_HEALTH_UUID = UUID.fromString("d40a0000-0000-0000-0000-000000000001");
    private static final UUID HYPER_APPLE_UUID = UUID.fromString("d40a0000-0000-0000-0000-000000000002");
    private static final UUID HYPER_APPLE_2_UUID = UUID.fromString("d40a0000-0000-0000-0000-000000000003");
    private static final UUID DAY60_HEALTH_UUID = UUID.fromString("d40a0000-0000-0000-0000-000000000004");
    private static final UUID LIFE_ORB_UUID = UUID.fromString("d40a0000-0000-0000-0000-000000000005");
    private static final UUID HYPER_APPLE_3_UUID = UUID.fromString("d40a0000-0000-0000-0000-000000000006");
    private static final UUID SURVIVOR_UUID = UUID.fromString("d40a0000-0000-0000-0000-000000000007");

    private static int hyperEaten(Player p) {
        Byte n = p.getPersistentDataContainer().get(hyperEatenKey(), PersistentDataType.BYTE);
        return n == null ? 0 : n;
    }

    private static NamespacedKey hyperEatenKey() {
        return new NamespacedKey(HMPlugin.getInstance(), "hyper_apple_eaten");
    }

    /**
     * Unico lugar que calcula la vida maxima: base 20, -4 corazones desde el dia 40, -4 mas desde el 60, -8 desde
     * el 61 sin el Orbe de Vida encima y +2 por cada Hyper Golden Apple comida (max 2). Se puede llamar las veces que sea.
     */
    public static void updateHealth(Player p) {
        AttributeInstance attribute = p.getAttribute(Attribute.MAX_HEALTH);
        if (attribute == null)
            return;
        if (attribute.getBaseValue() < 20.0) {
            attribute.setBaseValue(20.0);
        }
        setHealthModifier(attribute, DAY40_HEALTH_UUID, "hmplugin.day40.health_reduction", -8.0,
                GameManager.getInstance().getDay() >= 40);
        setHealthModifier(attribute, DAY60_HEALTH_UUID, "hmplugin.day60.health_reduction", -8.0,
                GameManager.getInstance().getDay() >= 60);
        // Después del contador del Orbe de Vida (día 61+), sin el Orbe encima: -8 corazones (como el original)
        setHealthModifier(attribute, LIFE_ORB_UUID, "hmplugin.life_orb", -16.0, Day60Listener.lifeOrbPenalty(p));
        setHealthModifier(attribute, HYPER_APPLE_UUID, "hmplugin.hyper_apple", 4.0, hyperEaten(p) >= 1);
        setHealthModifier(attribute, HYPER_APPLE_2_UUID, "hmplugin.hyper_apple_2", 4.0, hyperEaten(p) >= 2);
        setHealthModifier(attribute, HYPER_APPLE_3_UUID, "hmplugin.hyper_apple_3", 4.0, hyperEaten(p) >= 3);
        // Logro Superviviente: un corazon extra para siempre
        setHealthModifier(attribute, SURVIVOR_UUID, "hmplugin.survivor", 2.0, AchievementListener.has(p, "superviviente"));
        // DÍA 80: -1 corazón por cada golpe de fuego amigo de los últimos 10 min (sin bajar de 1 corazón)
        NamespacedKey friendlyKey = new NamespacedKey(HMPlugin.getInstance(), "friendly_hits");
        attribute.removeModifier(friendlyKey);
        double friendly = Math.min(Day80Listener.friendlyHits(p) * 2.0, attribute.getValue() - 2.0);
        if (friendly > 0) {
            attribute.addModifier(new org.bukkit.attribute.AttributeModifier(friendlyKey, -friendly,
                    org.bukkit.attribute.AttributeModifier.Operation.ADD_NUMBER, org.bukkit.inventory.EquipmentSlotGroup.ANY));
        }
        // Eventos de dificultad: corazones perdidos por un rato (sin bajar de 1 corazón)
        NamespacedKey eventKey = new NamespacedKey(HMPlugin.getInstance(), "event_penalty");
        attribute.removeModifier(eventKey);
        double penalty = Math.min(HM.LuckyDemon.hmevent.EventPenalty.health(p), attribute.getValue() - 2.0);
        if (penalty > 0) {
            attribute.addModifier(new org.bukkit.attribute.AttributeModifier(eventKey, -penalty,
                    org.bukkit.attribute.AttributeModifier.Operation.ADD_NUMBER, org.bukkit.inventory.EquipmentSlotGroup.ANY));
        }
        if (!p.isDead() && p.getHealth() > attribute.getValue()) {
            p.setHealth(attribute.getValue());
        }
    }

    private static void setHealthModifier(AttributeInstance attribute, UUID id, String name, double amount,
            boolean active) {
        org.bukkit.attribute.AttributeModifier current = null;
        for (org.bukkit.attribute.AttributeModifier mod : attribute.getModifiers()) {
            if (mod.getUniqueId().equals(id)) {
                current = mod;
            }
        }
        if (active && current == null) {
            attribute.addModifier(new org.bukkit.attribute.AttributeModifier(id, name, amount,
                    org.bukkit.attribute.AttributeModifier.Operation.ADD_NUMBER));
        } else if (!active && current != null) {
            attribute.removeModifier(current);
        }
    }

    @EventHandler
    public void onRespawn(org.bukkit.event.player.PlayerRespawnEvent e) {
        // Por si el respawn pierde los modificadores de vida
        Bukkit.getScheduler().runTaskLater(HMPlugin.getInstance(), () -> updateHealth(e.getPlayer()), 1L);
    }

    /**
     * Crea un monumento de muerte en la ubicación donde murió el jugador.
     * Solo se crea cuando el jugador pierde todas sus vidas.
     * Estructura: Bedrock reemplaza el bloque de abajo, valla del nether en la
     * posición de muerte, cabeza arriba.
     */
    private void createDeathMonument(Player player, Location location) {
        Location loc = location.getBlock().getLocation();

        // Bedrock reemplaza el bloque de abajo (-1)
        Block bedrockBlock = loc.clone().add(0, -1, 0).getBlock();
        bedrockBlock.setType(Material.BEDROCK);

        // Valla del nether en la posición donde murió
        Block fenceBlock = loc.getBlock();
        fenceBlock.setType(Material.NETHER_BRICK_FENCE);

        // Cabeza del jugador encima de la valla (+1)
        Block skullBlock = loc.clone().add(0, 1, 0).getBlock();
        skullBlock.setType(Material.PLAYER_HEAD);

        // Configurar la cabeza con el skin del jugador
        if (skullBlock.getState() instanceof Skull) {
            Skull skull = (Skull) skullBlock.getState();
            skull.setOwningPlayer((OfflinePlayer) player);
            skull.update();
        }
    }

    /**
     * DÍA 25-29: Manejar drops de armadura de Netherite especial
     * A partir del día 30, estos mobs ya no dropean armadura
     */
    private void handleDay25ArmorDrops(EntityDeathEvent e) {
        // Solo permitir drops entre día 25 y 29
        int currentDay = GameManager.getInstance().getDay();
        if (currentDay >= 30) {
            return; // No dropear armadura a partir del día 30
        }

        java.util.Random random = new java.util.Random();
        ItemStack armorPiece = null;
        int dropChance = 30; // Probabilidad por defecto: 30%

        // Ghast Demoníaco → Botas de Netherite (30%)
        if (e.getEntity() instanceof org.bukkit.entity.Ghast) {
            org.bukkit.entity.Ghast ghast = (org.bukkit.entity.Ghast) e.getEntity();

            // Verificar si es un Ghast Demoníaco
            org.bukkit.NamespacedKey key = new org.bukkit.NamespacedKey(HMPlugin.getInstance(), "demonic_ghast");
            if (ghast.getPersistentDataContainer().has(key, org.bukkit.persistence.PersistentDataType.BYTE)) {
                dropChance = 30;
                if (random.nextInt(100) < dropChance) {
                    armorPiece = createSpecialNetheriteArmor(Material.NETHERITE_BOOTS, "Botas Infernales");
                }
            }
        }

        // Giga Slime → Pechera de Netherite (20%, solo en tamaño 1)
        else if (e.getEntity() instanceof org.bukkit.entity.Slime
                && !(e.getEntity() instanceof org.bukkit.entity.MagmaCube)) {
            org.bukkit.entity.Slime slime = (org.bukkit.entity.Slime) e.getEntity();

            // Verificar si es un Giga Slime Y está en tamaño 1 (más pequeño)
            org.bukkit.NamespacedKey key = new org.bukkit.NamespacedKey(HMPlugin.getInstance(), "giga_slime");
            if (slime.getPersistentDataContainer().has(key, org.bukkit.persistence.PersistentDataType.BYTE)
                    && slime.getSize() == 1) {
                dropChance = 20; // 20% para Giga Slimes
                if (random.nextInt(100) < dropChance) {
                    armorPiece = createSpecialNetheriteArmor(Material.NETHERITE_CHESTPLATE, "Pechera Infernal");
                }
            }
        }

        // Giga Magma Cube → Pantalones de Netherite (20%, solo en tamaño 1)
        else if (e.getEntity() instanceof org.bukkit.entity.MagmaCube) {
            org.bukkit.entity.MagmaCube magmaCube = (org.bukkit.entity.MagmaCube) e.getEntity();

            // Verificar si es un Giga Magma Cube Y está en tamaño 1 (más pequeño)
            org.bukkit.NamespacedKey key = new org.bukkit.NamespacedKey(HMPlugin.getInstance(), "giga_magma");
            if (magmaCube.getPersistentDataContainer().has(key, org.bukkit.persistence.PersistentDataType.BYTE)
                    && magmaCube.getSize() == 1) {
                dropChance = 20; // 20% para Giga Magma Cubes
                if (random.nextInt(100) < dropChance) {
                    armorPiece = createSpecialNetheriteArmor(Material.NETHERITE_LEGGINGS, "Pantalones Infernales");
                }
            }
        }

        // Araña de Cueva → Casco de Netherite (30%)
        else if (e.getEntity() instanceof org.bukkit.entity.CaveSpider) {
            dropChance = 30;
            if (random.nextInt(100) < dropChance) {
                armorPiece = createSpecialNetheriteArmor(Material.NETHERITE_HELMET, "Casco Infernal");
            }
        }

        // Agregar el drop si se creó
        if (armorPiece != null) {
            e.getDrops().add(armorPiece);
        }
    }

    /**
     * Crear pieza de armadura de Netherite especial (irrompible)
     */
    public static ItemStack createSpecialNetheriteArmor(Material material, String displayName) {
        ItemStack armor = new ItemStack(material);
        ItemMeta meta = armor.getItemMeta();

        if (meta != null) {
            // Nombre personalizado
            meta.displayName(
                    MessageUtils.format("<gradient:dark_purple:light_purple><bold>" + displayName + "</gradient>"));

            // Hacer irrompible
            meta.setUnbreakable(true);

            // Lore explicativo
            java.util.List<net.kyori.adventure.text.Component> lore = new java.util.ArrayList<>();
            lore.add(MessageUtils.format("<gray>Armadura especial del Día 25+"));
            lore.add(MessageUtils.format("<dark_purple>Irrompible"));
            lore.add(MessageUtils.format(""));
            lore.add(MessageUtils.format("<gold>Set completo: <yellow>+4 ❤"));
            meta.lore(lore);

            // Marcar como armadura especial
            org.bukkit.NamespacedKey key = new org.bukkit.NamespacedKey(HMPlugin.getInstance(), "infernal_armor");
            meta.getPersistentDataContainer().set(key, org.bukkit.persistence.PersistentDataType.BYTE, (byte) 1);

            armor.setItemMeta(meta);
        }

        return armor;
    }

    /**
     * Verificar si el jugador tiene el set completo de armadura infernal
     */
    private boolean hasFullInfernalSet(Player player) {
        org.bukkit.inventory.EntityEquipment equipment = player.getEquipment();
        if (equipment == null)
            return false;

        ItemStack helmet = equipment.getHelmet();
        ItemStack chestplate = equipment.getChestplate();
        ItemStack leggings = equipment.getLeggings();
        ItemStack boots = equipment.getBoots();

        return isInfernalArmor(helmet) &&
                isInfernalArmor(chestplate) &&
                isInfernalArmor(leggings) &&
                isInfernalArmor(boots);
    }

    /**
     * Verificar si un item es armadura infernal
     */
    private boolean isInfernalArmor(ItemStack item) {
        if (item == null || !item.hasItemMeta())
            return false;

        ItemMeta meta = item.getItemMeta();
        org.bukkit.NamespacedKey key = new org.bukkit.NamespacedKey(HMPlugin.getInstance(), "infernal_armor");

        return meta.getPersistentDataContainer().has(key, org.bukkit.persistence.PersistentDataType.BYTE);
    }

    @EventHandler
    public void onShulkerNearby(org.bukkit.event.player.PlayerMoveEvent e) {
        // Solo ejecutar cada cierto tiempo para no sobrecargar
        if (e.getPlayer().getTicksLived() % 20 != 0) { // Cada segundo
            return;
        }

        Player player = e.getPlayer();
        int currentDay = HMPlugin.getInstance().getDifficultyManager().getCurrentDay();

        // Solo en día 30+
        if (currentDay < 30) {
            return;
        }

        // Buscar Shulkers cercanos (10 bloques)
        for (org.bukkit.entity.Entity entity : player.getNearbyEntities(10, 10, 10)) {
            if (entity instanceof org.bukkit.entity.Shulker) {
                org.bukkit.entity.Shulker shulker = (org.bukkit.entity.Shulker) entity;
                org.bukkit.NamespacedKey explosiveKey = new org.bukkit.NamespacedKey(HMPlugin.getInstance(),
                        "explosive_shulker");
                org.bukkit.NamespacedKey processedKey = new org.bukkit.NamespacedKey(HMPlugin.getInstance(),
                        "processed_shulker");

                // Si no ha sido marcado como explosivo ni procesado
                if (!shulker.getPersistentDataContainer().has(explosiveKey,
                        org.bukkit.persistence.PersistentDataType.BYTE)
                        && !shulker.getPersistentDataContainer().has(processedKey,
                                org.bukkit.persistence.PersistentDataType.BYTE)) {

                    // Marcar como procesado para no repetir
                    shulker.getPersistentDataContainer().set(processedKey,
                            org.bukkit.persistence.PersistentDataType.BYTE, (byte) 1);

                    // Aplicar efectos
                    HMPlugin.getInstance().getDifficultyManager().applyMobEffects(shulker);
                }
            }
        }
    }

    @EventHandler
    public void onEnderCreeperProjectileNear(org.bukkit.event.entity.ProjectileLaunchEvent e) {
        // Solo procesar flechas
        if (!(e.getEntity() instanceof org.bukkit.entity.Arrow)) {
            return;
        }

        org.bukkit.entity.Arrow arrow = (org.bukkit.entity.Arrow) e.getEntity();

        // Programar verificación cada tick
        new org.bukkit.scheduler.BukkitRunnable() {
            @Override
            public void run() {
                // Si la flecha ya no existe o está en el suelo, cancelar
                if (!arrow.isValid() || arrow.isInBlock() || arrow.isDead()) {
                    this.cancel();
                    return;
                }

                // Buscar Ender Creepers cercanos (3 bloques)
                for (org.bukkit.entity.Entity nearby : arrow.getNearbyEntities(3, 3, 3)) {
                    if (nearby instanceof org.bukkit.entity.Creeper) {
                        org.bukkit.entity.Creeper creeper = (org.bukkit.entity.Creeper) nearby;
                        org.bukkit.NamespacedKey enderCreeperKey = new org.bukkit.NamespacedKey(
                                HMPlugin.getInstance(), "ender_creeper");

                        if (creeper.getPersistentDataContainer().has(enderCreeperKey,
                                org.bukkit.persistence.PersistentDataType.BYTE)) {
                            // Teletransportar a un lugar seguro
                            Random random = new Random();
                            Location currentLoc = creeper.getLocation();
                            Location teleportLoc = null;

                            // Intentar hasta 5 veces encontrar un lugar seguro
                            for (int i = 0; i < 5; i++) {
                                double offsetX = (random.nextDouble() - 0.5) * 16;
                                double offsetZ = (random.nextDouble() - 0.5) * 16;

                                Location testLoc = currentLoc.clone().add(offsetX, 0, offsetZ);

                                // Buscar el bloque sólido más cercano abajo
                                testLoc.setY(currentLoc.getY());
                                while (testLoc.getY() > currentLoc.getWorld().getMinHeight()
                                        && testLoc.getBlock().getType().isAir()) {
                                    testLoc.subtract(0, 1, 0);
                                }

                                // Verificar que hay un bloque sólido y espacio arriba
                                if (!testLoc.getBlock().getType().isAir()
                                        && testLoc.clone().add(0, 1, 0).getBlock().getType().isAir()
                                        && testLoc.clone().add(0, 2, 0).getBlock().getType().isAir()) {
                                    teleportLoc = testLoc.add(0, 1, 0);
                                    break;
                                }
                            }

                            // Si se encontró un lugar seguro, teletransportar
                            if (teleportLoc != null) {
                                creeper.teleport(teleportLoc);
                                creeper.getWorld().playSound(creeper.getLocation(),
                                        org.bukkit.Sound.ENTITY_ENDERMAN_TELEPORT, 1.0f, 1.0f);
                            }

                            this.cancel();
                        }
                    }
                }
            }
        }.runTaskTimer(HMPlugin.getInstance(), 0L, 1L);
    }
}