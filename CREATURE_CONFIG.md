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

## Toothy Cow

Hitting one cow alerts every eligible cow within `behavior.herd.alert_radius_blocks` (12 blocks by default). They immediately target the attacking player, even if already fighting. Alerts do not spread from cow to cow. Disable `alerts_enabled` to stop herd retaliation. The alert chance and cooldown apply only to attacks by other mobs.

Charges deal 8 damage on Normal through a raised shield. The horizontal distance to the target when the rush starts sets the throw height. At 5 blocks or less the throw is 4 blocks high, increasing to 10 blocks at 14 blocks of range. Under `attacks.charge`, adjust `min_launch_height_blocks` and `max_launch_height_blocks` or set both to zero to disable the toss. Horizontal knockback is separate.

Rebuild and restart to install the charge damage type. After that, run `/aerwiar reload` to apply these settings to existing cows without respawning them.

## Waxter

Use the Waxter Spawn Egg or `/summon aerwiar:waxter`. On Normal, Waxters have 8 health and drop 1 to 3 red mushrooms. A hit makes them flee for 40 ticks. If they can still see the attacker, they disguise themselves on blocks that support mushrooms, including dirt, mycelium, logs, bedrock and stone. Light level doesn't matter. They emerge when they lose sight of the attacker or lose suitable footing. Another hit breaks the disguise and restarts the escape. Toggle wandering, fleeing and hiding independently under `behavior`. Older files can keep `behavior.hidden_ticks`, which is now ignored.

Groups of four spawn in plains, sunflower plains and meadows with weight 8. Mushroom Fields use `spawning.mushroom_group` with weight 40 and groups of 5 to 8. Waxters need bright grass or mycelium.

Rebuild and restart to install. Edit `config/aerwiar/mobs/waxter.json` using the [defaults](src/main/resources/defaults/aerwiar/mobs/waxter.json) and run `/aerwiar reload`. Existing Waxters update without respawning. Active timers retain their deadlines. Restart the server or reopen the world after changing group sizes, weights or biome tags.

## Skreean Armadiller

Use the spiral shell spawn egg or `/summon aerwiar:skreean_armadiller`. Groups of 1?3 spawn in plains, savannas and forests. On Normal an armadiller has 12 health. Players and hostile mobs within 5 blocks cause it to curl up. Spectators are ignored. The shell blocks damage except the void and `/kill`, and stays closed even after threats leave or the world reloads.

Throw cocoa beans within sight and 8 blocks of the animal. It opens, approaches and eats one bean. It is vulnerable during this time and curls again after eating for 48 ticks if danger remains. Each armadiller drops one meat that restores 10 hunger points and up to 16 saturation.

Rebuild and restart to install. Edit `config/aerwiar/mobs/skreean_armadiller.json` using the [defaults](src/main/resources/defaults/aerwiar/mobs/skreean_armadiller.json) and run `/aerwiar reload`. Existing animals update without respawning. New timings apply on the next action. Disabling cocoa leaves curled animals closed until cocoa is enabled again or curling is disabled. Restart the server or reopen the world to rebuild natural spawn lists after changing the spawn group or habitat tag.

## Ponkfin

Use the round brown and blue spawn egg in water or run `/summon aerwiar:ponkfin`. Ponkfins spawn near the ocean surface in groups of 8-14 where space and mob caps allow. They breathe air, swim with players, play with items and jump. Feed one fish to have it guide you to treasure. On Normal they have 10 health and deal 3 damage in retaliation. Each drops one Ponkfin with the same hunger, nausea and poison effects as pufferfish.

Toss seagrass into open water. Each submerged Ponkfin within 32 blocks rises where it is and performs the full dolphin jump once per toss. Leave clear space above the water. In `behavior.seagrass_jump`, adjust `radius_blocks`, `timeout_ticks`, rise and launch speeds, or set `enabled` to false. Turning off `behavior.jump_enabled` also disables seagrass jumps.

Rebuild and restart to install. Edit `config/aerwiar/mobs/ponkfin.json` using the [defaults](src/main/resources/defaults/aerwiar/mobs/ponkfin.json) and run `/aerwiar reload`. Existing Ponkfins update without respawning. The burst threshold controls when fast swimming plays the burst-and-coast clip. Jump changes apply on the next jump. Reopen the world or restart the server to rebuild biome spawn lists after changing pack sizes, weight, group inclusion or the habitat tag.

## Chorkney

Use `/summon aerwiar:chorkney` or the Chorkney Spawn Egg. Feed it 5 to 12 fish to tame it. Ordinary fish and Ponkfin count together. Each Chorkney rolls its requirement on the first fish and saves progress across world reloads. Changes to `behavior.min_taming_fish` and `behavior.max_taming_fish` apply after `/aerwiar reload` to Chorkneys that have not started taming. After taming, Ponkfin and hay bales heal injured Chorkneys and help babies grow. Use a saddle on a tame adult, then interact empty-handed to ride. Sneak and interact to access the saddle inventory. On Normal, all Chorkneys have 26 health and a fixed movement speed of 0.42.

