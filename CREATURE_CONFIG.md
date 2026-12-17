# Creature configuration

Start a server or open a single-player world once. Aerwiar creates one file per registered creature under `config/aerwiar/mobs/` in the game directory. The server controls gameplay and sends animation timing and playback to tracking clients. A player joining a server needs no local settings.

## Edit a creature

Edit `config/aerwiar/mobs/toothy_cow.json` and run **`/aerwiar reload`** as an operator with permission level 2. For example, change the following fields in the [full Toothy Cow defaults](src/main/resources/defaults/aerwiar/mobs/toothy_cow.json) to increase health, disable charging, and give bites a chance to slow the target.

```json
{
  "attributes": { "max_health": 40 },
  "attacks": {
    "charge": { "enabled": false },
    "bite": {
      "effect": { "enabled": true, "id": "minecraft:slowness", "duration_ticks": 60, "amplifier": 0, "chance": 0.25 }
    }
  }
}
```

Use JSON without comments. Missing files and fields receive defaults on startup or reload. Existing values and unrecognized keys are preserved. Only recognized keys affect gameplay. If validation fails, the server reports the file and error, leaves the file untouched, and uses the last valid settings or bundled defaults for that creature. Fix the error and reload again.

- Time is in ticks (20 per second), distances in blocks, angles in degrees, and health and damage in points (2 per heart). Chances range from 0 to 1. Effect amplifiers start at 0 for level I.
- `movement_speed` is the Minecraft attribute. Wandering, sprinting, and charging use multipliers of it. `behavior.herd.enabled` controls regrouping. Herd alerts and direct retaliation have separate switches.
- Bite `contact_ticks` must be positive and less than `duration_ticks`. The jaw animation follows the contact tick. Charge `max_duration_ticks` counts from launch through pivots. Zero keeps the original unlimited rush. Set `enabled` to false or `chance` to zero to disable an attack.
- `spawning.group.weight` is a relative biome weight. Elevation limits are inclusive. Biome tags select habitats, and Minecraft loot tables control drops.

## Garden Thwap

Craft a Burlap Sack with two wheat and two string in any arrangement. Use it on visible Garden Thwaps to catch up to 16. Hover over a filled sack to see the count. Use it on a block with room beside the clicked face to release one Thwap at a time, most recently caught first. The sack is reusable. Set `behavior.bundle_pickup_enabled` to false and run `/aerwiar reload` to disable new captures without respawning Thwaps. Filled sacks still work.

With `behavior.wander_enabled` on, idle Thwaps choose paths within 8 blocks horizontally and rest for up to 30 ticks between trips. Set `wander_radius_blocks` and `wander_pause_ticks` to adjust these limits. Each trip has a 15% chance (`wander_run_chance`) to use `run_speed_multiplier`. Other trips split evenly between `waddle_speed_multiplier` and `walk_speed_multiplier`. Roaming works with mob griefing disabled. Reloading applies speed and distance changes to the next trip. Disabling roaming stops the current trip.

Rebuild and restart to install the creature and burrow block. Try `/summon aerwiar:garden_thwap` or the Garden Thwap Spawn Egg. Edit `config/aerwiar/mobs/garden_thwap.json` using the [defaults](src/main/resources/defaults/aerwiar/mobs/garden_thwap.json) and run `/aerwiar reload`. Existing Thwaps update without respawning. Active animations retain their timing. Restart the server or reopen the world for spawn group and biome tag changes.

- Natural spawning checks for farmland within 8 blocks horizontally and 2 vertically in Overworld biomes. On Normal, Thwaps have 8 health and seek farmland within 10 blocks. The landing breaks the crop, consumes one drop and leaves the rest. Bare farmland also turns to dirt.
- Visible survival and adventure players within 9 blocks scare Thwaps away. They dive into grass with air above it, hide for 50 ticks, then peek for 45 ticks and track nearby living creatures. They repeat while threatened and remove the temporary burrow when emerging. Disabling mob griefing prevents garden damage and digging.
- The three animation durations control the jump, meal and dive. The dive plays backward on emergence. The peek duration includes the 9-tick rise, followed by a separate 8-tick retreat.

## Gargon Rockroach

Edit `config/aerwiar/mobs/gargon_rockroach.json` and run `/aerwiar reload`. See the [bundled defaults](src/main/resources/defaults/aerwiar/mobs/gargon_rockroach.json). Use `/summon aerwiar:gargon_rockroach` or the Gargon Rockroach Spawn Egg to try it.

