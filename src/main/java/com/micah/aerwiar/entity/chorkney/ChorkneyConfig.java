package com.micah.aerwiar.entity.chorkney;

import com.micah.aerwiar.config.MobAttributes;
import com.micah.aerwiar.config.MobSettings;

import static com.micah.aerwiar.config.MobSettings.range;

public record ChorkneyConfig(MobAttributes attributes, Behavior behavior, Spawning spawning,
                             Animations animations) implements MobSettings {
    public record Behavior(boolean tamingEnabled, double riddenWalkMultiplier,
                           boolean waterRunningEnabled, double waterMinSpeed,
                           double jumpStrength, boolean airJumpEnabled, double jumpRetention,
                           double minimumBoost, int boostRecoveryTicks, int jumpCooldownTicks,
                           boolean glideEnabled, double glideDropBlocks, double glideFallSpeed,
                           boolean flapEnabled, double flapFallSpeed, double flapBoost, int flapCooldownTicks) {}
    public record Spawning(SpawnGroup group) {}
    public record Animations(double playbackSpeed) {}

    @Override public SpawnGroup spawnGroup() { return spawning.group(); }

    @Override public void validate() {
        attributes.validate();
        spawnGroup().validate();
        range("behavior.ridden_walk_multiplier", behavior.riddenWalkMultiplier(), 0.01, 0.99);
        range("behavior.water_min_speed", behavior.waterMinSpeed(), 0.01, 2);
        range("behavior.jump_strength", behavior.jumpStrength(), 0.1, 2);
        range("behavior.jump_retention", behavior.jumpRetention(), 0.01, 0.99);
        range("behavior.minimum_boost", behavior.minimumBoost(), 0.01, behavior.jumpRetention());
        range("behavior.boost_recovery_ticks", behavior.boostRecoveryTicks(), 1, 1200);
        range("behavior.jump_cooldown_ticks", behavior.jumpCooldownTicks(), 1, 1200);
        range("behavior.glide_drop_blocks", behavior.glideDropBlocks(), 0.1, 32);
        range("behavior.glide_fall_speed", behavior.glideFallSpeed(), 0.04, 1);
        range("behavior.flap_fall_speed", behavior.flapFallSpeed(), 0.032, behavior.glideFallSpeed());
        range("behavior.flap_boost", behavior.flapBoost(), 0, 1);
        range("behavior.flap_cooldown_ticks", behavior.flapCooldownTicks(), 1, 1200);
        range("animations.playback_speed", animations.playbackSpeed(), 0.25, 4);
    }
}
