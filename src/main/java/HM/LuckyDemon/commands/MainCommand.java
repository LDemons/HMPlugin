package HM.LuckyDemon.commands;

import HM.LuckyDemon.HMPlugin;
import HM.LuckyDemon.events.PlayerListener;
import HM.LuckyDemon.items.HMItems;
import HM.LuckyDemon.managers.GameManager;
import HM.LuckyDemon.utils.MessageUtils;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

public class MainCommand implements CommandExecutor, TabCompleter {

    /** Dan cosas a quien los usa, miran sus datos o necesitan su posicion. */
    private static final java.util.Set<String> IN_GAME = java.util.Set.of("items", "infernal", "medallas", "awake",
            "mensaje", "lives", "timers", "resethealth", "probar");

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label,
            @NotNull String[] args) {

        // null desde la consola: los comandos que necesitan estar en el juego se cortan aqui
        Player player = sender instanceof Player self ? self : null;
        if (player == null && args.length > 0 && IN_GAME.contains(args[0].toLowerCase())) {
            MessageUtils.send(sender, "<red>Ese comando solo se puede usar dentro del juego.");
            return true;
        }

        if (args.length == 0) {
            MessageUtils.send(sender, "<gradient:gold:yellow><bold>═══ COMANDOS HM ═══</gradient>");
            MessageUtils.send(sender, "<yellow>/hm day <white>- Muestra el día actual");
            MessageUtils.send(sender, "<yellow>/hm day <numero> <white>- Cambia el día <gray>(Solo OP)");
            MessageUtils.send(sender, "<yellow>/hm items <white>- Entrega ítems especiales <gray>(Solo OP)");
            MessageUtils.send(sender,
                    "<yellow>/hm infernal <white>- Herramientas de netherite y las dos armaduras infernales <gray>(Solo OP)");
            MessageUtils.send(sender,
                    "<yellow>/hm recompensa <white>- 10 manzanas doradas a todos los conectados por haber ayudado <gray>(Solo OP)");
            MessageUtils.send(sender, "<yellow>/hm awake <white>- Muestra tiempo sin dormir y riesgo de Phantoms");
            MessageUtils.send(sender,
                    "<yellow>/hm mensaje <1|2> <texto> <white>- Establece mensaje de muerte por vida");
            MessageUtils.send(sender, "<yellow>/hm lives <white>- Muestra tus vidas restantes");
            MessageUtils.send(sender,
                    "<yellow>/hm timers [on|off] <white>- Cuánto falta para el Wither, la TNT, la experiencia y el AFK");
            MessageUtils.send(sender,
                    "<yellow>/hm resetlives <jugador> <white>- Restablece vidas de un jugador <gray>(Solo OP)");
            MessageUtils.send(sender,
                    "<yellow>/hm addlife <jugador> <white>- Añade una vida a un jugador <gray>(Solo OP)");
            MessageUtils.send(sender,
                    "<yellow>/hm removelife <jugador> <white>- Quita una vida; si era la última, lo expulsa <gray>(Solo OP)");
            MessageUtils.send(sender,
                    "<yellow>/hm corazones quitar <jugador> <cantidad> [horas] <white>- Quita corazones máximos <gray>(Solo OP)");
            MessageUtils.send(sender,
                    "<yellow>/hm corazones [jugador] <white>- Devuelve los corazones quitados (por comando o eventos) <gray>(Solo OP)");
            MessageUtils.send(sender,
                    "<yellow>/hm reducestorm <horas> <white>- Reduce la duración de la tormenta <gray>(Solo OP)");
            MessageUtils.send(sender,
                    "<yellow>/hm resethealth <white>- Reinicia tu vida a la que toca hoy, sin las Hyper Golden Apple + <gray>(Solo OP)");
            MessageUtils.send(sender,
                    "<yellow>/hm beginning [tp] <white>- Dónde está el portal a The Beginning <gray>(Solo OP)");
            MessageUtils.send(sender,
                    "<yellow>/hm labyrinth [tp|entrar] <white>- Dónde está el portal a The Labyrinth <gray>(Solo OP)");
            MessageUtils.send(sender,
                    "<yellow>/hm probar <slimes|arena|modulo> <white>- Lluvia de slimes, chunk a arena o Módulo de la Muerte <gray>(Solo OP)");
            MessageUtils.send(sender,
                    "<yellow>/hm finalmsg <jugador> [caso] <texto|borrar> <white>- Texto al perder la última vida <gray>(Solo OP)");
            MessageUtils.send(sender,
                    "<yellow>/hm medallas [cantidad] <white>- Medallas de Superviviente para repartir <gray>(Solo OP)");
            MessageUtils.send(sender,
                    "<yellow>/hm celestial <add|remove> [jugador] <white>- Da o quita la vida celestial <gray>(Solo OP)");
            MessageUtils.send(sender, "<yellow>/hm stats <white>- Guarda ya las stats <gray>(Solo OP)");
            MessageUtils.send(sender,
                    "<yellow>/hm participantes [add|quitar <jugador>] <white>- Jugadores que cuentan para el final <gray>(Solo OP)");
            MessageUtils.send(sender,
                    "<yellow>/hm rango <pipol|mod|admin|quitar> <jugador> <white>- Prefijo en el tab y el chat <gray>(Solo OP)");
            MessageUtils.send(sender,
                    "<yellow>/hm creditos [prueba] [cancion] | parar <white>- Lanza los créditos finales; prueba = con 10 jugadores inventados <gray>(Solo OP)");
            MessageUtils.send(sender,
                    "<yellow>/hm evento [id|forzar [id]|parar|lista] <white>- Lanza un evento de dificultad (al azar o ese; forzar = como uno natural del dia o ese, y lo quita del sorteo), acaba los activos o muestra cuales ya salieron <gray>(Solo OP)");
            return true;
        }

        if (args[0].equalsIgnoreCase("evento")) {
            if (!sender.isOp()) {
                MessageUtils.send(sender, "<red>No tienes permisos.");
                return true;
            }
            HM.LuckyDemon.hmevent.EventManager events = HM.LuckyDemon.hmevent.EventManager.get();
            if (args.length > 1 && args[1].equalsIgnoreCase("parar")) {
                events.cancelAll();
                return true;
            }
            if (args.length > 1 && args[1].equalsIgnoreCase("lista")) {
                events.sendList(sender);
                return true;
            }
            if (args.length > 1 && args[1].equalsIgnoreCase("forzar")) {
                String error = events.launchForced(args.length > 2 ? args[2] : null);
                if (error != null) MessageUtils.send(sender, "<red>" + error);
                return true;
            }
            String error = events.launchManual(args.length > 1 ? args[1] : null);
            if (error != null) MessageUtils.send(sender, "<red>" + error);
            return true;
        }

        if (args[0].equalsIgnoreCase("beginning")) {
            if (!sender.isOp()) {
                MessageUtils.send(sender, "<red>No tienes permisos.");
                return true;
            }
            HM.LuckyDemon.beginning.BeginningManager bm = HM.LuckyDemon.HMPlugin.getInstance().getBeginningManager();
            if (args.length > 1 && (args[1].equalsIgnoreCase("bendicion") || args[1].equalsIgnoreCase("maldicion"))) {
                Player target = args.length > 2 ? org.bukkit.Bukkit.getPlayer(args[2]) : null;
                if (target == null) {
                    MessageUtils.send(sender, "<red>Uso: /hm beginning " + args[1].toLowerCase() + " <jugador conectado>");
                } else if (args[1].equalsIgnoreCase("bendicion")) {
                    bm.bless(target);
                } else {
                    bm.curse(target);
                }
                return true;
            }
            org.bukkit.Location portal = bm.getOverworldPortal();
            if (portal == null) {
                MessageUtils.send(sender, "<red>The Beginning todavía no existe (aparece el día "
                        + HM.LuckyDemon.beginning.BeginningManager.CREATE_DAY + ").");
                return true;
            }
            if (args.length > 1 && player != null && args[1].equalsIgnoreCase("tp")) {
                player.teleport(portal);
            }
            String estado = bm.isClosed() ? "<red>cerrado (Death Train)"
                    : GameManager.getInstance().getDay() < HM.LuckyDemon.beginning.BeginningManager.ENTER_DAY
                            ? "<red>se entra el día " + HM.LuckyDemon.beginning.BeginningManager.ENTER_DAY
                            : "<green>abierto";
            MessageUtils.send(sender, "<light_purple>Portal a The Beginning: <white>" + portal.getBlockX() + " "
                    + portal.getBlockY() + " " + portal.getBlockZ() + " <gray>(" + estado + "<gray>)");
            return true;
        }

        if (args[0].equalsIgnoreCase("labyrinth")) {
            if (!sender.isOp()) {
                MessageUtils.send(sender, "<red>No tienes permisos.");
                return true;
            }
            HM.LuckyDemon.labyrinth.LabyrinthManager lm = HM.LuckyDemon.HMPlugin.getInstance().getLabyrinthManager();
            org.bukkit.Location portal = lm.getNetherPortal();
            if (portal == null) {
                MessageUtils.send(sender, "<red>The Labyrinth todavía no existe (aparece el día "
                        + HM.LuckyDemon.labyrinth.LabyrinthManager.DAY + ").");
                return true;
            }
            if (args.length > 1 && player != null && args[1].equalsIgnoreCase("tp")) player.teleport(portal);
            if (args.length > 1 && player != null && args[1].equalsIgnoreCase("entrar")) player.teleport(lm.arrival());
            MessageUtils.send(sender, "<dark_green>Portal a The Labyrinth (techo del Nether): <white>" + portal.getBlockX()
                    + " " + portal.getBlockY() + " " + portal.getBlockZ());
            return true;
        }

        if (args[0].equalsIgnoreCase("infernal")) {
            if (!sender.isOp()) {
                MessageUtils.send(sender, "<red>No tienes permisos.");
                return true;
            }
            // Herramientas de netherite irrompibles (como las del cofre de The Beginning) y las dos armaduras infernales
            for (org.bukkit.Material tool : new org.bukkit.Material[] { org.bukkit.Material.NETHERITE_SWORD,
                    org.bukkit.Material.NETHERITE_PICKAXE, org.bukkit.Material.NETHERITE_AXE,
                    org.bukkit.Material.NETHERITE_SHOVEL, org.bukkit.Material.NETHERITE_HOE }) {
                org.bukkit.inventory.ItemStack item = new org.bukkit.inventory.ItemStack(tool);
                item.editMeta(meta -> meta.setUnbreakable(true));
                give(player, item);
            }
            give(player, HMItems.craftInfernalHelmet(), HMItems.craftInfernalChestplate(),
                    HMItems.craftInfernalLeggings(), HMItems.craftInfernalBoots());
            // La del dia 25 (netherite real)
            give(player, PlayerListener.createSpecialNetheriteArmor(org.bukkit.Material.NETHERITE_HELMET, "Casco Infernal"),
                    PlayerListener.createSpecialNetheriteArmor(org.bukkit.Material.NETHERITE_CHESTPLATE, "Pechera Infernal"),
                    PlayerListener.createSpecialNetheriteArmor(org.bukkit.Material.NETHERITE_LEGGINGS, "Pantalones Infernales"),
                    PlayerListener.createSpecialNetheriteArmor(org.bukkit.Material.NETHERITE_BOOTS, "Botas Infernales"));
            MessageUtils.send(sender, "<green>Herramientas de netherite, armadura de Netherite Infernal y Armadura Infernal del día 25 entregadas.");
            return true;
        }

        if (args[0].equalsIgnoreCase("timers")) {
            if (args.length >= 2 && (args[1].equalsIgnoreCase("on") || args[1].equalsIgnoreCase("off"))) {
                boolean on = args[1].equalsIgnoreCase("on");
                HM.LuckyDemon.utils.TimerBoard.set(player, on);
                MessageUtils.send(sender, on ? "<green>Contador de temporizadores activado."
                        : "<gray>Contador de temporizadores desactivado.");
                return true;
            }
            List<HM.LuckyDemon.utils.TimerBoard.Line> lines = HM.LuckyDemon.utils.TimerBoard.lines(player);
            if (lines.isEmpty()) {
                MessageUtils.send(sender, "<gray>Todavía no tienes temporizadores (empiezan el día 60).");
                return true;
            }
            MessageUtils.send(sender, "<dark_red><bold>Temporizadores");
            for (HM.LuckyDemon.utils.TimerBoard.Line line : lines) {
                player.sendMessage(net.kyori.adventure.text.Component.text(line.name() + ": ", line.color())
                        .append(net.kyori.adventure.text.Component.text(line.value(),
                                net.kyori.adventure.text.format.NamedTextColor.WHITE)));
            }
            return true;
        }

        // Mecanicas sueltas para probarlas
        if (args[0].equalsIgnoreCase("probar")) {
            if (!sender.isOp()) {
                MessageUtils.send(sender, "<red>No tienes permisos.");
                return true;
            }
            switch (args.length > 1 ? args[1].toLowerCase() : "") {
                case "slimes" -> {
                    if (GameManager.getInstance().getDay() < 70)
                        MessageUtils.send(sender, "<red>La lluvia de slimes solo funciona desde el día 70.");
                    else HM.LuckyDemon.events.Day70Listener.startSlimeRain();
                }
                case "arena" -> HM.LuckyDemon.events.Day70Listener.sandChunk(player);
                case "modulo" -> HMPlugin.getInstance().getDifficultyManager().spawnDeathModule(player.getLocation());
                default -> MessageUtils.send(sender, "<yellow>Uso: /hm probar <slimes|arena|modulo>");
            }
            return true;
        }

        // Recompensa por ayudar: 10 manzanas doradas normales a cada conectado; lo que no cabe cae a sus pies
        if (args[0].equalsIgnoreCase("recompensa")) {
            if (!sender.isOp()) {
                MessageUtils.send(sender, "<red>No tienes permisos.");
                return true;
            }
            for (Player p : org.bukkit.Bukkit.getOnlinePlayers())
                p.getInventory().addItem(new org.bukkit.inventory.ItemStack(org.bukkit.Material.GOLDEN_APPLE, 10))
                        .values().forEach(rest -> p.getWorld().dropItemNaturally(p.getLocation(), rest));
            org.bukkit.Bukkit.broadcast(MessageUtils.format(
                    "<gold><bold>Recompensa:</bold> 10 manzanas doradas para todos los conectados por haber ayudado."));
            return true;
        }

        // Guarda ya las stats de la edicion (si no, se guardan cada 5 min)
        if (args[0].equalsIgnoreCase("stats")) {
            if (!sender.isOp()) {
                MessageUtils.send(sender, "<red>No tienes permisos.");
                return true;
            }
            HM.LuckyDemon.managers.StatsManager.get().saveAll();
            MessageUtils.send(sender, "<green>Stats guardadas en plugins/HMPlugin/stats.yml");
            return true;
        }

        if (args[0].equalsIgnoreCase("creditos")) {
            if (!sender.isOp()) {
                MessageUtils.send(sender, "<red>No tienes permisos.");
                return true;
            }
            if (args.length > 1 && args[1].equalsIgnoreCase("parar")) {
                HM.LuckyDemon.utils.Credits.stop();
                MessageUtils.send(sender, "<yellow>Créditos parados.");
                return true;
            }
            boolean test = args.length > 1 && args[1].equalsIgnoreCase("prueba");
            int at = test ? 2 : 1;
            String song = args.length > at ? args[at].toLowerCase() : HM.LuckyDemon.utils.Credits.DEFAULT_SONG;
            if (!HM.LuckyDemon.utils.Credits.start(song, test)) {
                MessageUtils.send(sender, "<red>No hay canción \"" + song + "\". Disponibles: "
                        + HM.LuckyDemon.utils.Credits.songs() + " <gray>(.ogg en plugins/HMPlugin/creditos, reiniciar al cambiarlos)");
            }
            return true;
        }

        if (args[0].equalsIgnoreCase("rango")) {
            if (!sender.isOp()) {
                MessageUtils.send(sender, "<red>No tienes permisos.");
                return true;
            }
            String rank = args.length >= 3 ? args[1].toLowerCase() : "";
            if (!rank.equals("quitar") && !HM.LuckyDemon.managers.ScoreboardManager.RANKS.contains(rank)) {
                MessageUtils.send(sender, "<yellow>Uso: /hm rango <pipol|mod|admin|regalito|quitar> <jugador>");
                return true;
            }
            org.bukkit.OfflinePlayer target = Bukkit.getOfflinePlayerIfCached(args[2]);
            if (target == null) {
                MessageUtils.send(sender, "<red>Ese jugador tiene que haber entrado al server al menos una vez.");
                return true;
            }
            boolean remove = rank.equals("quitar");
            HM.LuckyDemon.managers.ScoreboardManager.setRank(target, remove ? null : rank);
            MessageUtils.send(sender, "<green>" + target.getName()
                    + (remove ? " ya no tiene rango." : " ahora tiene el rango " + rank.toUpperCase() + "."));
            return true;
        }

        if (args[0].equalsIgnoreCase("participantes")) {
            if (!sender.isOp()) {
                MessageUtils.send(sender, "<red>No tienes permisos.");
                return true;
            }
            if (args.length >= 3 && (args[1].equalsIgnoreCase("add") || args[1].equalsIgnoreCase("quitar"))) {
                org.bukkit.OfflinePlayer target = Bukkit.getOfflinePlayerIfCached(args[2]);
                if (target == null) {
                    MessageUtils.send(sender, "<red>Ese jugador tiene que haber entrado al server al menos una vez.");
                    return true;
                }
                boolean add = args[1].equalsIgnoreCase("add");
                boolean changed = add ? HM.LuckyDemon.managers.Participants.add(target)
                        : HM.LuckyDemon.managers.Participants.remove(target);
                MessageUtils.send(sender, !changed ? "<yellow>" + target.getName() + (add ? " ya estaba" : " no estaba") + " en la lista."
                        : "<green>" + target.getName() + (add ? " agregado a" : " quitado de") + " los participantes.");
                return true;
            }
            if (args.length > 1) {
                MessageUtils.send(sender, "<yellow>Uso: /hm participantes [add|quitar <jugador>]");
                return true;
            }
            List<org.bukkit.OfflinePlayer> all = HM.LuckyDemon.managers.Participants.all();
            if (HM.LuckyDemon.HMPlugin.getInstance().getConfig().getStringList("participants").isEmpty())
                MessageUtils.send(sender, "<yellow>La lista está vacía: mientras tanto cuentan todos los que entraron alguna vez.");
            MessageUtils.send(sender, "<gold>Participantes con vidas: <white>" + HM.LuckyDemon.managers.Participants.alive().size()
                    + "<gray>/" + all.size());
            for (org.bukkit.OfflinePlayer p : all) {
                int l = HM.LuckyDemon.managers.Participants.lives(p);
                MessageUtils.send(sender, (l <= 0 ? "<dark_gray>☠ <gray><strikethrough>" : (l >= 3 ? "<green>" : l == 2 ? "<yellow>" : "<red>")
                        + "❤".repeat(l) + " <white>") + p.getName());
            }
            return true;
        }

        if (args[0].equalsIgnoreCase("celestial")) {
            if (!sender.isOp()) {
                MessageUtils.send(sender, "<red>No tienes permisos.");
                return true;
            }
            if (args.length < 2 || !args[1].equalsIgnoreCase("add") && !args[1].equalsIgnoreCase("remove")) {
                MessageUtils.send(sender, "<red>Uso: /hm celestial <add|remove> [jugador]");
                return true;
            }
            Player target = args.length > 2 ? Bukkit.getPlayerExact(args[2]) : player;
            if (target == null) {
                MessageUtils.send(sender, "<red>Ese jugador no está conectado.");
                return true;
            }
            MessageUtils.send(sender, args[1].equalsIgnoreCase("add")
                    ? HM.LuckyDemon.events.CelestialLifeListener.add(target)
                    : HM.LuckyDemon.events.CelestialLifeListener.remove(target));
            return true;
        }

        if (args[0].equalsIgnoreCase("corazones")) {
            if (!sender.isOp()) {
                MessageUtils.send(sender, "<red>No tienes permisos.");
                return true;
            }
            if (args.length > 1 && args[1].equalsIgnoreCase("quitar")) {
                int hearts;
                double hours;
                try {
                    hearts = args.length > 3 ? Integer.parseInt(args[3]) : 0;
                    hours = args.length > 4 ? Double.parseDouble(args[4]) : 0;
                } catch (NumberFormatException ex) {
                    hearts = 0;
                    hours = 0;
                }
                if (hearts < 1 || args.length > 4 && !(hours > 0)) {
                    MessageUtils.send(sender, "<yellow>Uso: /hm corazones quitar <jugador> <cantidad> [horas] <gray>(sin horas: hasta /hm corazones <jugador>)");
                    return true;
                }
                Player victim = Bukkit.getPlayerExact(args[2]);
                if (victim == null) {
                    MessageUtils.send(sender, "<red>Ese jugador no está conectado.");
                    return true;
                }
                HM.LuckyDemon.hmevent.EventPenalty.take(victim, hearts, hours);
                MessageUtils.send(sender, "<green>" + victim.getName() + " pierde " + hearts + " corazones"
                        + (hours > 0 ? " por " + args[4] + " horas." : " hasta que uses /hm corazones " + victim.getName() + "."));
                return true;
            }
            Player target = args.length > 1 ? Bukkit.getPlayerExact(args[1]) : player;
            if (target == null) {
                MessageUtils.send(sender, "<red>Ese jugador no está conectado.");
                return true;
            }
            HM.LuckyDemon.hmevent.EventPenalty.clear(target);
            MessageUtils.send(sender, "<green>Corazones quitados devueltos a " + target.getName() + ".");
            return true;
        }

        // Medallas de Superviviente para repartir: por defecto una por jugador conectado con vidas
        if (args[0].equalsIgnoreCase("medallas")) {
            if (!sender.isOp()) {
                MessageUtils.send(sender, "<red>No tienes permisos.");
                return true;
            }
            int amount;
            try {
                amount = args.length > 1 ? Integer.parseInt(args[1])
                        : (int) org.bukkit.Bukkit.getOnlinePlayers().stream()
                                .filter(p -> HM.LuckyDemon.managers.LivesManager.getInstance().getLives(p) > 0).count();
            } catch (NumberFormatException ex) {
                MessageUtils.send(sender, "<red>Uso: /hm medallas [cantidad]");
                return true;
            }
            amount = Math.max(1, Math.min(amount, 64));
            for (int i = 0; i < amount; i++) {
                player.getInventory().addItem(HMItems.createSurvivorMedal()).values()
                        .forEach(rest -> player.getWorld().dropItem(player.getLocation(), rest));
            }
            MessageUtils.send(sender, "<green>" + amount + " Medalla(s) de Superviviente entregadas.");
            return true;
        }

        if (args[0].equalsIgnoreCase("items")) {
            if (!sender.isOp()) {
                MessageUtils.send(sender, "<red>No tienes permisos.");
                return true;
            }

            give(player, HMItems.createLifeOrb(), HMItems.createEndRelic(), HMItems.createBeginningRelic(),
                    HMItems.createInfernalNetherite().asQuantity(8),
                    HMItems.createEnchantedTnt().asQuantity(8), // para probar la Antibombas
                    HMItems.createLabyrinthTotem(), HMItems.createLabyrinthTotem(), HMItems.createEternalApple(),
                    HMItems.createSuperGoldenApple(), HMItems.createHyperGoldenApple());

            MessageUtils.send(sender, "<green>¡Ítems entregados! Revisa tu inventario.");
            return true;
        }

        if (args[0].equalsIgnoreCase("day")) {
            if (args.length == 1) {
                if (player == null) MessageUtils.send(sender, "<yellow>Día " + GameManager.getInstance().getDay());
                else GameManager.getInstance().showInfo(player);
                return true;
            }

            if (args.length == 2) {
                if (!sender.isOp()) {
                    MessageUtils.send(sender, "<red>No tienes permisos para cambiar el día.");
                    return true;
                }
                try {
                    int newDay = Integer.parseInt(args[1]);
                    if (newDay < 1) {
                        MessageUtils.send(sender, "<red>El día tiene que ser 1 o más.");
                        return true;
                    }
                    GameManager.getInstance().setDay(newDay);
                    MessageUtils.send(sender, "<green>Día actualizado correctamente a " + newDay);
                } catch (NumberFormatException e) {
                    MessageUtils.send(sender, "<red>El día debe ser un número válido.");
                }
                return true;
            }
        }

        if (args[0].equalsIgnoreCase("awake")) {
            int timeSinceRest = player.getStatistic(org.bukkit.Statistic.TIME_SINCE_REST);

            long totalSeconds = timeSinceRest / 20;
            long minutes = totalSeconds / 60;
            long hours = minutes / 60;
            long days = hours / 24;
            double minecraftDays = timeSinceRest / 24000.0;

            String dangerLevel;
            String dangerColor;
            if (timeSinceRest >= 72000) {
                dangerLevel = "¡ALTO RIESGO DE PHANTOMS!";
                dangerColor = "<red><bold>";
            } else if (timeSinceRest >= 48000) {
                dangerLevel = "Riesgo moderado de Phantoms";
                dangerColor = "<yellow>";
            } else if (timeSinceRest >= 24000) {
                dangerLevel = "Riesgo bajo de Phantoms";
                dangerColor = "<gold>";
            } else {
                dangerLevel = "Sin riesgo de Phantoms";
                dangerColor = "<green>";
            }

            hours = hours % 24;
            minutes = minutes % 60;
            long seconds = totalSeconds % 60;

            MessageUtils.send(sender, "<gradient:aqua:blue><bold>TIEMPO DESPIERTO</gradient> <gray>» <white>"
                    + String.format("%.1f", minecraftDays) + " días MC");
            MessageUtils.send(sender, dangerColor + dangerLevel);

            if (days > 0) {
                MessageUtils.send(sender, "<gray>Tiempo real: <yellow>"
                        + String.format("%dd %dh %dm %ds", days, hours, minutes, seconds));
            } else if (hours > 0) {
                MessageUtils.send(sender,
                        "<gray>Tiempo real: <yellow>" + String.format("%dh %dm %ds", hours, minutes, seconds));
            } else if (minutes > 0) {
                MessageUtils.send(sender, "<gray>Tiempo real: <yellow>" + String.format("%dm %ds", minutes, seconds));
            } else {
                MessageUtils.send(sender, "<gray>Tiempo real: <yellow>" + seconds + "s");
            }

            return true;
        }

        if (args[0].equalsIgnoreCase("mensaje")) {
            // Mostrar los mensajes actuales
            if (args.length < 2) {
                String msg1 = HMPlugin.getInstance().getConfig()
                        .getString("death_messages." + player.getUniqueId().toString() + ".life1", null);
                String msg2 = HMPlugin.getInstance().getConfig()
                        .getString("death_messages." + player.getUniqueId().toString() + ".life2", null);

                MessageUtils.send(sender, "<gradient:gold:yellow><bold>═══ TUS MENSAJES DE MUERTE ═══</gradient>");
                MessageUtils.send(sender, "<red>❤❤<dark_gray>❤ <gray>(Primera vida perdida):");
                if (msg1 != null && !msg1.isEmpty()) {
                    MessageUtils.send(sender, "  <white>" + msg1);
                } else {
                    MessageUtils.send(sender, "  <gray><italic>No configurado");
                }

                MessageUtils.send(sender, "<red>❤<dark_gray>❤❤ <gray>(Segunda vida perdida):");
                if (msg2 != null && !msg2.isEmpty()) {
                    MessageUtils.send(sender, "  <white>" + msg2);
                } else {
                    MessageUtils.send(sender, "  <gray><italic>No configurado");
                }

                MessageUtils.send(sender, "<dark_gray>❤❤❤ <gray>(Tercera vida perdida):");
                MessageUtils.send(sender, "  <dark_red><italic>Este es tu final... no hay vuelta atrás.");
                MessageUtils.send(sender, "");
                MessageUtils.send(sender, "<yellow>Usa: /hm mensaje <1|2> <texto> para configurar");
                return true;
            }

            // Configurar mensaje específico
            if (args.length < 3) {
                MessageUtils.send(sender, "<red>Usa: /hm mensaje <1|2> <texto>");
                MessageUtils.send(sender, "<gray>Ejemplo: /hm mensaje 1 Mi primer error...");
                return true;
            }

            int lifeNumber;
            try {
                lifeNumber = Integer.parseInt(args[1]);
            } catch (NumberFormatException e) {
                MessageUtils.send(sender, "<red>El número de vida debe ser 1 o 2");
                return true;
            }

            if (lifeNumber != 1 && lifeNumber != 2) {
                MessageUtils.send(sender, "<red>Solo puedes configurar mensajes para la vida 1 o 2");
                MessageUtils.send(sender, "<gray>La tercera vida tiene un mensaje predeterminado");
                return true;
            }

            StringBuilder messageBuilder = new StringBuilder();
            for (int i = 2; i < args.length; i++) {
                messageBuilder.append(args[i]);
                if (i < args.length - 1) {
                    messageBuilder.append(" ");
                }
            }
            String customMessage = messageBuilder.toString();

            if (customMessage.length() > 100) {
                MessageUtils.send(sender, "<red>El mensaje es demasiado largo (máximo 100 caracteres).");
                return true;
            }

            // Se muestra a todos con MiniMessage: escapar para que el jugador no meta clicks, lineas falsas, etc.
            customMessage = net.kyori.adventure.text.minimessage.MiniMessage.miniMessage().escapeTags(customMessage);

            String configPath = "death_messages." + player.getUniqueId().toString() + ".life" + lifeNumber;
            HMPlugin.getInstance().getConfig().set(configPath, customMessage);
            HMPlugin.getInstance().saveConfig();

            MessageUtils.send(sender, "<green>¡Mensaje de vida " + lifeNumber + " guardado!");
            MessageUtils.send(sender, "<yellow>Vista previa: <white>" + customMessage);
            return true;
        }

        if (args[0].equalsIgnoreCase("lives")) {
            HM.LuckyDemon.managers.LivesManager livesManager = HM.LuckyDemon.managers.LivesManager.getInstance();
            int lives = livesManager.getLives(player);
            int maxLives = livesManager.getMaxLives();

            String livesBar = "";
            for (int i = 0; i < maxLives; i++) {
                if (i < lives) {
                    livesBar += "<red>❤";
                } else {
                    livesBar += "<gray>❤";
                }
            }

            MessageUtils.send(sender, "<gradient:red:gold><bold>VIDAS</gradient> <gray>» " + livesBar + " <yellow>"
                    + lives + "/" + maxLives);
            return true;
        }

        if (args[0].equalsIgnoreCase("resetlives")) {
            if (!sender.isOp()) {
                MessageUtils.send(sender, "<red>No tienes permisos.");
                return true;
            }

            if (args.length < 2) {
                MessageUtils.send(sender, "<yellow>Usa: /hm resetlives <jugador>");
                return true;
            }

            // Tambien desconectados: sin vidas no pueden entrar hasta que se les restablezcan
            org.bukkit.OfflinePlayer target = Bukkit.getOfflinePlayerIfCached(args[1]);
            if (target == null) {
                MessageUtils.send(sender, "<red>Jugador no encontrado.");
                return true;
            }

            HM.LuckyDemon.managers.LivesManager livesManager = HM.LuckyDemon.managers.LivesManager.getInstance();
            livesManager.resetLives(target);

            MessageUtils.send(sender,
                    "<green>Vidas de " + target.getName() + " restablecidas a " + livesManager.getMaxLives());
            if (target.getPlayer() != null) {
                MessageUtils.send(target.getPlayer(), "<green>¡Tus vidas han sido restablecidas!");
            }
            return true;
        }

        if (args[0].equalsIgnoreCase("addlife") || args[0].equalsIgnoreCase("removelife")) {
            if (!sender.isOp()) {
                MessageUtils.send(sender, "<red>No tienes permisos.");
                return true;
            }
            boolean add = args[0].equalsIgnoreCase("addlife");
            if (args.length < 2) {
                MessageUtils.send(sender, "<yellow>Usa: /hm " + args[0].toLowerCase() + " <jugador>");
                return true;
            }

            // Tambien desconectados: sin vidas no pueden entrar
            org.bukkit.OfflinePlayer target = Bukkit.getOfflinePlayerIfCached(args[1]);
            if (target == null) {
                MessageUtils.send(sender, "<red>Jugador no encontrado.");
                return true;
            }

            HM.LuckyDemon.managers.LivesManager livesManager = HM.LuckyDemon.managers.LivesManager.getInstance();
            int before = livesManager.getLives(target);
            int now = add ? livesManager.addLife(target) : livesManager.removeLife(target);
            if (now == before) {
                MessageUtils.send(sender, "<yellow>" + target.getName() + (add ? " ya tiene el máximo de vidas (" + now + ")."
                        : " ya no tiene vidas."));
                return true;
            }
            MessageUtils.send(sender, "<green>Vida " + (add ? "añadida a " : "quitada a ") + target.getName()
                    + ". Ahora tiene " + now + "/" + livesManager.getMaxLives() + " vidas");
            Player online = target.getPlayer();
            if (online == null) return true;
            MessageUtils.send(online, add ? "<green>¡Te han dado una vida extra! Ahora tienes " + now + " vidas."
                    : "<red>Un administrador te quitó una vida. Te quedan " + now + ".");
            if (PlayerListener.lockedOut(online)) online.kick(MessageUtils.format(PlayerListener.NO_LIVES_KICK));
            return true;
        }

        if (args[0].equalsIgnoreCase("reducestorm")) {
            if (!sender.isOp()) {
                MessageUtils.send(sender, "<red>No tienes permisos.");
                return true;
            }

            if (args.length < 2) {
                MessageUtils.send(sender, "<yellow>Usa: /hm reducestorm <horas>");
                return true;
            }

            try {
                double stormHours = Double.parseDouble(args[1]);
                if (!(stormHours > 0)) {
                    MessageUtils.send(sender, "<red>Las horas tienen que ser más de 0.");
                    return true;
                }
                if (GameManager.getInstance().getDay() >= 80) {
                    MessageUtils.send(sender, "<red>Desde el día 80 el Death Train es para siempre: no se puede reducir.");
                    return true;
                }
                int ticksToReduce = (int) (stormHours * 3600 * 20);

                org.bukkit.World world = Bukkit.getWorlds().get(0);
                if (world.hasStorm()) {
                    // Minimo 1: con 0 el juego sortea otra duracion en vez de acabar la tormenta
                    int newDuration = Math.max(1, world.getWeatherDuration() - ticksToReduce);
                    world.setWeatherDuration(newDuration);
                    if (world.isThundering()) world.setThunderDuration(Math.max(1, world.getThunderDuration() - ticksToReduce));

                    double remainingHours = newDuration / 20.0 / 3600.0;
                    MessageUtils.send(sender, "<green>Tormenta reducida en " + stormHours + " horas. Tiempo restante: "
                            + String.format("%.1f", remainingHours) + " horas");
                    Bukkit.broadcast(MessageUtils
                            .format("<blue>⛈ La tormenta ha sido reducida en <bold>" + stormHours + " horas"));
                } else {
                    MessageUtils.send(sender, "<red>No hay ninguna tormenta activa.");
                }
            } catch (NumberFormatException e) {
                MessageUtils.send(sender, "<red>Debes especificar un número válido de horas.");
            }
            return true;
        }

        if (args[0].equalsIgnoreCase("resethealth")) {
            if (!sender.isOp()) {
                MessageUtils.send(sender, "<red>No tienes permisos.");
                return true;
            }

            // Como si nunca hubiera comido una Hyper: queda la vida que toca hoy (dia, armadura, castigos)
            org.bukkit.attribute.AttributeInstance maxHealth = player
                    .getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH);
            maxHealth.setBaseValue(20.0);
            player.getPersistentDataContainer().remove(
                    new org.bukkit.NamespacedKey(HMPlugin.getInstance(), "hyper_apple_eaten"));
            PlayerListener.updateHealth(player);
            player.setHealth(maxHealth.getValue());
            MessageUtils.send(sender, "<green>Vida reiniciada: tienes " + (int) (maxHealth.getValue() / 2)
                    + " corazones y puedes volver a comer la Hyper Golden Apple +.");
            player.playSound(player.getLocation(), org.bukkit.Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.0f);
            return true;
        }

        if (args[0].equalsIgnoreCase("finalmsg")) {
            if (!sender.isOp()) {
                MessageUtils.send(sender, "<red>No tienes permisos.");
                return true;
            }

            if (args.length < 2) {
                // Mostrar todos los mensajes finales configurados
                MessageUtils.send(sender, "<gradient:dark_red:red><bold>═══ MENSAJES FINALES ═══</gradient>");
                org.bukkit.configuration.ConfigurationSection deathMsgSection = HMPlugin.getInstance().getConfig()
                        .getConfigurationSection("death_messages");
                if (deathMsgSection != null) {
                    for (String key : deathMsgSection.getKeys(false)) {
                        String finalMsg = HMPlugin.getInstance().getConfig()
                                .getString("death_messages." + key + ".life3", null);
                        if (finalMsg != null) {
                            // Intentar obtener nombre del jugador
                            org.bukkit.OfflinePlayer offlinePlayer = Bukkit
                                    .getOfflinePlayer(java.util.UUID.fromString(key));
                            String playerName = offlinePlayer.getName() != null ? offlinePlayer.getName() : key;
                            MessageUtils.send(sender, "<dark_red>" + playerName + "<gray>: <white>" + finalMsg);
                        }
                    }
                }
                MessageUtils.send(sender, "");
                MessageUtils.send(sender, "<yellow>Usa: /hm finalmsg <jugador> [caso] <texto|borrar>");
                return true;
            }

            org.bukkit.OfflinePlayer offlineTarget = Bukkit.getOfflinePlayerIfCached(args[1]);
            if (offlineTarget == null) {
                MessageUtils.send(sender, "<red>No existe ningún jugador llamado " + args[1]
                        + " (tiene que haber entrado al menos una vez). No se guardó nada.");
                return true;
            }
            String targetName = offlineTarget.getName() != null ? offlineTarget.getName() : args[1];

            if (args.length < 3) {
                // Mostrar el mensaje normal y los de cada caso
                String finalMsg = HM.LuckyDemon.managers.FinalMessages.get(offlineTarget, "normal");
                MessageUtils.send(sender, "<dark_red>Mensaje final de " + targetName + "<gray>: <white>"
                        + (finalMsg != null ? finalMsg : "<yellow>(ninguno)"));
                HM.LuckyDemon.managers.FinalMessages.special(offlineTarget).forEach((c, t) ->
                        MessageUtils.send(sender, "<gray>  " + c + ": <white>" + t));
                MessageUtils.send(sender, "<gray>Usa: /hm finalmsg " + targetName + " [caso] <texto|borrar>");
                return true;
            }

            // Sin caso valido delante, todo es el texto normal (como antes)
            boolean hasCase = args.length >= 4 && HM.LuckyDemon.managers.FinalMessages.isCase(args[2]);
            String caso = hasCase ? args[2].toLowerCase() : "normal";
            String finalMessage = String.join(" ", Arrays.copyOfRange(args, hasCase ? 3 : 2, args.length));

            if (finalMessage.equalsIgnoreCase("borrar")) {
                HM.LuckyDemon.managers.FinalMessages.set(offlineTarget, caso, null);
                MessageUtils.send(sender, "<green>Mensaje final de <dark_red>" + targetName + "<green> (" + caso + ") borrado.");
                return true;
            }
            HM.LuckyDemon.managers.FinalMessages.set(offlineTarget, caso, finalMessage);
            MessageUtils.send(sender, "<green>¡Mensaje final de <dark_red>" + targetName + "<green> (" + caso + ") configurado!");
            MessageUtils.send(sender, "<gray>Vista previa: <white><italic>\"" + finalMessage + "\"");
            return true;
        }

        MessageUtils.send(sender, "<yellow>Comando desconocido. Usa: /hm para ver la lista de comandos.");
        return true;
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label,
            @NotNull String[] args) {
        List<String> completions = new ArrayList<>();

        if (args.length == 1) {
            // Sugerir subcomandos principales
            List<String> subcommands = new ArrayList<>(List.of("day", "awake", "mensaje", "lives", "timers"));
            if (sender.isOp()) subcommands.addAll(List.of("items", "infernal", "recompensa", "medallas", "resetlives",
                    "addlife", "removelife", "corazones", "resethealth", "reducestorm", "finalmsg", "beginning",
                    "labyrinth", "evento", "celestial", "probar", "stats", "participantes", "rango", "creditos"));
            return subcommands.stream()
                    .filter(sub -> sub.toLowerCase().startsWith(args[0].toLowerCase()))
                    .collect(Collectors.toList());
        }

        if (args.length == 3 && args[0].equalsIgnoreCase("evento") && args[1].equalsIgnoreCase("forzar") && sender.isOp())
            return HM.LuckyDemon.hmevent.EventManager.get().ids().stream()
                    .filter(s -> s.startsWith(args[2].toLowerCase())).collect(Collectors.toList());

        if (args.length == 2) {
            String subcommand = args[0].toLowerCase();
            if (subcommand.equals("evento") && sender.isOp()) {
                List<String> ids = new ArrayList<>(HM.LuckyDemon.hmevent.EventManager.get().ids());
                ids.add("parar");
                ids.add("forzar");
                ids.add("lista");
                return ids.stream().filter(s -> s.startsWith(args[1].toLowerCase())).collect(Collectors.toList());
            }
            if (subcommand.equals("creditos") && sender.isOp()) {
                List<String> opts = new ArrayList<>(HM.LuckyDemon.utils.Credits.songs());
                opts.add("parar");
                opts.add("prueba");
                return opts.stream().filter(s -> s.startsWith(args[1].toLowerCase())).collect(Collectors.toList());
            }
            if (subcommand.equals("rango") && sender.isOp()) {
                List<String> opts = new ArrayList<>(HM.LuckyDemon.managers.ScoreboardManager.RANKS);
                opts.add("quitar");
                return opts.stream().filter(s -> s.startsWith(args[1].toLowerCase())).collect(Collectors.toList());
            }
            if (subcommand.equals("participantes") && sender.isOp()) {
                return java.util.stream.Stream.of("add", "quitar").filter(s -> s.startsWith(args[1].toLowerCase()))
                        .collect(Collectors.toList());
            }
            if (subcommand.equals("celestial") && sender.isOp()) {
                return java.util.stream.Stream.of("add", "remove").filter(s -> s.startsWith(args[1].toLowerCase()))
                        .collect(Collectors.toList());
            }
            if (subcommand.equals("timers")) {
                return Arrays.asList("on", "off").stream().filter(s -> s.startsWith(args[1].toLowerCase()))
                        .collect(Collectors.toList());
            }

            // Comandos que requieren nombre de jugador
            if (subcommand.equals("probar") && sender.isOp()) {
                return java.util.stream.Stream.of("slimes", "arena", "modulo")
                        .filter(o -> o.startsWith(args[1].toLowerCase())).collect(Collectors.toList());
            }
            if (List.of("resetlives", "addlife", "removelife", "corazones").contains(subcommand) && sender.isOp()) {
                java.util.stream.Stream<String> names = Bukkit.getOnlinePlayers().stream().map(Player::getName);
                if (subcommand.equals("corazones")) names = java.util.stream.Stream.concat(java.util.stream.Stream.of("quitar"), names);
                return names
                        .filter(name -> name.toLowerCase().startsWith(args[1].toLowerCase()))
                        .collect(Collectors.toList());
            }

            // Comando mensaje - sugerir números de vida
            if (subcommand.equals("mensaje")) {
                return Arrays.asList("1", "2").stream()
                        .filter(num -> num.startsWith(args[1]))
                        .collect(Collectors.toList());
            }

            // Comando day - sugerir algunos días comunes
            if (subcommand.equals("labyrinth") && sender.isOp()) {
                return java.util.stream.Stream.of("tp", "entrar").filter(o -> o.startsWith(args[1].toLowerCase())).collect(Collectors.toList());
            }

            if (subcommand.equals("beginning") && sender.isOp()) {
                return java.util.stream.Stream.of("tp", "bendicion", "maldicion").filter(o -> o.startsWith(args[1].toLowerCase())).collect(Collectors.toList());
            }

            if (subcommand.equals("day") && sender.isOp()) {
                return Arrays.asList("1", "2", "3", "5", "10", "15", "20", "30").stream()
                        .filter(day -> day.startsWith(args[1]))
                        .collect(Collectors.toList());
            }

            // Comando reducestorm - sugerir horas comunes
            if (subcommand.equals("reducestorm") && sender.isOp()) {
                return Arrays.asList("1", "2", "3", "5", "10", "24").stream()
                        .filter(hour -> hour.startsWith(args[1]))
                        .collect(Collectors.toList());
            }

            // Comando finalmsg - sugerir nombres de jugadores
            if (subcommand.equals("finalmsg") && sender.isOp()) {
                return Bukkit.getOnlinePlayers().stream()
                        .map(Player::getName)
                        .filter(name -> name.toLowerCase().startsWith(args[1].toLowerCase()))
                        .collect(Collectors.toList());
            }
        }

        if (args.length == 3) {
            String subcommand = args[0].toLowerCase();

            if ((subcommand.equals("celestial") || subcommand.equals("corazones") && args[1].equalsIgnoreCase("quitar")) && sender.isOp()) {
                return Bukkit.getOnlinePlayers().stream().map(Player::getName)
                        .filter(n -> n.toLowerCase().startsWith(args[2].toLowerCase())).collect(Collectors.toList());
            }
            if ((subcommand.equals("participantes") || subcommand.equals("rango")) && sender.isOp()) {
                return Arrays.stream(Bukkit.getOfflinePlayers()).map(org.bukkit.OfflinePlayer::getName)
                        .filter(n -> n != null && n.toLowerCase().startsWith(args[2].toLowerCase()))
                        .collect(Collectors.toList());
            }
            if (subcommand.equals("finalmsg") && sender.isOp()) {
                return HM.LuckyDemon.managers.FinalMessages.cases().stream()
                        .filter(s -> s.startsWith(args[2].toLowerCase())).collect(Collectors.toList());
            }
            if (subcommand.equals("creditos") && args[1].equalsIgnoreCase("prueba") && sender.isOp()) {
                return HM.LuckyDemon.utils.Credits.songs().stream().filter(s -> s.startsWith(args[2].toLowerCase()))
                        .collect(Collectors.toList());
            }

            // Comando mensaje - sugerir texto de ejemplo
            if (subcommand.equals("mensaje")) {
                return Arrays.asList("<texto>", "Mi", "mensaje", "personalizado");
            }
        }

        return completions;
    }

    /** Al inventario; lo que no cabe cae a sus pies. */
    private static void give(Player p, org.bukkit.inventory.ItemStack... items) {
        p.getInventory().addItem(items).values().forEach(rest -> p.getWorld().dropItem(p.getLocation(), rest));
    }
}
