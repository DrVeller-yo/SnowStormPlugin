package com.drveller.snowstorm;

import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class SnowStormPlugin extends JavaPlugin {

    private StormSettings settings;
    private StormService service;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        settings = new StormSettings();
        settings.load(getConfig());

        service = new StormService(this);
        getServer().getPluginManager().registerEvents(service, this);
        service.startTask();

        SnowCommand command = new SnowCommand(this);
        PluginCommand pluginCommand = getCommand("snowstorm");
        if (pluginCommand != null) {
            pluginCommand.setExecutor(command);
            pluginCommand.setTabCompleter(command);
        } else {
            getLogger().severe("Command 'snowstorm' is missing in plugin.yml.");
        }

        for (org.bukkit.entity.Player player : getServer().getOnlinePlayers()) {
            if (settings.enabled && settings.autoStart && settings.isWorldAllowed(player.getWorld().getName())) {
                service.setActive(player, true);
            }
        }

        getLogger().info("SnowStorm enabled. Storm is " + (settings.enabled ? "on" : "off") + ".");
    }

    @Override
    public void onDisable() {
        if (service != null) {
            service.stopTask();
            service.clear();
        }
    }

    public StormSettings getSettings() {
        return settings;
    }

    public StormService getService() {
        return service;
    }

    /**
     * Reads config.yml again and restarts the particle task.
     */
    public void reloadSettings() {
        reloadConfig();
        settings.load(getConfig());
        service.restartTask();
    }

    /**
     * Writes one storm value to config.yml and applies it.
     */
    public void saveSetting(String key, Object value) {
        getConfig().set(StormSettings.ROOT + key, value);
        saveConfig();
        reloadSettings();
    }
}
