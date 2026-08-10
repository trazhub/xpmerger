package com.trazz.xpmerger;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ExperienceOrb;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntitySpawnEvent;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Handles both instant (on-spawn) and periodic (sweep) merging of nearby XP orbs.
 */
public class OrbMergeManager implements Listener {

    private final XPMerger plugin;

    private double mergeRadius;
    private int sweepIntervalTicks;
    private boolean instantMerge;
    private boolean periodicSweep;
    private int maxOrbValue;
    private boolean debug;

    private boolean listenerRegistered = false;
    private BukkitTask sweepTask;

    public OrbMergeManager(XPMerger plugin) {
        this.plugin = plugin;
    }

    /**
     * Loads settings from config and starts whichever merge strategies are enabled.
     */
    public void start() {
        loadConfig();

        if (instantMerge) {
            Bukkit.getPluginManager().registerEvents(this, plugin);
            listenerRegistered = true;
        }

        if (periodicSweep) {
            sweepTask = Bukkit.getScheduler().runTaskTimer(
                    plugin, this::sweep, sweepIntervalTicks, sweepIntervalTicks);
        }
    }

    /**
     * Stops all merge strategies and releases the listener/task.
     */
    public void stop() {
        if (listenerRegistered) {
            HandlerList.unregisterAll(this);
            listenerRegistered = false;
        }
        if (sweepTask != null) {
            sweepTask.cancel();
            sweepTask = null;
        }
    }

    private void loadConfig() {
        FileConfiguration config = plugin.getConfig();
        mergeRadius = config.getDouble("merge-radius", 2.5);
        sweepIntervalTicks = Math.max(1, config.getInt("sweep-interval-ticks", 20));
        instantMerge = config.getBoolean("instant-merge", true);
        periodicSweep = config.getBoolean("periodic-sweep", true);
        maxOrbValue = config.getInt("max-orb-value", -1);
        debug = config.getBoolean("debug", false);
    }

    private boolean canAcceptMerge(int currentExperience) {
        return maxOrbValue < 0 || currentExperience < maxOrbValue;
    }

    // ---- Instant merge (on spawn) ----

    @EventHandler(ignoreCancelled = true)
    public void onEntitySpawn(EntitySpawnEvent event) {
        if (!(event.getEntity() instanceof ExperienceOrb newOrb)) {
            return;
        }

        Location loc = event.getLocation();
        World world = loc.getWorld();
        if (world == null) {
            return;
        }

        int newExperience = newOrb.getExperience();
        double radiusSq = mergeRadius * mergeRadius;

        for (Entity entity : world.getNearbyEntities(loc, mergeRadius, mergeRadius, mergeRadius)) {
            if (!(entity instanceof ExperienceOrb orb) || !orb.isValid()) {
                continue;
            }
            if (loc.distanceSquared(orb.getLocation()) > radiusSq) {
                continue;
            }
            if (!canAcceptMerge(orb.getExperience())) {
                continue;
            }

            orb.setExperience(orb.getExperience() + newExperience);
            event.setCancelled(true);

            if (debug) {
                plugin.getLogger().info(String.format(
                        "[instant] merged %d XP into orb %s at %.1f,%.1f,%.1f (new total: %d)",
                        newExperience, orb.getUniqueId(), loc.getX(), loc.getY(), loc.getZ(),
                        orb.getExperience()));
            }
            return;
        }
    }

    // ---- Periodic sweep ----

    private void sweep() {
        for (World world : Bukkit.getWorlds()) {
            sweepWorld(world);
        }
    }

    private void sweepWorld(World world) {
        Collection<ExperienceOrb> orbs = world.getEntitiesByClass(ExperienceOrb.class);
        if (orbs.size() < 2) {
            return;
        }

        double cellSize = Math.max(mergeRadius, 0.5);
        Map<String, List<ExperienceOrb>> buckets = new HashMap<>();
        for (ExperienceOrb orb : orbs) {
            buckets.computeIfAbsent(cellKey(orb.getLocation(), cellSize), k -> new ArrayList<>()).add(orb);
        }

        Set<UUID> removed = new HashSet<>();
        double radiusSq = mergeRadius * mergeRadius;

        for (ExperienceOrb orb : orbs) {
            if (!orb.isValid() || removed.contains(orb.getUniqueId())) {
                continue;
            }
            if (!canAcceptMerge(orb.getExperience())) {
                continue;
            }

            Location loc = orb.getLocation();
            int cx = (int) Math.floor(loc.getX() / cellSize);
            int cy = (int) Math.floor(loc.getY() / cellSize);
            int cz = (int) Math.floor(loc.getZ() / cellSize);

            absorb:
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        List<ExperienceOrb> bucket = buckets.get(cellKey(cx + dx, cy + dy, cz + dz));
                        if (bucket == null) {
                            continue;
                        }

                        for (ExperienceOrb other : bucket) {
                            if (other.equals(orb) || removed.contains(other.getUniqueId()) || !other.isValid()) {
                                continue;
                            }
                            if (other.getLocation().distanceSquared(loc) > radiusSq) {
                                continue;
                            }

                            int mergedExperience = orb.getExperience() + other.getExperience();
                            orb.setExperience(mergedExperience);
                            other.remove();
                            removed.add(other.getUniqueId());

                            if (debug) {
                                plugin.getLogger().info(String.format(
                                        "[sweep] merged orb %s into %s at %.1f,%.1f,%.1f (new total: %d)",
                                        other.getUniqueId(), orb.getUniqueId(), loc.getX(), loc.getY(), loc.getZ(),
                                        mergedExperience));
                            }

                            if (!canAcceptMerge(mergedExperience)) {
                                break absorb;
                            }
                        }
                    }
                }
            }
        }
    }

    private static String cellKey(Location loc, double cellSize) {
        int cx = (int) Math.floor(loc.getX() / cellSize);
        int cy = (int) Math.floor(loc.getY() / cellSize);
        int cz = (int) Math.floor(loc.getZ() / cellSize);
        return cellKey(cx, cy, cz);
    }

    private static String cellKey(int cx, int cy, int cz) {
        return cx + ":" + cy + ":" + cz;
    }
}
