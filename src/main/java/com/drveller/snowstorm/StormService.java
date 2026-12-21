package com.drveller.snowstorm;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Spawns snow particles around every player that has the storm enabled.
 */
public final class StormService implements Listener {

    private final SnowStormPlugin plugin;
    private final Set<UUID> active = new HashSet<>();
    private BukkitTask task;

    public StormService(SnowStormPlugin plugin) {
        this.plugin = plugin;
    }

    public void startTask() {
        stopTask();
        StormSettings settings = plugin.getSettings();
        int interval = Math.max(1, settings.interval);
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, interval, interval);
    }

    public void stopTask() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    public void restartTask() {
        startTask();
    }

    public boolean isActive(Player player) {
        return active.contains(player.getUniqueId());
    }

    public void setActive(Player player, boolean state) {
        if (state) {
            active.add(player.getUniqueId());
        } else {
            active.remove(player.getUniqueId());
        }
    }

    public boolean toggle(Player player) {
        boolean next = !isActive(player);
        setActive(player, next);
        return next;
    }

    public int activeCount() {
        return active.size();
    }

    public void clear() {
        active.clear();
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        StormSettings settings = plugin.getSettings();
        Player player = event.getPlayer();
        if (settings.enabled && settings.autoStart && settings.isWorldAllowed(player.getWorld().getName())) {
            active.add(player.getUniqueId());
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        active.remove(event.getPlayer().getUniqueId());
    }

    private void tick() {
        StormSettings settings = plugin.getSettings();
        if (!settings.enabled || settings.count <= 0) {
            return;
        }

        Particle particle = settings.resolveParticle();
        double radius = Math.max(0.5, settings.radius);
        double angleRad = Math.toRadians(settings.angle);
        double dirX = Math.cos(angleRad);
        double dirZ = Math.sin(angleRad);
        double minY = Math.min(settings.minHeight, settings.maxHeight);
        double maxY = Math.max(settings.minHeight, settings.maxHeight);
        double speed = Math.max(0.0, settings.speed);
        double variation = StormSettings.clamp(settings.speedVariation, 0.0, 1.0);
        double drift = settings.verticalDrift;

        ThreadLocalRandom random = ThreadLocalRandom.current();

        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!active.contains(player.getUniqueId())) {
                continue;
            }
            if (!settings.isWorldAllowed(player.getWorld().getName())) {
                continue;
            }

            Location base = player.getLocation();
            for (int i = 0; i < settings.count; i++) {
                // Uniform random point in a disk around the player.
                double distance = radius * Math.sqrt(random.nextDouble());
                double theta = random.nextDouble() * Math.PI * 2.0;
                double x = base.getX() + Math.cos(theta) * distance;
                double z = base.getZ() + Math.sin(theta) * distance;
                double y = base.getY() + minY + random.nextDouble() * (maxY - minY);

                // Random speed factor in [1 - variation, 1 + variation].
                double factor = 1.0 + (random.nextDouble() * 2.0 - 1.0) * variation;
                double particleSpeed = speed * factor;

                // count = 0: the offset is used as the velocity vector, extra scales it.
                double vx = dirX * particleSpeed;
                double vy = -drift;
                double vz = dirZ * particleSpeed;

                Location spawn = new Location(base.getWorld(), x, y, z);
                // Only players near the location receive the particle.
                player.spawnParticle(particle, spawn, 0, vx, vy, vz, 1.0);
            }
        }
    }
}
