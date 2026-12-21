package com.micah.aerwiar.entity.ponkfin;

import com.micah.aerwiar.config.MobAttributes;
import com.micah.aerwiar.config.MobSettings;

import static com.micah.aerwiar.config.MobSettings.range;

public record PonkfinConfig(MobAttributes attributes, Behavior behavior, Attacks attacks,
                            Spawning spawning, Animations animations) implements MobSettings {
    public record Behavior(boolean jumpEnabled, double largeJumpChance, boolean burstEnabled,
                           double burstSpeedBlocksPerTick, SeagrassJump seagrassJump) {}
    public record SeagrassJump(boolean enabled, double radiusBlocks, int timeoutTicks,
                               double riseSpeedBlocksPerTick, double launchSpeedBlocksPerTick) {}
    public record Attacks(Retaliation retaliation) {}
    public record Retaliation(boolean enabled, double damage) {}
    public record Spawning(SpawnGroup group) {}
    public record Animations(float swimSpeed, float burstSpeed) {}

    @Override public SpawnGroup spawnGroup() { return spawning.group(); }

    @Override public void validate() {
        attributes.validate();
        spawnGroup().validate();
        range("behavior.large_jump_chance", behavior.largeJumpChance(), 0, 1);
        range("behavior.burst_speed_blocks_per_tick", behavior.burstSpeedBlocksPerTick(), 0.01, 5);
        var jump = behavior.seagrassJump();
        range("behavior.seagrass_jump.radius_blocks", jump.radiusBlocks(), 1, 128);
        range("behavior.seagrass_jump.timeout_ticks", jump.timeoutTicks(), 1, 1200);
        range("behavior.seagrass_jump.rise_speed_blocks_per_tick", jump.riseSpeedBlocksPerTick(), 0.01, 0.5);
        range("behavior.seagrass_jump.launch_speed_blocks_per_tick", jump.launchSpeedBlocksPerTick(), 0.4, 1);
        range("attacks.retaliation.damage", attacks.retaliation().damage(), 0, 2048);
        range("animations.swim_speed", animations.swimSpeed(), 0.1, 5);
        range("animations.burst_speed", animations.burstSpeed(), 0.1, 5);
    }
}