- Hold fish in either hand within 10 blocks to attract an unridden Chorkney. It walks toward ordinary fish and runs toward Ponkfin. Adjust the speed multipliers or disable the lure under `behavior.fish_temptation`.
- Move forward to walk at half speed. Sprint while moving forward to run at full speed. Adjust `behavior.ridden_walk_multiplier` to change the walking fraction (0.01 to 0.99).
- Sprint forward onto open water. Ending the sprint, releasing forward or slowing below 0.32 blocks per tick in water ejects the rider and leaves the saddle equipped.
- Tap jump to launch and tap again for unlimited air jumps. Wait for the current flap to finish before jumping again. Earlier presses give no lift and spend no boost. The horse jump bar shows the next jump's lift. Each jump leaves 72% of the current boost, down to 18%. After a 6-tick cooldown, boost recovers by 2.5 percentage points per tick. Landing restores full boost immediately.
- Hold jump in the air to glide and release to close the wings. Hold forward during an air jump for a forward flap with a separate 10-tick cooldown. Unridden Chorkneys still open their wings after dropping 2 blocks.
- In `behavior`, use `air_jump_enabled` to toggle air jumps. The old `extra_jumps` setting is ignored. Adjust `jump_retention`, `minimum_boost`, `jump_cooldown_ticks` and `boost_recovery_ticks` to tune repeated jumps. Recovery time is measured from zero to full.

Rebuild and restart to install the entity and assets. Edit `config/aerwiar/mobs/chorkney.json` using the [defaults](src/main/resources/defaults/aerwiar/mobs/chorkney.json) and run `/aerwiar reload`. Existing Chorkneys update without respawning.

Chorkneys spawn naturally only in cold Overworld biomes such as taigas and snowy plains. The [habitat tag](src/main/resources/data/aerwiar/tags/worldgen/biome/chorkney_habitat.json) uses `#c:is_cold/overworld`. Reopen the world or restart the server after changing spawn groups or the habitat tag.

## Garden Thwap

Craft a Burlap Sack with two wheat and two string in any arrangement. Use it on visible Garden Thwaps to catch up to 16. Hover over a filled sack to see the count. Use it on a block with room beside the clicked face to release one Thwap at a time, most recently caught first. The sack is reusable. Set `behavior.bundle_pickup_enabled` to false and run `/aerwiar reload` to disable new captures without respawning Thwaps. Filled sacks still work.

With `behavior.wander_enabled` on, idle Thwaps choose paths within 8 blocks horizontally and rest for up to 30 ticks between trips. Set `wander_radius_blocks` and `wander_pause_ticks` to adjust these limits. Each trip has a 15% chance (`wander_run_chance`) to use `run_speed_multiplier`. Other trips split evenly between `waddle_speed_multiplier` and `walk_speed_multiplier`. Roaming works with mob griefing disabled. Reloading applies speed and distance changes to the next trip. Disabling roaming stops the current trip.

Rebuild and restart to install the creature and burrow block. Try `/summon aerwiar:garden_thwap` or the Garden Thwap Spawn Egg. Edit `config/aerwiar/mobs/garden_thwap.json` using the [defaults](src/main/resources/defaults/aerwiar/mobs/garden_thwap.json) and run `/aerwiar reload`. Existing Thwaps update without respawning. Active animations retain their timing. Restart the server or reopen the world for spawn group and biome tag changes.

- Natural spawning checks for farmland or totato vines within 8 blocks horizontally and 2 vertically in Overworld biomes. On Normal, Thwaps have 8 health and seek gardens within 10 blocks. When they land on farmland, they break the crop, consume one drop and leave the rest. Bare farmland also turns to dirt.
- Thwaps prefer reachable ripe totatoes. They pick one, leaving the vine flowering on its bars, and carry it until a player scares them. They throw it once before fleeing. A hit deals 1 damage (half a heart) on Normal. Like other raids, theft requires mob griefing and `behavior.raid_enabled`. Disable `behavior.steal_totatoes_enabled` to prevent new thefts. Disable `attacks.totato_throw.enabled` to have Thwaps eat newly stolen fruit instead. The attack uses the flee radius and requires `behavior.flee_enabled`. Reloading applies `damage` and `speed_blocks_per_tick` to the next throw without a respawn.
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

## Fang infantry

Infantry plan routes up ladders and sturdy wall faces with room overhead. In `fang.json`, `behavior.climb_ladders` and `behavior.climb_walls` default to `true`. Set `behavior.climb_speed_blocks_per_tick` between 0.05 and 0.5. The default is 0.2 (four blocks per second). Run `/aerwiar reload` to apply changes to existing infantry without restarting or respawning.

