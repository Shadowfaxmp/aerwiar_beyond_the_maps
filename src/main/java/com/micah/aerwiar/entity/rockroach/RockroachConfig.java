package com.micah.aerwiar.entity.rockroach;

import com.micah.aerwiar.config.AttackEffect;
import com.micah.aerwiar.config.MobAttributes;
import com.micah.aerwiar.config.MobSettings;
import net.minecraft.world.entity.LivingEntity;

import static com.micah.aerwiar.config.MobSettings.range;

public record RockroachConfig(MobAttributes attributes, Behavior behavior, Attacks attacks, Spawning spawning,
                              Animations animations) implements MobSettings {
    public record Behavior(boolean targetPlayers, boolean targetPassiveMobs, int checkIntervalTicks,
                           double targetChance, double pursuitSpeedMultiplier, int repathTicks, int unseenTicks,
                           boolean wanderEnabled, double wanderSpeedMultiplier, Eating eating) {}

    public record Eating(boolean enabled, double rangeBlocks, double searchRadiusBlocks,
                         int durationTicks, int approachTimeoutTicks) {}

    public record Attacks(Melee bite, Melee sting, Spray spray) {}

    public record Melee(boolean enabled, double damage, double rangeBlocks, int contactTicks,
                        int durationTicks, int cooldownTicks) {
        void validate(String path) {
            range(path + ".damage", damage, 0, 2048);
            range(path + ".range_blocks", rangeBlocks, 0.1, 16);
            range(path + ".duration_ticks", durationTicks, 2, 1200);
            range(path + ".contact_ticks", contactTicks, 1, durationTicks - 1);
            range(path + ".cooldown_ticks", cooldownTicks, 1, 72000);
        }
    }

    public record Spray(boolean enabled, double minRangeBlocks, double maxRangeBlocks, int startTicks,
                        int minDurationTicks, int maxDurationTicks, int endTicks, int cooldownTicks,
                        Effects effects) {}

    public record Effects(AttackEffect nausea, AttackEffect slowness, AttackEffect weakness, AttackEffect poison) {
        void apply(LivingEntity source, LivingEntity target) {
            nausea.apply(source, target);
            slowness.apply(source, target);
            weakness.apply(source, target);
            poison.apply(source, target);
        }
    }

    public record Spawning(SpawnGroup group, int minY, int maxY, boolean requireCover) {}
    public record Animations(float idleSpeed, float walkStrideBlocks, float runStrideBlocks,
                             float runThresholdBlocksPerTick, float sprayLoopSpeed) {}

    @Override public SpawnGroup spawnGroup() { return spawning.group; }

    @Override
    public void validate() {
        attributes.validate();
        range("behavior.check_interval_ticks", behavior.checkIntervalTicks, 1, 1200);
        range("behavior.target_chance", behavior.targetChance, 0, 1);
        range("behavior.pursuit_speed_multiplier", behavior.pursuitSpeedMultiplier, 0.01, 5);
        range("behavior.repath_ticks", behavior.repathTicks, 1, 1200);
        range("behavior.unseen_ticks", behavior.unseenTicks, 1, 72000);
        range("behavior.wander_speed_multiplier", behavior.wanderSpeedMultiplier, 0.01, 5);
        range("behavior.eating.range_blocks", behavior.eating.rangeBlocks, 0.5, 8);
        range("behavior.eating.search_radius_blocks", behavior.eating.searchRadiusBlocks, 0.5, 32);
        range("behavior.eating.duration_ticks", behavior.eating.durationTicks, 2, 1200);
        range("behavior.eating.approach_timeout_ticks", behavior.eating.approachTimeoutTicks, 1, 72000);
        attacks.bite.validate("attacks.bite");
        attacks.sting.validate("attacks.sting");
        Spray spray = attacks.spray;
        range("attacks.spray.min_range_blocks", spray.minRangeBlocks, 0, 32);
        range("attacks.spray.max_range_blocks", spray.maxRangeBlocks, 0.1, 32);
        if (spray.maxRangeBlocks <= spray.minRangeBlocks) {
            throw new IllegalArgumentException("attacks.spray.max_range_blocks must exceed attacks.spray.min_range_blocks");
        }
        range("attacks.spray.start_ticks", spray.startTicks, 1, 1200);
        range("attacks.spray.min_duration_ticks", spray.minDurationTicks, 1, 1200);
        range("attacks.spray.max_duration_ticks", spray.maxDurationTicks, spray.minDurationTicks, 1200);
        range("attacks.spray.end_ticks", spray.endTicks, 1, 1200);
        range("attacks.spray.cooldown_ticks", spray.cooldownTicks, 1, 72000);
        spray.effects.nausea.validate("attacks.spray.effects.nausea");
        spray.effects.slowness.validate("attacks.spray.effects.slowness");
        spray.effects.weakness.validate("attacks.spray.effects.weakness");
        spray.effects.poison.validate("attacks.spray.effects.poison");
        spawning.group.validate();
        range("spawning.min_y", spawning.minY, -2032, 2031);
        range("spawning.max_y", spawning.maxY, spawning.minY, 2031);
        range("animations.idle_speed", animations.idleSpeed, 0.01, 10);
        range("animations.walk_stride_blocks", animations.walkStrideBlocks, 0.1, 16);
        range("animations.run_stride_blocks", animations.runStrideBlocks, 0.1, 16);
        range("animations.run_threshold_blocks_per_tick", animations.runThresholdBlocksPerTick, 0.01, 1);
        range("animations.spray_loop_speed", animations.sprayLoopSpeed, 0.01, 10);
    }
}
