package com.drveller.snowstorm;

import org.bukkit.Particle;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * All values of the "storm" section of config.yml.
 */
public final class StormSettings {

    public static final String ROOT = "storm.";

    public boolean enabled = true;
    public boolean autoStart = true;
    public Set<String> worlds = new HashSet<>();
    public String particle = "SNOWFLAKE";
    public double angle = 45.0;
    public double speed = 0.6;
    public double speedVariation = 0.25;
    public double verticalDrift = 0.05;
    public double radius = 16.0;
    public double minHeight = -2.0;
    public double maxHeight = 8.0;
    public int count = 40;
    public int interval = 2;

    public void load(FileConfiguration cfg) {
        enabled = cfg.getBoolean(ROOT + "enabled", enabled);
        autoStart = cfg.getBoolean(ROOT + "auto-start", autoStart);
        worlds = new HashSet<>();
        List<String> list = cfg.getStringList(ROOT + "worlds");
        for (String world : list) {
            if (world != null && !world.isBlank()) {
                worlds.add(world.toLowerCase(Locale.ROOT));
            }
        }
        particle = cfg.getString(ROOT + "particle", particle);
        angle = cfg.getDouble(ROOT + "angle", angle);
        speed = cfg.getDouble(ROOT + "speed", speed);
        speedVariation = cfg.getDouble(ROOT + "speed-variation", speedVariation);
        verticalDrift = cfg.getDouble(ROOT + "vertical-drift", verticalDrift);
        radius = cfg.getDouble(ROOT + "radius", radius);
        minHeight = cfg.getDouble(ROOT + "min-height", minHeight);
        maxHeight = cfg.getDouble(ROOT + "max-height", maxHeight);
        count = cfg.getInt(ROOT + "count", count);
        interval = cfg.getInt(ROOT + "interval", interval);

        // Keep values usable even if the file was edited by hand.
        speed = Math.max(0.0, speed);
        speedVariation = clamp(speedVariation, 0.0, 1.0);
        radius = clamp(radius, 0.5, 64.0);
        count = Math.max(1, count);
        interval = Math.max(1, interval);
    }

    public boolean isWorldAllowed(String worldName) {
        return worlds.isEmpty() || worlds.contains(worldName.toLowerCase(Locale.ROOT));
    }

    /**
     * Finds the configured particle by name. Falls back to SNOWFLAKE.
     * Only particles without extra data are accepted.
     */
    public Particle resolveParticle() {
        Particle found = match(particle);
        if (found != null) {
            return found;
        }
        found = match("SNOWFLAKE");
        return found != null ? found : Particle.CLOUD;
    }

    public static Particle match(String name) {
        if (name == null || name.isBlank()) {
            return null;
        }
        try {
            Particle p = Particle.valueOf(name.trim().toUpperCase(Locale.ROOT));
            if (p.getDataType() == Void.class) {
                return p;
            }
        } catch (IllegalArgumentException ignored) {
            // Unknown name.
        }
        return null;
    }

    public static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
