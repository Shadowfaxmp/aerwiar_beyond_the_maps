# Entity testing

- When GameTests are useful, aim for 1 to 3 focused scenarios per entity in total. Simple changes may need no new tests.
- Cover the entity's defining behavior or a specific bug. Reuse an existing scenario when possible, and skip separate tests for minor variations or inherited vanilla behavior.
- Add more only when a distinct, significant risk warrants it or the user asks for broader coverage.
- Run the smallest relevant check for the change. Save the full GameTest suite for changes that affect multiple systems or when the user requests it.

# Creature configuration

- Follow [the creature configuration guide](CREATURE_CONFIG.md). Give each creature one immutable `MobSettings` record, a matching `src/main/resources/defaults/aerwiar/mobs/<entity_id>.json`, and one registration in `MobConfigs`. Use the shared `MobConfigFile` loader for `config/aerwiar/mobs/`.
- Keep tunable values in the JSON defaults and implement AI in Java. Use `snake_case` keys under the applicable `attributes`, `behavior`, `attacks`, `spawning`, and `animations` sections. Use ticks, blocks, degrees, and probabilities from 0 to 1. Reuse shared settings where appropriate and give individual attacks and behaviors toggles.
- Validate ranges, identifiers, and relationships with field paths. Add defaults without overwriting user values. Keep the last valid settings on failure. Read cached settings in gameplay code and never perform config I/O on entity ticks.
- Keep gameplay server-authoritative. Apply `DifficultyConfig.current()` once to base values, preserve health fraction and attribute modifiers on reload, and synchronize client-visible timing and playback through entity data. Keep Normal equivalent to the creature's documented defaults.
- Use Minecraft loot tables and NeoForge biome modifiers with biome tags. For configurable natural spawns, use `aerwiar:configured_spawns` and `SpawnGroup`. Document reload, respawn, and restart requirements when changing settings.

# Fangs

- Treat requests about Fangs as infantry only unless the user explicitly mentions the Fang Squadron Leader. Preserve leader behavior, settings and animations when editing shared code.
- Keep shared Java files in `entity/fang`, with separate `infantry` and `squadronleader` packages for their respective entities, configurations and animation logic.
