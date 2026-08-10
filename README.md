# XPMerger

A Paper/Spigot plugin that merges nearby XP orbs into bigger clumps, cutting
down on entity lag caused by wither farms, mob grinders, and anything else
that drops dozens of orbs at once.

## How it works

XPMerger uses two independent strategies, both enabled by default:

1. **Instant merge** — listens for `ExperienceOrbSpawnEvent`. When a new orb
   spawns within `merge-radius` blocks of an existing orb, its experience is
   added to the existing orb and the new spawn is cancelled. This catches
   burst drops (e.g. a wither kill) before they ever tick as separate
   entities.

2. **Periodic sweep** — every `sweep-interval-ticks`, each world's loaded
   `ExperienceOrb` entities are bucketed into a spatial grid (cell size =
   `merge-radius`) so only nearby orbs are compared, instead of checking
   every orb against every other orb. Orbs within `merge-radius` of each
   other are combined into one, summing their experience.

## Configuration

`plugins/XPMerger/config.yml`:

```yaml
# Radius (in blocks) within which XP orbs are considered "nearby" and eligible to merge.
merge-radius: 2.5

# How often (in ticks, 20 ticks = 1 second) the periodic sweep scans for orbs to merge.
sweep-interval-ticks: 20

# Merge orbs instantly as they spawn (catches burst drops like wither kills before they tick).
instant-merge: true

# Periodically sweep all loaded orbs and merge any that are close together.
periodic-sweep: true

# Maximum XP value an orb can have before it stops absorbing other orbs.
# Set to -1 for uncapped (no limit).
max-orb-value: -1

# Log each merge to console. Useful for tuning merge-radius, noisy otherwise.
debug: false
```

## Commands & permissions

| Command            | Description                                   | Permission        | Default |
|---------------------|------------------------------------------------|--------------------|---------|
| `/xpmerger reload`  | Reloads `config.yml` and restarts the merge manager | `xpmerger.admin`   | op      |

## Building

Requires Java 17+ and Maven.

```bash
mvn clean package
```

The shaded jar is produced at `target/xpmerger.jar`.

## Installing

1. Build the plugin (or download `xpmerger.jar`).
2. Drop `target/xpmerger.jar` into your Paper server's `plugins/` folder.
3. Restart (or `/reload`, though a full restart is recommended) the server.
4. Adjust `plugins/XPMerger/config.yml` to taste and run `/xpmerger reload`.

## Compatibility

Only standard Bukkit API is used (no Paper-only calls), so XPMerger runs on
Bukkit, Spigot, Paper, and Purpur alike. It is not Folia-safe (it uses the
global scheduler and iterates world entities directly), so it is not listed
as Folia-compatible.

## License

[MIT](LICENSE)
