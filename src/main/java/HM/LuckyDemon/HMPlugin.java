package HM.LuckyDemon;

import HM.LuckyDemon.managers.DifficultyManager;
import HM.LuckyDemon.utils.MessageUtils;
import HM.LuckyDemon.utils.WebhookUtils;
import HM.LuckyDemon.events.AncientDebrisListener;
import HM.LuckyDemon.managers.ScoreboardManager;
import HM.LuckyDemon.events.ArmorSetListener;
import HM.LuckyDemon.events.BedrockListener;
import org.bukkit.plugin.java.JavaPlugin;

public class HMPlugin extends JavaPlugin {
    private DifficultyManager difficultyManager;
    private HM.LuckyDemon.beginning.BeginningManager beginningManager;
    private HM.LuckyDemon.labyrinth.LabyrinthManager labyrinthManager;
    private HM.LuckyDemon.utils.ResourcePackServer resourcePackServer;

    private static HMPlugin instance;

    @Override
    public void onEnable() {
        instance = this;

        // Crear la carpeta de configuración si no existe
        saveDefaultConfig();
        reloadConfig(); // primero: si esta danado y sin copia, el plugin no sigue

        // Mensaje de inicio en consola usando el nuevo sistema
        MessageUtils.send(this.getServer().getConsoleSender(),
                "<gradient:red:dark_red>Permadeath Reborn (HMPluggin) activado correctamente.</gradient>");
        MessageUtils.send(this.getServer().getConsoleSender(),
                "<gray>Versión corriendo en: <yellow>" + getServer().getVersion());

        // Registrar comandos
        getCommand("hm").setExecutor(new HM.LuckyDemon.commands.MainCommand());
        getCommand("hmreload").setExecutor(new HM.LuckyDemon.commands.ReloadCommand(this));

        // Inicializar scoreboard de vida
        ScoreboardManager.getInstance().initialize();

        // Registrar el listener de chat
        getServer().getPluginManager().registerEvents(new HM.LuckyDemon.events.ChatListener(this), this);

        // Registrar Recetas
        HM.LuckyDemon.recipes.RecipeManager.registerRecipes();

        // Registrar eventos
        getServer().getPluginManager().registerEvents(new HM.LuckyDemon.events.PlayerListener(), this);
        getServer().getPluginManager().registerEvents(new HM.LuckyDemon.utils.Credits(this), this);
        getServer().getPluginManager().registerEvents(new HM.LuckyDemon.events.EntityListener(this), this);

        // Registrar mecánicas día 20+
        getServer().getPluginManager().registerEvents(new HM.LuckyDemon.events.Day20MechanicsListener(), this);
        getServer().getPluginManager().registerEvents(new HM.LuckyDemon.events.LootModifierListener(), this);

        // Netherite baneada
        getServer().getPluginManager().registerEvents(new AncientDebrisListener(), this);

        // Registrar mecánicas día 25+ (Ghast demoníaco)
        getServer().getPluginManager().registerEvents(new HM.LuckyDemon.events.GhastFireballListener(), this);

        // Totem listener
        getServer().getPluginManager().registerEvents(new HM.LuckyDemon.events.TotemFailListener(), this);

        // Listener para bonus de armadura infernal
        getServer().getPluginManager().registerEvents(new ArmorSetListener(), this);

        // Registrar el listener de Bedrock (Día 30)
        getServer().getPluginManager().registerEvents(new BedrockListener(this), this);

        // DÍA 40+: Slots bloqueados y crafteo de antorchas
        getServer().getPluginManager().registerEvents(new HM.LuckyDemon.events.Day40InventoryListener(), this);
        getServer().getPluginManager().registerEvents(new HM.LuckyDemon.events.Day40CraftListener(), this);
        getServer().getPluginManager().registerEvents(new HM.LuckyDemon.events.Day40MobListener(), this);
        getServer().getPluginManager().registerEvents(new HM.LuckyDemon.events.PermadeathDemonListener(), this);
        getServer().getPluginManager().registerEvents(new HM.LuckyDemon.events.CelestialLifeListener(), this);
        getServer().getPluginManager().registerEvents(new HM.LuckyDemon.events.Day50Listener(), this);
        getServer().getPluginManager().registerEvents(new HM.LuckyDemon.events.Day60Listener(), this);
        getServer().getPluginManager().registerEvents(new HM.LuckyDemon.events.LastChanceListener(), this);
        getServer().getPluginManager().registerEvents(new HM.LuckyDemon.events.Day70Listener(), this);
        getServer().getPluginManager().registerEvents(new HM.LuckyDemon.events.Day80Listener(), this);
        getServer().getPluginManager().registerEvents(new HM.LuckyDemon.utils.TimerBoard(), this);
        getServer().getPluginManager().registerEvents(new HM.LuckyDemon.events.MannequinListener(), this);
        getServer().getPluginManager().registerEvents(new HM.LuckyDemon.events.ServerListListener(), this);

        // DÍA 40+: Modificaciones de loot
        getServer().getPluginManager().registerEvents(new HM.LuckyDemon.events.Day40LootListener(), this);

        // Logros propios
        getServer().getPluginManager().registerEvents(new HM.LuckyDemon.events.AchievementListener(), this);

        // Stats de la edicion (plugins/HMPlugin/stats.yml) para los HM Awards
        getServer().getPluginManager().registerEvents(new HM.LuckyDemon.managers.StatsManager(this), this);

        // Eventos de dificultad (plugins/HMPlugin/events.yml)
        getServer().getPluginManager().registerEvents(new HM.LuckyDemon.hmevent.EventManager(this), this);

        // Resource pack (animacion de corazon perdido)
        resourcePackServer = new HM.LuckyDemon.utils.ResourcePackServer();
        if (resourcePackServer.start()) {
            getServer().getPluginManager().registerEvents(resourcePackServer, this);
        }

        // Tarea de Tormenta
        new HM.LuckyDemon.tasks.StormTask().runTaskTimer(this, 0L, 20L);

        // Inactividad: al minuto de arrancar y cada 10 min
        getServer().getScheduler().runTaskTimer(this,
                () -> HM.LuckyDemon.events.PlayerListener.checkInactivity(), 20L * 60, 20L * 600);

        // DÍA 40+: Mobs en Mushroom Islands (cada 10 segundos para pruebas)
        new HM.LuckyDemon.tasks.MushroomMobTask().runTaskTimer(this, 20L * 10, 20L * 10);

        difficultyManager = new DifficultyManager(this);

        // The Beginning (se crea el dia 40; si el dia sube despues, lo crea GameManager.setDay)
        beginningManager = new HM.LuckyDemon.beginning.BeginningManager(this);
        getServer().getPluginManager().registerEvents(beginningManager, this);
        beginningManager.setup();

        // The Labyrinth (se crea el dia 70, igual que The Beginning)
        labyrinthManager = new HM.LuckyDemon.labyrinth.LabyrinthManager(this);
        getServer().getPluginManager().registerEvents(labyrinthManager, this);
        labyrinthManager.setup();

        // Activar KeepInventory si el día actual es >= 20
        int currentDay = HM.LuckyDemon.managers.GameManager.getInstance().getDay();
        if (currentDay >= 20) {
            for (org.bukkit.World world : org.bukkit.Bukkit.getWorlds()) {
                world.setGameRule(org.bukkit.GameRule.KEEP_INVENTORY, true);
            }
            MessageUtils.send(this.getServer().getConsoleSender(),
                    "<green>KeepInventory activado (Día " + currentDay + " >= 20)");
        }

        // Notificar webhook que el servidor está abierto
        if (getConfig().getString("discord_webhook", "").isBlank()) {
            getLogger().warning("discord_webhook vacío en config.yml: no se enviarán avisos a Discord.");
        }
        WebhookUtils.sendServerStatus("abierto");
    }