- **Melee** takes priority at close range. The Rockroach alternates bite and sting when both can reach, starting with bite. Each attack has its own switch, range, damage, contact frame and cooldown. The cooldown delays the next melee attack of either kind.
- **Spray** starts when a vulnerable player or passive mob is visible between 3 and 8 blocks away, inclusive. The 16-tick windup and 10-tick finish are separate from the loop. The loop lasts at least `attacks.spray.min_duration_ticks` (20), continues while any eligible target remains exposed, and stops at `max_duration_ticks` (80). Set both values to 40 for a fixed two-second loop.
- **Exposure** requires line of sight and a distance within the spray range. Each passive mob and vulnerable player receives Nausea I for 8 seconds, Slowness II for 5 seconds, Weakness I for 5 seconds and Poison I for 5 seconds, once per spray on Normal. The two targeting switches govern both triggering the spray and receiving its effects.
- **Eating** takes priority over hunting. The Rockroach eats food from its kills and looks for visible food within 6 blocks, including items thrown by players. It picks up one item when each 40-tick eating animation starts and consumes it when the animation ends. If killed mid-bite, it drops the held item. Under `behavior.eating`, set `enabled` to false to disable feeding. Adjust `search_radius_blocks` for detection, `range_blocks` for reach, `duration_ticks` for each bite and `approach_timeout_ticks` for how long it tries to reach food. Reload applies these settings to existing Rockroaches. Duration changes take effect on the next bite.
- **Movement** uses distance traveled per animation cycle. Adjust `walk_stride_blocks` and `run_stride_blocks` to tune foot placement. The run threshold is measured in blocks per tick.
- **Natural spawning** uses dark, covered Overworld locations below Y=40. Edit `spawning.max_y` for the highest eligible block or the [habitat tag](src/main/resources/data/aerwiar/tags/worldgen/biome/gargon_rockroach_habitat.json) for biome selection.

Reloading updates existing Rockroaches without respawning them. A spray already underway keeps its timing, range and effects until it finishes unless the attack is disabled. Reopen the world or restart the server for biome list or spawn group changes.

## Fang Squadron Leader

Rebuild and restart once to install the entity, then use `/summon aerwiar:fang_squadron_leader`. The leader has no natural spawn rules. Edit [the defaults](src/main/resources/defaults/aerwiar/mobs/fang_squadron_leader.json) through `config/aerwiar/mobs/fang_squadron_leader.json` and run `/aerwiar reload`. Existing leaders update without respawning or restarting. Active cooldowns keep their deadlines.

On Normal, the leader has 80 health. Within 3 blocks it alternates a 9-point swipe with a three-hit combo dealing 6 points per hit. It lunges out to 4.5 blocks and throws a 10-point spear out to 22 blocks. Each attack has its own switch, damage, reach and recovery cooldown. The leader checks reach and visibility again at contact or release. Spears cannot be collected.

## Global difficulty

NeoForge manages `config/aerwiar-server.toml`. A file at `<world>/serverconfig/aerwiar-server.toml` overrides it for that world. Set `preset` independently of Minecraft's difficulty. Only `preset = "CUSTOM"` uses the seven numeric settings in the file.

| Multiplier | EASY | NORMAL | HARD |
| --- | ---: | ---: | ---: |
| `health` | 0.8 | 1 | 1.25 |
| `damage` | 0.75 | 1 | 1.25 |
| `movement_speed` | 0.9 | 1 | 1.1 |
| `spawn_frequency` | 0.5 | 1 | 1.5 |
| `aggression` | 0.5 | 1 | 1.5 |
| `attack_cooldown` | 1.25 | 1 | 0.8 |
| `status_effect_duration` | 0.75 | 1 | 1.25 |

Aggression scales spontaneous targeting and herd alert chances up to 100%. Larger cooldown multipliers slow attacks. Weights and tick counts round to the nearest integer with a minimum of one. Zero spawn frequency or effect duration disables that feature.

## When changes take effect

| Change | Application |
| --- | --- |
| Mob JSON | Run `/aerwiar reload`. Loaded creatures pick up attributes, behavior, attack settings, and loop speeds on the next server tick or relevant AI check. Health retains its percentage. Spawn conditions affect future attempts. |
| Difficulty TOML | NeoForge watches the active server file. Live multipliers apply after NeoForge reloads it. The operator command reads only mob JSON. |
| Timers | Existing cooldowns, scheduled checks, grudges, and committed bite, windup, gesture, and posture timings keep their deadlines. New actions use the updated values. |
| Biome lists | Reopen the world or restart the dedicated server for spawn weight, group sizes, group inclusion, habitat tags, and spawn frequency. Disabling a group also blocks new placement checks immediately after JSON reload. |
| Respawn and restart | No current setting requires replacing existing creatures. New Java registrations and changes to bundled resources require rebuilding and restarting the game. |

## Register a new creature

1. Add `src/main/resources/defaults/aerwiar/mobs/<entity_id>.json` and a matching immutable record implementing `MobSettings`. Use the applicable sections from the cow example. Gson maps Java camelCase to JSON snake_case. Validate numeric ranges, related fields, and registry IDs in `validate()`.
2. In [MobConfigs](src/main/java/com/micah/aerwiar/config/MobConfigs.java), add a typed field such as `public static final MobConfigFile<MyMobConfig> MY_MOB = register("my_mob", MyMobConfig.class);`. The ID must match the entity registry path.
3. Register attributes from `MY_MOB.defaults()`. Use `MY_MOB.get()` and `DifficultyConfig.current()` for server logic. Apply scaled bases on creation, after NBT load, and when the cached settings change. Use `MobAttributes` and `AttackEffect` where applicable. Sync only client-visible values.
4. For natural spawns, expose `spawning.group` through `spawnGroup()`, register placement checks, and add a [configured biome modifier](src/main/resources/data/aerwiar/neoforge/biome_modifier/toothy_cow.json) referencing the entity and habitat tag. Keep loot in the native entity loot table.