Infantry can walk through standard doorways. By default they open doors that players can open by hand and leave them open. Set `behavior.open_doors` to `false` in `fang.json` to disable opening doors. Run `/aerwiar reload` to apply the setting to existing infantry without a restart or respawn.

Rebuild and restart to install the Fang. Use the Fang spawn egg or `/summon aerwiar:fang`. Infantry spawn naturally in squadrons. Each Fang keeps its skin and cosmetic equipment across saves. Armor appearance has no effect on the armor attribute.

Infantry and leaders attack players who hurt them, provoke a squad alert or eat Maggotloaf in sight. Set `behavior.attack_on_sight` to true for either type to make it hunt players again. This replaces `target_players`, which is ignored in older files. Idle archers raise their bows without firing when they spot a player within 12 blocks. Adjust or disable this gesture under `behavior.warning`.

Each infantry Fang has equal odds of four roles based on its spawn UUID. The role stays fixed through saves and reloads. Existing Fangs receive roles automatically. When alerted, infantry draw weapons and sprint into reach. Ranged troops stop to aim. Arrows and spears pass through friendly Fangs.

| Role | Attack setting | Normal damage | Cooldown in ticks | Reach |
| --- | --- | ---: | ---: | --- |
| Swordsman | `attacks.melee` | 5 | 24 | 3.25 blocks |
| Axeman | `attacks.axe` | 7 | 36 | 3.5 blocks |
| Archer | `attacks.bow` | 4 | 40 | 20 blocks |
| Spear thrower | `attacks.spear` | 6 | 48 | 15 blocks |

Edit `config/aerwiar/mobs/fang.json` using the [bundled defaults](src/main/resources/defaults/aerwiar/mobs/fang.json). Each attack has an `enabled` switch and a `range_blocks` limit checked at windup and impact. Existing configs keep their bow and spear ranges. Set them to 20 and 15 respectively to match the new defaults. Disabling an attack leaves that role unable to strike. Run `/aerwiar reload` to update existing Fangs without respawning them. Active cooldowns keep their deadlines.

Both infantry and Squadron Leaders use their own `behavior.alert.enabled` and `behavior.alert.radius_blocks` to control outgoing alerts. By default a new target alerts allies within 24 blocks. Allies must be able to attack the target within their follow range. Receiving an alert does not relay it. Disabling player detection or retaliation leaves assistance available.

### Infantry animations

Infantry show the loaf in their right hand and use seated eating clips for food within reach while sitting. They wipe their mouths after meals. Seated infantry also warm their hands, yawn, wipe their mouths, scratch their heads and laugh. A lit campfire or soul campfire cooking rotten flesh prompts nearby idle infantry to sniff the air.

In `fang.json`, `animations.camp_gestures_enabled` controls the seated gestures and post-meal wipe. The default `gesture_interval_ticks` is 100. The separate `sniff_enabled` switch controls sniffing within `sniff_radius_blocks` (8), with at least `sniff_interval_ticks` (200) between sniffs. After installing the build and restarting, use `/aerwiar reload` to update existing infantry without respawning. Active gestures and cooldowns can finish.

### Maggotloaf

Place Maggotloaf on a solid surface and use it like cake. Each of six bites restores 2 hunger and 0.4 saturation. Players can finish any leftovers. Restart the game and server to install the block. Existing items keep their ID.

Idle infantry search within 8 blocks for visible loaves and start eating within 2.75 blocks. Each placed loaf stores a shared stopping point, the higher of two rolls from 1 to 6. A roll of 6 finishes the loaf. All other rolls leave scraps. Player bites count toward this limit. It persists across world reloads.

Infantry and leaders still pick up dropped loaves, including campfire food. Infantry leave the rolled remainder on a free surface nearby if possible. Leaders eat their entire pickup and ignore placed loaves. Disabling mob griefing prevents infantry from eating placed blocks or placing scraps.

- Carrying Maggotloaf in your inventory draws visible Fangs within 16 blocks toward you.
- Holding it in either hand where one Fang can see it draws nearby Fangs into a circle about 2.5 blocks from you. Putting it away ends the formation. Dropping the last loaf lets them go after the food.
- Taking a bite in sight of a Fang turns the nearby group hostile, even on the last portion. Creative and spectator players are exempt.

Adjust `behavior.maggotloaf` in each Fang file. The switches are `eat_enabled`, `approach_carriers`, `surround_holders` and `attack_eaters`. Run `/aerwiar reload` to update existing Fangs without restarting or respawning. Existing combat targets remain.

### Night behavior for both Fang types

From tick 13000 until 23000 in dimensions with skylight, nearby infantry divide camp duties independently of their weapons. One builder sets up a shared fire. Armed lookouts face outward about 9 blocks from camp. Hunters pursue food. The rest can share the fire with the leader. A full fire no longer triggers extra construction. The group reassigns duties as nearby membership changes. A lone infantry Fang can both build and hunt.

