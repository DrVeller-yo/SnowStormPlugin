package com.drveller.snowstorm;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Particle;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class SnowCommand implements CommandExecutor, TabCompleter {

    private static final String PREFIX = ChatColor.AQUA + "[SnowStorm] " + ChatColor.RESET;
    private static final List<String> SUBCOMMANDS = List.of("on", "off", "toggle", "status", "reload", "set");
    private static final List<String> KEYS = List.of(
            "enabled", "auto-start", "particle", "angle", "speed", "speed-variation",
            "vertical-drift", "radius", "min-height", "max-height", "count", "interval");

    private final SnowStormPlugin plugin;

    public SnowCommand(SnowStormPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            sendHelp(sender, label);
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "on", "off", "toggle" -> handleToggle(sender, sub, args);
            case "status" -> handleStatus(sender, args);
            case "reload" -> handleReload(sender);
            case "set" -> handleSet(sender, args);
            default -> sendHelp(sender, label);
        }
        return true;
    }

    private void handleToggle(CommandSender sender, String sub, String[] args) {
        Player target = resolveTarget(sender, args);
        if (target == null) {
            return;
        }
        boolean isSelf = sender instanceof Player self && self.getUniqueId().equals(target.getUniqueId());
        if (!isSelf && !requireAdmin(sender)) {
            return;
        }

        boolean next;
        if (sub.equals("toggle")) {
            next = plugin.getService().toggle(target);
        } else {
            next = sub.equals("on");
            plugin.getService().setActive(target, next);
        }

        String name = target.getName();
        if (next) {
            msg(sender, ChatColor.GREEN + "Метель включена для " + name + ".");
            if (!plugin.getSettings().enabled) {
                msg(sender, ChatColor.YELLOW + "Внимание: метель выключена глобально. Включите: /snowstorm set enabled true");
            } else if (!plugin.getSettings().isWorldAllowed(target.getWorld().getName())) {
                msg(sender, ChatColor.YELLOW + "Внимание: мир " + target.getWorld().getName() + " не указан в worlds. Снег в нем не появится.");
            }
        } else {
            msg(sender, ChatColor.GREEN + "Метель выключена для " + name + ".");
        }
    }

    private void handleStatus(CommandSender sender, String[] args) {
        StormSettings s = plugin.getSettings();

        Player target = null;
        if (args.length >= 2) {
            if (!requireAdmin(sender)) {
                return;
            }
            target = Bukkit.getPlayerExact(args[1]);
            if (target == null) {
                msg(sender, ChatColor.RED + "Игрок " + args[1] + " не найден.");
                return;
            }
        }

        if (target != null) {
            boolean on = plugin.getService().isActive(target);
            msg(sender, "Метель для " + target.getName() + ": " + (on ? ChatColor.GREEN + "вкл" : ChatColor.RED + "выкл"));
        }

        msg(sender, "Метель глобально: " + (s.enabled ? ChatColor.GREEN + "вкл" : ChatColor.RED + "выкл")
                + ChatColor.GRAY + " | " + ChatColor.RESET + "Автозапуск: " + (s.autoStart ? "да" : "нет")
                + ChatColor.GRAY + " | " + ChatColor.RESET + "Активных игроков: " + plugin.getService().activeCount());
        msg(sender, "angle=" + s.angle + ", speed=" + s.speed + ", speed-variation=" + s.speedVariation
                + ", vertical-drift=" + s.verticalDrift);
        msg(sender, "radius=" + s.radius + ", min-height=" + s.minHeight + ", max-height=" + s.maxHeight
                + ", count=" + s.count + ", interval=" + s.interval);
        msg(sender, "particle=" + s.particle + ", worlds=" + (s.worlds.isEmpty() ? "все" : String.join(", ", s.worlds)));
    }

    private void handleReload(CommandSender sender) {
        if (!requireAdmin(sender)) {
            return;
        }
        plugin.reloadSettings();
        msg(sender, ChatColor.GREEN + "Конфиг перезагружен. Метель глобально: "
                + (plugin.getSettings().enabled ? "вкл" : "выкл") + ".");
    }

    private void handleSet(CommandSender sender, String[] args) {
        if (!requireAdmin(sender)) {
            return;
        }
        if (args.length < 3) {
            msg(sender, ChatColor.RED + "Использование: /snowstorm set <ключ> <значение>");
            msg(sender, ChatColor.GRAY + "Ключи: " + String.join(", ", KEYS));
            return;
        }

        String key = args[1].toLowerCase(Locale.ROOT);
        String raw = args[2];
        StormSettings s = plugin.getSettings();

        try {
            Object value;
            switch (key) {
                case "enabled", "auto-start" -> {
                    Boolean parsed = parseBoolean(raw);
                    if (parsed == null) {
                        msg(sender, ChatColor.RED + key + " должен быть true или false.");
                        return;
                    }
                    value = parsed;
                }
                case "particle" -> {
                    Particle p = StormSettings.match(raw);
                    if (p == null) {
                        msg(sender, ChatColor.RED + "Частица '" + raw + "' не найдена или требует данные. Пример: SNOWFLAKE.");
                        return;
                    }
                    value = p.name();
                }
                case "angle" -> {
                    double v = Double.parseDouble(raw.replace(',', '.'));
                    v = ((v % 360.0) + 360.0) % 360.0;
                    value = v;
                }
                case "speed" -> value = requireRange(sender, key, Double.parseDouble(raw.replace(',', '.')), 0.0, 2.0);
                case "speed-variation" -> value = requireRange(sender, key, Double.parseDouble(raw.replace(',', '.')), 0.0, 1.0);
                case "vertical-drift" -> value = requireRange(sender, key, Double.parseDouble(raw.replace(',', '.')), -2.0, 2.0);
                case "radius" -> value = requireRange(sender, key, Double.parseDouble(raw.replace(',', '.')), 1.0, 64.0);
                case "min-height" -> {
                    double v = requireRange(sender, key, Double.parseDouble(raw.replace(',', '.')), -32.0, 64.0);
                    if (v >= s.maxHeight) {
                        msg(sender, ChatColor.RED + "min-height должен быть меньше max-height (" + s.maxHeight + ").");
                        return;
                    }
                    value = v;
                }
                case "max-height" -> {
                    double v = requireRange(sender, key, Double.parseDouble(raw.replace(',', '.')), -32.0, 64.0);
                    if (v <= s.minHeight) {
                        msg(sender, ChatColor.RED + "max-height должен быть больше min-height (" + s.minHeight + ").");
                        return;
                    }
                    value = v;
                }
                case "count" -> value = (int) requireRange(sender, key, Integer.parseInt(raw), 1, 500);
                case "interval" -> value = (int) requireRange(sender, key, Integer.parseInt(raw), 1, 100);
                default -> {
                    msg(sender, ChatColor.RED + "Неизвестный ключ '" + key + "'.");
                    msg(sender, ChatColor.GRAY + "Ключи: " + String.join(", ", KEYS));
                    return;
                }
            }

            plugin.saveSetting(key, value);
            msg(sender, ChatColor.GREEN + key + " = " + value + " (сохранено в config.yml)");
        } catch (RangeException ignored) {
            // The error message was already sent by requireRange.
        } catch (NumberFormatException e) {
            msg(sender, ChatColor.RED + "Значение '" + raw + "' для " + key + " должно быть числом.");
        }
    }

    /**
     * Returns the value if it is inside [min, max], or throws RangeException after a message.
     */
    private double requireRange(CommandSender sender, String key, double value, double min, double max) {
        if (Double.isNaN(value) || value < min || value > max) {
            msg(sender, ChatColor.RED + key + " должен быть в диапазоне от " + min + " до " + max + ".");
            throw new RangeException();
        }
        return value;
    }

    private Boolean parseBoolean(String raw) {
        String v = raw.toLowerCase(Locale.ROOT);
        if (v.equals("true") || v.equals("on") || v.equals("yes") || v.equals("да") || v.equals("вкл")) {
            return true;
        }
        if (v.equals("false") || v.equals("off") || v.equals("no") || v.equals("нет") || v.equals("выкл")) {
            return false;
        }
        return null;
    }

    private static final class RangeException extends RuntimeException {
        private RangeException() {
            super(null, null, false, false);
        }
    }

    /**
     * Finds the player from args[1]. Uses the sender when the argument is missing.
     */
    private Player resolveTarget(CommandSender sender, String[] args) {
        if (args.length >= 2) {
            Player target = Bukkit.getPlayerExact(args[1]);
            if (target == null) {
                msg(sender, ChatColor.RED + "Игрок " + args[1] + " не найден.");
            }
            return target;
        }
        if (sender instanceof Player player) {
            return player;
        }
        msg(sender, ChatColor.RED + "Из консоли укажите игрока: /snowstorm " + args[0] + " <игрок>");
        return null;
    }

    private boolean requireAdmin(CommandSender sender) {
        if (!sender.hasPermission("snowstorm.admin")) {
            msg(sender, ChatColor.RED + "Недостаточно прав.");
            return false;
        }
        return true;
    }

    private void sendHelp(CommandSender sender, String label) {
        msg(sender, "Команды SnowStorm:");
        msg(sender, ChatColor.GRAY + "/" + label + " on|off|toggle [игрок] " + ChatColor.RESET + "- включить, выключить или переключить метель.");
        msg(sender, ChatColor.GRAY + "/" + label + " status [игрок] " + ChatColor.RESET + "- показать состояние и настройки.");
        msg(sender, ChatColor.GRAY + "/" + label + " reload " + ChatColor.RESET + "- перечитать config.yml.");
        msg(sender, ChatColor.GRAY + "/" + label + " set <ключ> <значение> " + ChatColor.RESET + "- изменить настройку и сохранить.");
        msg(sender, ChatColor.GRAY + "Ключи: " + String.join(", ", KEYS));
    }

    private void msg(CommandSender sender, String text) {
        sender.sendMessage(PREFIX + text);
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> result = new ArrayList<>();
        String prefix = args[args.length - 1].toLowerCase(Locale.ROOT);

        if (args.length == 1) {
            for (String sub : SUBCOMMANDS) {
                if (sub.startsWith(prefix)) {
                    result.add(sub);
                }
            }
        } else if (args.length == 2) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            if (sub.equals("set")) {
                for (String key : KEYS) {
                    if (key.startsWith(prefix)) {
                        result.add(key);
                    }
                }
            } else if (sub.equals("on") || sub.equals("off") || sub.equals("toggle") || sub.equals("status")) {
                for (Player player : Bukkit.getOnlinePlayers()) {
                    if (player.getName().toLowerCase(Locale.ROOT).startsWith(prefix)) {
                        result.add(player.getName());
                    }
                }
            }
        } else if (args.length == 3 && args[0].equalsIgnoreCase("set")) {
            String key = args[1].toLowerCase(Locale.ROOT);
            if (key.equals("enabled") || key.equals("auto-start")) {
                result.add("true");
                result.add("false");
            } else if (key.equals("particle")) {
                result.add("SNOWFLAKE");
            }
        }
        return result;
    }
}