    // config.yml guarda vidas, participantes y fecha: se lee y guarda con copia (SafeYaml), no como lo hace Bukkit
    private org.bukkit.configuration.file.FileConfiguration config;

    private java.io.File configFile() {
        return new java.io.File(getDataFolder(), "config.yml");
    }

    @Override
    public org.bukkit.configuration.file.FileConfiguration getConfig() {
        if (config == null) reloadConfig();
        return config;
    }

    @Override
    public void reloadConfig() {
        var loaded = config == null ? HM.LuckyDemon.utils.SafeYaml.load(configFile())
                : HM.LuckyDemon.utils.SafeYaml.reload(configFile());
        loaded.setDefaults(org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(
                new java.io.InputStreamReader(getResource("config.yml"), java.nio.charset.StandardCharsets.UTF_8)));
        config = loaded;
    }

    @Override
    public void saveConfig() {
        try {
            HM.LuckyDemon.utils.SafeYaml.save(getConfig(), configFile());
        } catch (java.io.IOException ex) {
            getLogger().severe("No se pudo guardar config.yml: " + ex.getMessage());
        }
    }

    @Override
    public void onDisable() {
        // Notificar webhook que el servidor está cerrado (de forma síncrona)
        WebhookUtils.sendServerStatus("cerrado", true);

        MessageUtils.send(this.getServer().getConsoleSender(), "<red>Permadeath desactivado.");

        if (HM.LuckyDemon.managers.StatsManager.get() != null) HM.LuckyDemon.managers.StatsManager.get().saveAll();
        HM.LuckyDemon.utils.Credits.stop(); // devuelve a los que miraban a donde estaban

        if (HM.LuckyDemon.hmevent.EventManager.get() != null) HM.LuckyDemon.hmevent.EventManager.get().save();

        // Desactivar scoreboard
        ScoreboardManager.getInstance().disable();

        if (resourcePackServer != null) resourcePackServer.stop();
    }

    public static HMPlugin getInstance() {
        return instance;
    }

    public DifficultyManager getDifficultyManager() {
        return difficultyManager;
    }

    public HM.LuckyDemon.beginning.BeginningManager getBeginningManager() {
        return beginningManager;
    }

    public HM.LuckyDemon.labyrinth.LabyrinthManager getLabyrinthManager() {
        return labyrinthManager;
    }
}