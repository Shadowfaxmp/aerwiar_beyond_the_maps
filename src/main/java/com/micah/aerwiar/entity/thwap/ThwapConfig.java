package com.micah.aerwiar.entity.thwap;

import com.micah.aerwiar.config.MobAttributes;
import com.micah.aerwiar.config.MobSettings;

import static com.micah.aerwiar.config.MobSettings.range;

public record ThwapConfig(MobAttributes attributes, Behavior behavior, Attacks attacks, Spawning spawning,
                          Animations animations) implements MobSettings {
    public record Behavior(boolean bundlePickupEnabled, boolean wanderEnabled, int wanderRadiusBlocks, int wanderPauseTicks,
                           double waddleSpeedMultiplier, double walkSpeedMultiplier, double wanderRunChance,
                           boolean raidEnabled, boolean stealTotatoesEnabled, int gardenRadiusBlocks, double raidSpeedMultiplier,
                           boolean fleeEnabled, double fearRadiusBlocks, double runSpeedMultiplier,
                           int fleeTicks, int runBeforeDigTicks, boolean burrowEnabled, int hideTicks, boolean peekEnabled, int peekTicks,
                           double lookRadiusBlocks) {}
    public record Attacks(TotatoThrow totatoThrow) {}
    public record TotatoThrow(boolean enabled, double damage, double speedBlocksPerTick) {}
    public record Spawning(SpawnGroup group, int gardenRadiusBlocks) {}
    public record Animations(int jumpTicks, int eatTicks, int burrowTicks) {}

    @Override public SpawnGroup spawnGroup() { return spawning.group(); }

    @Override public void validate() {
        attributes.validate();
        range("attacks.totato_throw.damage", attacks.totatoThrow().damage(), 0, 100);
        range("attacks.totato_throw.speed_blocks_per_tick", attacks.totatoThrow().speedBlocksPerTick(), 0.1, 4);
        spawnGroup().validate();
        range("spawning.garden_radius_blocks", spawning.gardenRadiusBlocks(), 0, 16);
        range("behavior.wander_radius_blocks", behavior.wanderRadiusBlocks(), 2, 24);
        range("behavior.wander_pause_ticks", behavior.wanderPauseTicks(), 0, 1200);
        range("behavior.waddle_speed_multiplier", behavior.waddleSpeedMultiplier(), 0.1, 4);
        range("behavior.walk_speed_multiplier", behavior.walkSpeedMultiplier(), behavior.waddleSpeedMultiplier(), 4);
        range("behavior.wander_run_chance", behavior.wanderRunChance(), 0, 1);
        range("behavior.garden_radius_blocks", behavior.gardenRadiusBlocks(), 1, 24);
        range("behavior.raid_speed_multiplier", behavior.raidSpeedMultiplier(), 0.1, 4);
        range("behavior.fear_radius_blocks", behavior.fearRadiusBlocks(), 1, 32);
        range("behavior.run_speed_multiplier", behavior.runSpeedMultiplier(), 0.1, 4);
        range("behavior.flee_ticks", behavior.fleeTicks(), 2, 1200);
        range("behavior.run_before_dig_ticks", behavior.runBeforeDigTicks(), 1, behavior.fleeTicks() - 1);
        range("behavior.hide_ticks", behavior.hideTicks(), 1, 1200);
        range("behavior.peek_ticks", behavior.peekTicks(), 10, 1200);
        range("behavior.look_radius_blocks", behavior.lookRadiusBlocks(), 1, 32);
        range("animations.jump_ticks", animations.jumpTicks(), 3, 200);
        range("animations.eat_ticks", animations.eatTicks(), 1, 200);
        range("animations.burrow_ticks", animations.burrowTicks(), 1, 200);
    }
}
