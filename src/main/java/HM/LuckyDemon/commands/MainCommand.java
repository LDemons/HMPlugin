package HM.LuckyDemon.commands;

import HM.LuckyDemon.HMPlugin;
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

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label,
            @NotNull String[] args) {

        if (!(sender instanceof Player player)) {
            MessageUtils.send(sender, "<red>Solo jugadores pueden usar esto.");
            return true;
        }

        if (args.length == 0) {
            MessageUtils.send(player, "<gradient:gold:yellow><bold>═══ COMANDOS HM ═══</gradient>");
            MessageUtils.send(player, "<yellow>/hm day <white>- Muestra el día actual");
            MessageUtils.send(player, "<yellow>/hm day <numero> <white>- Cambia el día <gray>(Solo OP)");
            MessageUtils.send(player, "<yellow>/hm items <white>- Entrega ítems especiales <gray>(Solo OP)");
            MessageUtils.send(player,
                    "<yellow>/hm infernal <white>- Herramientas de netherite y armadura de Netherite Infernal <gray>(Solo OP)");
            MessageUtils.send(player,
                    "<yellow>/hm manzanas <white>- Super y Hyper Golden Apple + <gray>(Solo OP)");
            MessageUtils.send(player,
                    "<yellow>/hm recompensa <white>- 10 manzanas doradas a todos los conectados por haber ayudado <gray>(Solo OP)");
            MessageUtils.send(player, "<yellow>/hm awake <white>- Muestra tiempo sin dormir y riesgo de Phantoms");
            MessageUtils.send(player,
                    "<yellow>/hm netheriteArmor <white>- Obtener armadura completa de Netherite <gray>(Día 25-29, Solo OP)");
            MessageUtils.send(player,
                    "<yellow>/hm mensaje <1|2> <texto> <white>- Establece mensaje de muerte por vida");
            MessageUtils.send(player, "<yellow>/hm lives <white>- Muestra tus vidas restantes");
            MessageUtils.send(player,
                    "<yellow>/hm timers [on|off] <white>- Cuánto falta para el Wither, la TNT, la experiencia y el AFK");
            MessageUtils.send(player,
                    "<yellow>/hm resetlives <jugador> <white>- Restablece vidas de un jugador <gray>(Solo OP)");
            MessageUtils.send(player,
                    "<yellow>/hm addlife <jugador> <white>- Añade una vida a un jugador <gray>(Solo OP)");
            MessageUtils.send(player,
                    "<yellow>/hm reducestorm <horas> <white>- Reduce la duración de la tormenta <gray>(Solo OP)");
            MessageUtils.send(player,
                    "<yellow>/hm resetdifficulty <white>- Resetea la dificultad y el día <gray>(Solo OP)");
            MessageUtils.send(player,
                    "<yellow>/hm resethealth <white>- Resetea tu vida a 10 corazones <gray>(Solo OP)");
            MessageUtils.send(player,
                    "<yellow>/hm beginning [tp] <white>- Dónde está el portal a The Beginning <gray>(Solo OP)");
            MessageUtils.send(player,
                    "<yellow>/hm labyrinth [tp|entrar] <white>- Dónde está el portal a The Labyrinth <gray>(Solo OP)");
            MessageUtils.send(player,
                    "<yellow>/hm slimes <white>- Empieza una lluvia de slimes <gray>(Dia 70+, Solo OP)");
            MessageUtils.send(player, "<yellow>/hm modulo <white>- Crea un Modulo de la Muerte <gray>(Solo OP)");
            MessageUtils.send(player,
                    "<yellow>/hm participantes [add|quitar <jugador>] <white>- Jugadores que cuentan para el final <gray>(Solo OP)");
            MessageUtils.send(player,
                    "<yellow>/hm rango <pipol|mod|admin|quitar> <jugador> <white>- Prefijo en el tab y el chat <gray>(Solo OP)");
            MessageUtils.send(player,
                    "<yellow>/hm creditos [prueba] [cancion] | parar <white>- Lanza los créditos finales; prueba = con 10 jugadores inventados <gray>(Solo OP)");
            MessageUtils.send(player,
                    "<yellow>/hm evento [id|forzar|parar] <white>- Lanza un evento de dificultad (al azar o ese; forzar = como uno natural del dia) o acaba los activos <gray>(Solo OP)");
            return true;
        }

        if (args[0].equalsIgnoreCase("evento")) {
            if (!player.isOp()) {
                MessageUtils.send(player, "<red>No tienes permisos.");
                return true;
            }
            HM.LuckyDemon.hmevent.EventManager events = HM.LuckyDemon.hmevent.EventManager.get();
            if (args.length > 1 && args[1].equalsIgnoreCase("parar")) {
                events.cancelAll();
                return true;
            }
            if (args.length > 1 && args[1].equalsIgnoreCase("forzar")) {
                String error = events.launchForced();
                if (error != null) MessageUtils.send(player, "<red>" + error);
                return true;
            }
            String error = events.launchManual(args.length > 1 ? args[1] : null);
            if (error != null) MessageUtils.send(player, "<red>" + error);
            return true;
        }

        if (args[0].equalsIgnoreCase("beginning")) {
            if (!player.isOp()) {
                MessageUtils.send(player, "<red>No tienes permisos.");
                return true;
            }
            HM.LuckyDemon.beginning.BeginningManager bm = HM.LuckyDemon.HMPlugin.getInstance().getBeginningManager();
            if (args.length > 1 && (args[1].equalsIgnoreCase("bendicion") || args[1].equalsIgnoreCase("maldicion"))) {
                Player target = args.length > 2 ? org.bukkit.Bukkit.getPlayer(args[2]) : null;
                if (target == null) {
                    MessageUtils.send(player, "<red>Uso: /hm beginning " + args[1].toLowerCase() + " <jugador conectado>");
                } else if (args[1].equalsIgnoreCase("bendicion")) {
                    bm.bless(target);
                } else {
                    bm.curse(target);
                }
                return true;
            }
            org.bukkit.Location portal = bm.getOverworldPortal();
            if (portal == null) {
                MessageUtils.send(player, "<red>The Beginning todavía no existe (aparece el día "
                        + HM.LuckyDemon.beginning.BeginningManager.CREATE_DAY + ").");
                return true;
            }
            if (args.length > 1 && args[1].equalsIgnoreCase("tp")) {
                player.teleport(portal);
            }
            String estado = bm.isClosed() ? "<red>cerrado (Death Train)"
                    : GameManager.getInstance().getDay() < HM.LuckyDemon.beginning.BeginningManager.ENTER_DAY
                            ? "<red>se entra el día " + HM.LuckyDemon.beginning.BeginningManager.ENTER_DAY
                            : "<green>abierto";
            MessageUtils.send(player, "<light_purple>Portal a The Beginning: <white>" + portal.getBlockX() + " "
                    + portal.getBlockY() + " " + portal.getBlockZ() + " <gray>(" + estado + "<gray>)");
            return true;
        }

        if (args[0].equalsIgnoreCase("labyrinth")) {
            if (!player.isOp()) {
                MessageUtils.send(player, "<red>No tienes permisos.");
                return true;
            }
            HM.LuckyDemon.labyrinth.LabyrinthManager lm = HM.LuckyDemon.HMPlugin.getInstance().getLabyrinthManager();
            org.bukkit.Location portal = lm.getNetherPortal();
            if (portal == null) {
                MessageUtils.send(player, "<red>The Labyrinth todavía no existe (aparece el día "
                        + HM.LuckyDemon.labyrinth.LabyrinthManager.DAY + ").");
                return true;
            }
            if (args.length > 1 && args[1].equalsIgnoreCase("tp")) player.teleport(portal);
            if (args.length > 1 && args[1].equalsIgnoreCase("entrar")) player.teleport(lm.arrival());
            MessageUtils.send(player, "<dark_green>Portal a The Labyrinth (techo del Nether): <white>" + portal.getBlockX()
                    + " " + portal.getBlockY() + " " + portal.getBlockZ());
            return true;
        }

        if (args[0].equalsIgnoreCase("infernal")) {
            if (!player.isOp()) {
                MessageUtils.send(player, "<red>No tienes permisos.");
                return true;
            }
            // Herramientas de netherite irrompibles (como las del cofre de The Beginning) y la Netherite Infernal
            for (org.bukkit.Material tool : new org.bukkit.Material[] { org.bukkit.Material.NETHERITE_SWORD,
                    org.bukkit.Material.NETHERITE_PICKAXE, org.bukkit.Material.NETHERITE_AXE,
                    org.bukkit.Material.NETHERITE_SHOVEL, org.bukkit.Material.NETHERITE_HOE }) {
                org.bukkit.inventory.ItemStack item = new org.bukkit.inventory.ItemStack(tool);
                item.editMeta(meta -> meta.setUnbreakable(true));
                player.getInventory().addItem(item);
            }
            player.getInventory().addItem(HMItems.craftInfernalHelmet(), HMItems.craftInfernalChestplate(),
                    HMItems.craftInfernalLeggings(), HMItems.craftInfernalBoots());
            MessageUtils.send(player, "<green>Herramientas de netherite y armadura de Netherite Infernal entregadas.");
            return true;
        }

        if (args[0].equalsIgnoreCase("timers")) {
            if (args.length >= 2 && (args[1].equalsIgnoreCase("on") || args[1].equalsIgnoreCase("off"))) {
                boolean on = args[1].equalsIgnoreCase("on");
                HM.LuckyDemon.utils.TimerBoard.set(player, on);
                MessageUtils.send(player, on ? "<green>Contador de temporizadores activado."
                        : "<gray>Contador de temporizadores desactivado.");
                return true;
            }
            List<HM.LuckyDemon.utils.TimerBoard.Line> lines = HM.LuckyDemon.utils.TimerBoard.lines(player);
            if (lines.isEmpty()) {
                MessageUtils.send(player, "<gray>Todavía no tienes temporizadores (empiezan el día 60).");
                return true;
            }
            MessageUtils.send(player, "<dark_red><bold>Temporizadores");
            for (HM.LuckyDemon.utils.TimerBoard.Line line : lines) {
                player.sendMessage(net.kyori.adventure.text.Component.text(line.name() + ": ", line.color())
                        .append(net.kyori.adventure.text.Component.text(line.value(),
                                net.kyori.adventure.text.format.NamedTextColor.WHITE)));
            }
            return true;
        }

        if (args[0].equalsIgnoreCase("modulo")) {
            if (!player.isOp()) {
                MessageUtils.send(player, "<red>No tienes permisos.");
                return true;
            }
            HMPlugin.getInstance().getDifficultyManager().spawnDeathModule(player.getLocation());
            return true;
        }

        if (args[0].equalsIgnoreCase("slimes")) {
            if (!player.isOp()) {
                MessageUtils.send(player, "<red>No tienes permisos.");
                return true;
            }
            HM.LuckyDemon.events.Day70Listener.startSlimeRain(); // solo llueven desde el dia 70
            return true;
        }

        if (args[0].equalsIgnoreCase("arena")) {
            if (!player.isOp()) {
                MessageUtils.send(player, "<red>No tienes permisos.");
                return true;
            }
            HM.LuckyDemon.events.Day70Listener.sandChunk(player); // para probar el chunk a arena del 70
            return true;
        }

        if (args[0].equalsIgnoreCase("manzanas")) {
            if (!player.isOp()) {
                MessageUtils.send(player, "<red>No tienes permisos.");
                return true;
            }
            player.getInventory().addItem(HMItems.createSuperGoldenApple(), HMItems.createHyperGoldenApple());
            MessageUtils.send(player, "<green>Super y Hyper Golden Apple + entregadas.");
            return true;
        }

        // Recompensa por ayudar: 10 manzanas doradas normales a cada conectado; lo que no cabe cae a sus pies
        if (args[0].equalsIgnoreCase("recompensa")) {
            if (!player.isOp()) {
                MessageUtils.send(player, "<red>No tienes permisos.");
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
            if (!player.isOp()) {
                MessageUtils.send(player, "<red>No tienes permisos.");
                return true;
            }
            HM.LuckyDemon.managers.StatsManager.get().saveAll();
            MessageUtils.send(player, "<green>Stats guardadas en plugins/HMPlugin/stats.yml");
            return true;
        }

        if (args[0].equalsIgnoreCase("creditos")) {
            if (!player.isOp()) {
                MessageUtils.send(player, "<red>No tienes permisos.");
                return true;
            }
            if (args.length > 1 && args[1].equalsIgnoreCase("parar")) {
                HM.LuckyDemon.utils.Credits.stop();
                MessageUtils.send(player, "<yellow>Créditos parados.");
                return true;
            }
            boolean test = args.length > 1 && args[1].equalsIgnoreCase("prueba");
            int at = test ? 2 : 1;
            String song = args.length > at ? args[at].toLowerCase() : HM.LuckyDemon.utils.Credits.DEFAULT_SONG;
            if (!HM.LuckyDemon.utils.Credits.start(song, test)) {
                MessageUtils.send(player, "<red>No hay canción \"" + song + "\". Disponibles: "
                        + HM.LuckyDemon.utils.Credits.songs() + " <gray>(.ogg en plugins/HMPlugin/creditos, reiniciar al cambiarlos)");
            }
            return true;
        }

        if (args[0].equalsIgnoreCase("rango")) {
            if (!player.isOp()) {
                MessageUtils.send(player, "<red>No tienes permisos.");
                return true;
            }
            String rank = args.length >= 3 ? args[1].toLowerCase() : "";
            if (!rank.equals("quitar") && !HM.LuckyDemon.managers.ScoreboardManager.RANKS.contains(rank)) {
                MessageUtils.send(player, "<yellow>Uso: /hm rango <pipol|mod|admin|regalito|quitar> <jugador>");
                return true;
            }
            org.bukkit.OfflinePlayer target = Bukkit.getOfflinePlayerIfCached(args[2]);
            if (target == null) {
                MessageUtils.send(player, "<red>Ese jugador tiene que haber entrado al server al menos una vez.");
                return true;
            }
            boolean remove = rank.equals("quitar");
            HM.LuckyDemon.managers.ScoreboardManager.setRank(target, remove ? null : rank);
            MessageUtils.send(player, "<green>" + target.getName()
                    + (remove ? " ya no tiene rango." : " ahora tiene el rango " + rank.toUpperCase() + "."));
            return true;
        }

        if (args[0].equalsIgnoreCase("participantes")) {
            if (!player.isOp()) {
                MessageUtils.send(player, "<red>No tienes permisos.");
                return true;
            }
            if (args.length >= 3 && (args[1].equalsIgnoreCase("add") || args[1].equalsIgnoreCase("quitar"))) {
                org.bukkit.OfflinePlayer target = Bukkit.getOfflinePlayerIfCached(args[2]);
                if (target == null) {
                    MessageUtils.send(player, "<red>Ese jugador tiene que haber entrado al server al menos una vez.");
                    return true;
                }
                boolean add = args[1].equalsIgnoreCase("add");
                boolean changed = add ? HM.LuckyDemon.managers.Participants.add(target)
                        : HM.LuckyDemon.managers.Participants.remove(target);
                MessageUtils.send(player, !changed ? "<yellow>" + target.getName() + (add ? " ya estaba" : " no estaba") + " en la lista."
                        : "<green>" + target.getName() + (add ? " agregado a" : " quitado de") + " los participantes.");
                return true;
            }
            if (args.length > 1) {
                MessageUtils.send(player, "<yellow>Uso: /hm participantes [add|quitar <jugador>]");
                return true;
            }
            List<org.bukkit.OfflinePlayer> all = HM.LuckyDemon.managers.Participants.all();
            if (HM.LuckyDemon.HMPlugin.getInstance().getConfig().getStringList("participants").isEmpty())
                MessageUtils.send(player, "<yellow>La lista está vacía: mientras tanto cuentan todos los que entraron alguna vez.");
            MessageUtils.send(player, "<gold>Participantes con vidas: <white>" + HM.LuckyDemon.managers.Participants.alive().size()
                    + "<gray>/" + all.size());
            for (org.bukkit.OfflinePlayer p : all) {
                int l = HM.LuckyDemon.managers.Participants.lives(p);
                MessageUtils.send(player, (l <= 0 ? "<dark_gray>☠ <gray><strikethrough>" : (l >= 3 ? "<green>" : l == 2 ? "<yellow>" : "<red>")
                        + "❤".repeat(l) + " <white>") + p.getName());
            }
            return true;
        }

        if (args[0].equalsIgnoreCase("celestial")) {
            if (!player.isOp()) {
                MessageUtils.send(player, "<red>No tienes permisos.");
                return true;
            }
            if (args.length < 2 || !args[1].equalsIgnoreCase("add") && !args[1].equalsIgnoreCase("remove")) {
                MessageUtils.send(player, "<red>Uso: /hm celestial <add|remove> [jugador]");
                return true;
            }
            Player target = args.length > 2 ? Bukkit.getPlayerExact(args[2]) : player;
            if (target == null) {
                MessageUtils.send(player, "<red>Ese jugador no está conectado.");
                return true;
            }
            MessageUtils.send(player, args[1].equalsIgnoreCase("add")
                    ? HM.LuckyDemon.events.CelestialLifeListener.add(target)
                    : HM.LuckyDemon.events.CelestialLifeListener.remove(target));
            return true;
        }

        // Medallas de Superviviente para repartir: por defecto una por jugador conectado con vidas
        if (args[0].equalsIgnoreCase("corazones")) {
            if (!player.isOp()) {
                MessageUtils.send(player, "<red>No tienes permisos.");
                return true;
            }
            Player target = args.length > 1 ? Bukkit.getPlayerExact(args[1]) : player;
            if (target == null) {
                MessageUtils.send(player, "<red>Ese jugador no está conectado.");
                return true;
            }
            HM.LuckyDemon.hmevent.EventPenalty.clear(target);
            MessageUtils.send(player, "<green>Corazones de eventos devueltos a " + target.getName() + ".");
            return true;
        }

        if (args[0].equalsIgnoreCase("medallas")) {
            if (!player.isOp()) {
                MessageUtils.send(player, "<red>No tienes permisos.");
                return true;
            }
            int amount;
            try {
                amount = args.length > 1 ? Integer.parseInt(args[1])
                        : (int) org.bukkit.Bukkit.getOnlinePlayers().stream()
                                .filter(p -> HM.LuckyDemon.managers.LivesManager.getInstance().getLives(p) > 0).count();
            } catch (NumberFormatException ex) {
                MessageUtils.send(player, "<red>Uso: /hm medallas [cantidad]");
                return true;
            }
            amount = Math.max(1, Math.min(amount, 64));
            for (int i = 0; i < amount; i++) {
                player.getInventory().addItem(HMItems.createSurvivorMedal()).values()
                        .forEach(rest -> player.getWorld().dropItem(player.getLocation(), rest));
            }
            MessageUtils.send(player, "<green>" + amount + " Medalla(s) de Superviviente entregadas.");
            return true;
        }

        if (args[0].equalsIgnoreCase("items")) {
            if (!player.isOp()) {
                MessageUtils.send(player, "<red>No tienes permisos.");
                return true;
            }

            player.getInventory().addItem(HMItems.createLifeOrb());
            player.getInventory().addItem(HMItems.createEndRelic());
            player.getInventory().addItem(HMItems.createBeginningRelic());
            player.getInventory().addItem(HMItems.createInfernalNetherite().asQuantity(8));
            player.getInventory().addItem(HMItems.createEnchantedTnt().asQuantity(8)); // para probar la Antibombas
            player.getInventory().addItem(HMItems.createLabyrinthTotem(), HMItems.createLabyrinthTotem());
            player.getInventory().addItem(HMItems.createEternalApple());

            MessageUtils.send(player, "<green>¡Ítems entregados! Revisa tu inventario.");
            return true;
        }

        if (args[0].equalsIgnoreCase("day")) {
            if (args.length == 1) {
                GameManager.getInstance().showInfo(player);
                return true;
            }

            if (args.length == 2) {
                if (!player.isOp()) {
                    MessageUtils.send(player, "<red>No tienes permisos para cambiar el día.");
                    return true;
                }
                try {
                    int newDay = Integer.parseInt(args[1]);
                    GameManager.getInstance().setDay(newDay);
                    MessageUtils.send(player, "<green>Día actualizado correctamente a " + newDay);
                } catch (NumberFormatException e) {
                    MessageUtils.send(player, "<red>El día debe ser un número válido.");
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

            MessageUtils.send(player, "<gradient:aqua:blue><bold>TIEMPO DESPIERTO</gradient> <gray>» <white>"
                    + String.format("%.1f", minecraftDays) + " días MC");
            MessageUtils.send(player, dangerColor + dangerLevel);

            if (days > 0) {
                MessageUtils.send(player, "<gray>Tiempo real: <yellow>"
                        + String.format("%dd %dh %dm %ds", days, hours, minutes, seconds));
            } else if (hours > 0) {
                MessageUtils.send(player,
                        "<gray>Tiempo real: <yellow>" + String.format("%dh %dm %ds", hours, minutes, seconds));
            } else if (minutes > 0) {
                MessageUtils.send(player, "<gray>Tiempo real: <yellow>" + String.format("%dm %ds", minutes, seconds));
            } else {
                MessageUtils.send(player, "<gray>Tiempo real: <yellow>" + seconds + "s");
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

                MessageUtils.send(player, "<gradient:gold:yellow><bold>═══ TUS MENSAJES DE MUERTE ═══</gradient>");
                MessageUtils.send(player, "<red>❤❤<dark_gray>❤ <gray>(Primera vida perdida):");
                if (msg1 != null && !msg1.isEmpty()) {
                    MessageUtils.send(player, "  <white>" + msg1);
                } else {
                    MessageUtils.send(player, "  <gray><italic>No configurado");
                }

                MessageUtils.send(player, "<red>❤<dark_gray>❤❤ <gray>(Segunda vida perdida):");
                if (msg2 != null && !msg2.isEmpty()) {
                    MessageUtils.send(player, "  <white>" + msg2);
                } else {
                    MessageUtils.send(player, "  <gray><italic>No configurado");
                }

                MessageUtils.send(player, "<dark_gray>❤❤❤ <gray>(Tercera vida perdida):");
                MessageUtils.send(player, "  <dark_red><italic>Este es tu final... no hay vuelta atrás.");
                MessageUtils.send(player, "");
                MessageUtils.send(player, "<yellow>Usa: /hm mensaje <1|2> <texto> para configurar");
                return true;
            }

            // Configurar mensaje específico
            if (args.length < 3) {
                MessageUtils.send(player, "<red>Usa: /hm mensaje <1|2> <texto>");
                MessageUtils.send(player, "<gray>Ejemplo: /hm mensaje 1 Mi primer error...");
                return true;
            }

            int lifeNumber;
            try {
                lifeNumber = Integer.parseInt(args[1]);
            } catch (NumberFormatException e) {
                MessageUtils.send(player, "<red>El número de vida debe ser 1 o 2");
                return true;
            }

            if (lifeNumber != 1 && lifeNumber != 2) {
                MessageUtils.send(player, "<red>Solo puedes configurar mensajes para la vida 1 o 2");
                MessageUtils.send(player, "<gray>La tercera vida tiene un mensaje predeterminado");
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
                MessageUtils.send(player, "<red>El mensaje es demasiado largo (máximo 100 caracteres).");
                return true;
            }

            // Se muestra a todos con MiniMessage: escapar para que el jugador no meta clicks, lineas falsas, etc.
            customMessage = net.kyori.adventure.text.minimessage.MiniMessage.miniMessage().escapeTags(customMessage);

            String configPath = "death_messages." + player.getUniqueId().toString() + ".life" + lifeNumber;
            HMPlugin.getInstance().getConfig().set(configPath, customMessage);
            HMPlugin.getInstance().saveConfig();

            MessageUtils.send(player, "<green>¡Mensaje de vida " + lifeNumber + " guardado!");
            MessageUtils.send(player, "<yellow>Vista previa: <white>" + customMessage);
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

            MessageUtils.send(player, "<gradient:red:gold><bold>VIDAS</gradient> <gray>» " + livesBar + " <yellow>"
                    + lives + "/" + maxLives);
            return true;
        }

        if (args[0].equalsIgnoreCase("resetlives")) {
            if (!player.isOp()) {
                MessageUtils.send(player, "<red>No tienes permisos.");
                return true;
            }

            if (args.length < 2) {
                MessageUtils.send(player, "<yellow>Usa: /hm resetlives <jugador>");
                return true;
            }

            // Tambien desconectados: sin vidas no pueden entrar hasta que se les restablezcan
            org.bukkit.OfflinePlayer target = Bukkit.getOfflinePlayerIfCached(args[1]);
            if (target == null) {
                MessageUtils.send(player, "<red>Jugador no encontrado.");
                return true;
            }

            HM.LuckyDemon.managers.LivesManager livesManager = HM.LuckyDemon.managers.LivesManager.getInstance();
            livesManager.resetLives(target);

            MessageUtils.send(player,
                    "<green>Vidas de " + target.getName() + " restablecidas a " + livesManager.getMaxLives());
            if (target.getPlayer() != null) {
                MessageUtils.send(target.getPlayer(), "<green>¡Tus vidas han sido restablecidas!");
            }
            return true;
        }

        if (args[0].equalsIgnoreCase("addlife")) {
            if (!player.isOp()) {
                MessageUtils.send(player, "<red>No tienes permisos.");
                return true;
            }

            if (args.length < 2) {
                MessageUtils.send(player, "<yellow>Usa: /hm addlife <jugador>");
                return true;
            }

            Player target = Bukkit.getPlayer(args[1]);
            if (target == null) {
                MessageUtils.send(player, "<red>Jugador no encontrado.");
                return true;
            }

            HM.LuckyDemon.managers.LivesManager livesManager = HM.LuckyDemon.managers.LivesManager.getInstance();
            int newLives = livesManager.addLife(target);

            MessageUtils.send(player, "<green>Vida añadida a " + target.getName() + ". Ahora tiene " + newLives + "/"
                    + livesManager.getMaxLives() + " vidas");
            MessageUtils.send(target, "<green>¡Te han dado una vida extra! Ahora tienes " + newLives + " vidas.");
            return true;
        }

        if (args[0].equalsIgnoreCase("reducestorm")) {
            if (!player.isOp()) {
                MessageUtils.send(player, "<red>No tienes permisos.");
                return true;
            }

            if (args.length < 2) {
                MessageUtils.send(player, "<yellow>Usa: /hm reducestorm <horas>");
                return true;
            }

            try {
                double stormHours = Double.parseDouble(args[1]);
                int ticksToReduce = (int) (stormHours * 3600 * 20);

                if (Bukkit.getWorlds().get(0).hasStorm()) {
                    int currentDuration = Bukkit.getWorlds().get(0).getWeatherDuration();
                    int newDuration = Math.max(0, currentDuration - ticksToReduce);
                    Bukkit.getWorlds().get(0).setWeatherDuration(newDuration);

                    double remainingHours = newDuration / 20.0 / 3600.0;
                    MessageUtils.send(player, "<green>Tormenta reducida en " + stormHours + " horas. Tiempo restante: "
                            + String.format("%.1f", remainingHours) + " horas");
                    Bukkit.broadcast(MessageUtils
                            .format("<blue>⛈ La tormenta ha sido reducida en <bold>" + stormHours + " horas"));
                } else {
                    MessageUtils.send(player, "<red>No hay ninguna tormenta activa.");
                }
            } catch (NumberFormatException e) {
                MessageUtils.send(player, "<red>Debes especificar un número válido de horas.");
            }
            return true;
        }

        if (args[0].equalsIgnoreCase("resetdifficulty")) {
            if (!player.isOp()) {
                MessageUtils.send(player, "<red>No tienes permisos.");
                return true;
            }

            // Resetear tanto el GameManager como el DifficultyManager
            GameManager.getInstance().reset();
            MessageUtils.send(player, "<green>¡Dificultad y día reseteados a 0!");
            return true;
        }

        if (args[0].equalsIgnoreCase("resethealth")) {
            if (!player.isOp()) {
                MessageUtils.send(player, "<red>No tienes permisos.");
                return true;
            }

            // Resetear vida a 20 (10 corazones)
            org.bukkit.attribute.AttributeInstance maxHealth = player
                    .getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH);
            if (maxHealth != null) {
                // Remover todos los modificadores
                java.util.ArrayList<org.bukkit.attribute.AttributeModifier> modifiers = new java.util.ArrayList<>(
                        maxHealth.getModifiers());
                for (org.bukkit.attribute.AttributeModifier mod : modifiers) {
                    maxHealth.removeModifier(mod);
                }

                // Resetear a 20 (10 corazones)
                maxHealth.setBaseValue(20.0);
                player.setHealth(20.0);

                // Permitir comer otra vez la Hyper Golden Apple
                player.getPersistentDataContainer().remove(
                        new org.bukkit.NamespacedKey(HMPlugin.getInstance(), "hyper_apple_eaten"));

                MessageUtils.send(player, "<green>✓ Vida reseteada a 10 corazones (20 HP)");
                MessageUtils.send(player, "<yellow>Reconéctate para que se vuelva a aplicar la vida del día 40.");
                player.playSound(player.getLocation(), org.bukkit.Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.0f);
            } else {
                MessageUtils.send(player, "<red>Error al resetear la vida.");
            }
            return true;
        }

        if (args[0].equalsIgnoreCase("netheriteArmor")) {
            if (!player.isOp()) {
                MessageUtils.send(player, "<red>No tienes permisos.");
                return true;
            }

            // SIN RESTRICCIÓN DE DÍA - Comando OP puede usarse siempre

            // Crear las 4 piezas de armadura de netherite especial
            org.bukkit.inventory.ItemStack helmet = createSpecialNetheriteArmor(org.bukkit.Material.NETHERITE_HELMET,
                    "Casco Infernal");
            org.bukkit.inventory.ItemStack chestplate = createSpecialNetheriteArmor(
                    org.bukkit.Material.NETHERITE_CHESTPLATE, "Pechera Infernal");
            org.bukkit.inventory.ItemStack leggings = createSpecialNetheriteArmor(
                    org.bukkit.Material.NETHERITE_LEGGINGS, "Pantalones Infernales");
            org.bukkit.inventory.ItemStack boots = createSpecialNetheriteArmor(org.bukkit.Material.NETHERITE_BOOTS,
                    "Botas Infernales");

            // Agregar al inventario
            player.getInventory().addItem(helmet);
            player.getInventory().addItem(chestplate);
            player.getInventory().addItem(leggings);
            player.getInventory().addItem(boots);

            MessageUtils.send(player,
                    "<gradient:dark_purple:light_purple><bold>¡Armadura de Netherite Infernal entregada!</gradient>");
            MessageUtils.send(player, "<gray>Revisa tu inventario. La armadura es <dark_purple>irrompible<gray>.");
            player.playSound(player.getLocation(), org.bukkit.Sound.BLOCK_ANVIL_USE, 1.0f, 1.0f);
            return true;
        }

        if (args[0].equalsIgnoreCase("finalmsg")) {
            if (!player.isOp()) {
                MessageUtils.send(player, "<red>No tienes permisos.");
                return true;
            }

            if (args.length < 2) {
                // Mostrar todos los mensajes finales configurados
                MessageUtils.send(player, "<gradient:dark_red:red><bold>═══ MENSAJES FINALES ═══</gradient>");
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
                            MessageUtils.send(player, "<dark_red>" + playerName + "<gray>: <white>" + finalMsg);
                        }
                    }
                }
                MessageUtils.send(player, "");
                MessageUtils.send(player, "<yellow>Usa: /hm finalmsg <jugador> [caso] <texto|borrar>");
                return true;
            }

            Player target = Bukkit.getPlayer(args[1]);
            org.bukkit.OfflinePlayer offlineTarget = target != null ? target : Bukkit.getOfflinePlayer(args[1]);
            String targetName = offlineTarget.getName() != null ? offlineTarget.getName() : args[1];

            if (args.length < 3) {
                // Mostrar el mensaje normal y los de cada caso
                String finalMsg = HM.LuckyDemon.managers.FinalMessages.get(offlineTarget, "normal");
                MessageUtils.send(player, "<dark_red>Mensaje final de " + targetName + "<gray>: <white>"
                        + (finalMsg != null ? finalMsg : "<yellow>(ninguno)"));
                HM.LuckyDemon.managers.FinalMessages.special(offlineTarget).forEach((c, t) ->
                        MessageUtils.send(player, "<gray>  " + c + ": <white>" + t));
                MessageUtils.send(player, "<gray>Usa: /hm finalmsg " + targetName + " [caso] <texto|borrar>");
                return true;
            }

            // Sin caso valido delante, todo es el texto normal (como antes)
            boolean hasCase = args.length >= 4 && HM.LuckyDemon.managers.FinalMessages.isCase(args[2]);
            String caso = hasCase ? args[2].toLowerCase() : "normal";
            String finalMessage = String.join(" ", Arrays.copyOfRange(args, hasCase ? 3 : 2, args.length));

            if (finalMessage.equalsIgnoreCase("borrar")) {
                HM.LuckyDemon.managers.FinalMessages.set(offlineTarget, caso, null);
                MessageUtils.send(player, "<green>Mensaje final de <dark_red>" + targetName + "<green> (" + caso + ") borrado.");
                return true;
            }
            HM.LuckyDemon.managers.FinalMessages.set(offlineTarget, caso, finalMessage);
            MessageUtils.send(player, "<green>¡Mensaje final de <dark_red>" + targetName + "<green> (" + caso + ") configurado!");
            MessageUtils.send(player, "<gray>Vista previa: <white><italic>\"" + finalMessage + "\"");
            return true;
        }

        MessageUtils.send(player, "<yellow>Comando desconocido. Usa: /hm para ver la lista de comandos.");
        return true;
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label,
            @NotNull String[] args) {
        List<String> completions = new ArrayList<>();

        if (args.length == 1) {
            // Sugerir subcomandos principales
            List<String> subcommands = Arrays.asList("day", "items", "awake", "mensaje", "lives", "resetlives",
                    "addlife", "reducestorm", "resetdifficulty", "resethealth", "netheriteArmor", "finalmsg",
                    "beginning", "labyrinth", "evento", "infernal", "manzanas", "recompensa", "medallas", "corazones", "celestial", "timers", "slimes", "arena", "modulo", "stats", "participantes", "rango", "creditos");
            return subcommands.stream()
                    .filter(sub -> sub.toLowerCase().startsWith(args[0].toLowerCase()))
                    .collect(Collectors.toList());
        }

        if (args.length == 2) {
            String subcommand = args[0].toLowerCase();
            if (subcommand.equals("evento")) {
                List<String> ids = new ArrayList<>(HM.LuckyDemon.hmevent.EventManager.get().ids());
                ids.add("parar");
                ids.add("forzar");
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
            if (subcommand.equals("resetlives") || subcommand.equals("addlife") || subcommand.equals("corazones")) {
                return Bukkit.getOnlinePlayers().stream()
                        .map(Player::getName)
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

            if (subcommand.equals("celestial") && sender.isOp()) {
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

    /**
     * Crear pieza de armadura de Netherite especial (irrompible)
     */
    private org.bukkit.inventory.ItemStack createSpecialNetheriteArmor(org.bukkit.Material material,
            String displayName) {
        org.bukkit.inventory.ItemStack armor = new org.bukkit.inventory.ItemStack(material);
        org.bukkit.inventory.meta.ItemMeta meta = armor.getItemMeta();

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
}