Campers seek a fire within 10 blocks. They can relight dry fires when mob griefing allows it. The builder needs clear, supported ground and the same permission. A leader without nearby infantry can build independently. When they settle in, each Fang has an equal chance to stand, sit on the ground, or place a polished blackstone slab and sit on it. If placement is blocked or mob griefing is off, the slab choice falls back to ground sitting. Fires and slabs remain after the Fangs leave.

Infantry spawn with 0â€“4 rotten flesh in a persistent three-slot inventory. At night hunters pursue ordinary zombies while they have room. They also hunt adult chickens and rabbits and eat dropped raw chicken and rabbit when mob griefing allows pickup. Named or leashed animals are exempt. Unnamed animals in farms can be targeted. Set `behavior.squad.hunt_animals` to false in `fang.json` to disable animal hunting and meat pickup. They stop hunting at dawn. With mob griefing enabled, infantry collect dropped rotten flesh and spend one piece per campfire visit when a cooking slot opens. Empty-handed infantry can still camp. Squadron leaders continue to supply their own portion. Players can use the same recipe on a campfire or soul campfire. After 600 ticks (30 seconds), the fire drops one placeable Maggotloaf.

In `fang.json`, change `behavior.hunt_zombies_at_night` and `behavior.collect_rotten_flesh` independently with `/aerwiar reload`. The inclusive `spawning.min_rotten_flesh` and `spawning.max_rotten_flesh` settings apply only to new spawns after reload. Existing infantry start empty on upgrade and keep their supplies across saves.

Under `behavior.night`, disable `slab_seating_enabled` to split the next choice evenly between standing and ground sitting. Disable `cooking_enabled` to prevent new portions. Food already on a fire finishes normally.

Both `fang.json` and `fang_squadron_leader.json` have a `behavior.night` section. Set `campfire_enabled` and `search_radius_blocks` to control camping. Independently, `weakness_enabled` applies `health_multiplier` (0.8), `speed_multiplier` (0.75) and `armor_multiplier` (0.5) all night, even by a fire. Health stays at the same percentage when maximum health changes. After installing the update and restarting once, use `/aerwiar reload` to apply settings to existing Fangs without respawning them.

## Fang squadron spawns

Run `/aerwiar spawn_fang_squadron` as a player with permission level 2. It tries up to 16 locations around you in your dimension and reports the leader's coordinates and infantry count. It bypasses the automatic schedule, switches, village exclusion and chance roll. Peaceful difficulty and unsuitable terrain still prevent spawning.

- Automatic squadrons use a separate Overworld patrol timer. Mob and patrol spawning must be on and monsters allowed. Starting on day 5 (120,000 world time), daytime checks have a 26% chance on Normal, compared with vanilla's 20%. Checks are 12,000â€“13,199 ticks apart. Aerwiar's spawn frequency multiplier scales the chance up to 100%.
- A random player is selected. Spectators and players close to a village fail the attempt. The leader's position is offset 24â€“47 blocks independently along X and Z in either direction. The area must be loaded. Members need clear, supported surface positions in biomes allowing patrols with block light at most 8.
- Each success places one leader and 5â€“15 infantry within 8 blocks along each horizontal axis. The group needs room for everyone.

Rebuild and restart to install. Edit `spawning` in `config/aerwiar/mobs/fang_squadron_leader.json` and use `/aerwiar reload`. Set `enabled` to false to stop automatic squadrons. Interval changes apply when scheduling the next check. Existing Fangs need no respawn.

### Squadron movement

Infantry remember their leader across saves. Unassigned infantry can join a nearby leader. Idle troops start regrouping at 24 blocks and follow until within 12 blocks. At night they gather closer. Combat can draw them farther away. In `fang.json`, adjust `behavior.squad.follow_leader`, `regroup_blocks`, `camp_roles` and `lookout_blocks`.

Idle leaders choose a random daytime destination about 50 blocks away every 3 minutes. Terrain can shorten a trip. Combat and nightfall interrupt travel. In `fang_squadron_leader.json`, adjust `behavior.travel.enabled`, `interval_ticks` (3600), `distance_blocks` and `speed_multiplier`. Rebuild and restart once to install the AI. After that, use `/aerwiar reload` without respawning. New travel intervals apply when scheduling the next trip.

## Fang Squadron Leader

Use `/summon aerwiar:fang_squadron_leader` for a lone leader. Edit [the defaults](src/main/resources/defaults/aerwiar/mobs/fang_squadron_leader.json) through `config/aerwiar/mobs/fang_squadron_leader.json` and run `/aerwiar reload`. Existing leaders update without respawning or restarting. Active cooldowns keep their deadlines.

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
