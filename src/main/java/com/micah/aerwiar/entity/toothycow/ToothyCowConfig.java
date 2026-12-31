package com.micah.aerwiar.entity.toothycow;

import com.micah.aerwiar.config.AttackEffect;
import com.micah.aerwiar.config.MobAttributes;
import com.micah.aerwiar.config.MobSettings;
import net.minecraft.world.level.dimension.DimensionType;

import static com.micah.aerwiar.config.MobSettings.range;

public record ToothyCowConfig(MobAttributes attributes, Behavior behavior, Attacks attacks, Spawning spawning,
                              Animations animations) implements MobSettings {
    public record Behavior(Targeting targeting, Herd herd, Rest rest, Gestures gestures, Wander wander, Look look) {}

    public record Targeting(boolean players, boolean otherMobs, boolean retaliate, boolean spontaneous,
                            int minCheckTicks, int maxCheckTicks, double noticeRangeBlocks, float chance,
                            int warningTicks, int playerAngerTicks, int reacquireTicks, double playerPursuitMultiplier,
                            double sprintSpeedMultiplier, int unreachableTicks, int unseenTicks,
                            int repathTicks, int stalledRepathTicks) {}
    public record Herd(boolean enabled, int minCheckTicks, int maxCheckTicks, double searchRadiusBlocks,
                       double searchHeightBlocks, double spacingBlocks, double separationBufferBlocks,
                       boolean alertsEnabled, double alertRadiusBlocks, float alertChance, int alertCooldownTicks) {}
    public record Rest(boolean enabled, int minIntervalTicks, int maxIntervalTicks, int minDurationTicks,
                       int maxDurationTicks, int postureTicks, double wakeRadiusBlocks,
                       double wakeSpeedBlocksPerTick, float wakeFallBlocks) {}
    public record Gestures(boolean enabled, int minIntervalTicks, int maxIntervalTicks, int scanTicks,
                           int shakeTicks, float shakeChance) {}
    public record Wander(boolean enabled, double speedMultiplier, int intervalTicks, float waterChance,
                         float pasturePreference, boolean avoidHazards, boolean floatInWater) {}
    public record Look(boolean enabled, float playerRangeBlocks, float playerChance, float mobRangeBlocks,
                       float mobChance) {}

    public record Attacks(Bite bite, Charge charge) {}
    public record Bite(boolean enabled, float chance, double damage, double rangeBlocks, double minFacingCosine,
                       int contactTicks, int durationTicks, int cooldownTicks, double knockback, AttackEffect effect) {
        boolean available() { return enabled && chance > 0; }
    }
    public record Charge(boolean enabled, float chance, double damage, double minRangeBlocks, double maxRangeBlocks,
                         double maxHeightDifferenceBlocks, boolean openAgainstPlayers, double backstepBlocksPerTick,
                         int backstepLimitTicks, double speedMultiplier, double knockback,
                         double minLaunchHeightBlocks, double maxLaunchHeightBlocks, int windupTicks,
                         int minContactTicks, int maxDurationTicks, int cooldownTicks, int recoveryTicks, int blockedRetryTicks,
                         float turnDegreesPerTick, float pivotDegreesPerTick, float pivotAngleDegrees,
                         AttackEffect effect) {
        boolean available() { return enabled && chance > 0; }
    }

    public record Spawning(SpawnGroup group, int minY, int maxY, int minLight, boolean requireSky,
                           boolean requireAnimalGround) {}
    public record Animations(float idleSpeed, float walkSpeed, float restingSpeed, float chargeSpeed, float pivotSpeed) {}

    @Override public SpawnGroup spawnGroup() { return spawning.group; }

    @Override
    public void validate() {
        attributes.validate();
        validateBehavior();
        validateAttacks();
        spawning.group.validate();
        range("spawning.min_y", spawning.minY, DimensionType.MIN_Y, DimensionType.MAX_Y);
        range("spawning.max_y", spawning.maxY, spawning.minY, DimensionType.MAX_Y);
        range("spawning.min_light", spawning.minLight, 0, 15);
        range("animations.idle_speed", animations.idleSpeed, 0.01, 10);
        range("animations.walk_speed", animations.walkSpeed, 0.01, 10);
        range("animations.resting_speed", animations.restingSpeed, 0.01, 10);
        range("animations.charge_speed", animations.chargeSpeed, 0.01, 10);
        range("animations.pivot_speed", animations.pivotSpeed, 0.01, 10);
    }

    private void validateBehavior() {
        Targeting t = behavior.targeting;
        range("behavior.targeting.min_check_ticks", t.minCheckTicks, 1, 1_000_000);
        range("behavior.targeting.max_check_ticks", t.maxCheckTicks, t.minCheckTicks, 1_000_000);
        range("behavior.targeting.notice_range_blocks", t.noticeRangeBlocks, 0, 128);
        range("behavior.targeting.chance", t.chance, 0, 1);
        range("behavior.targeting.warning_ticks", t.warningTicks, 1, 1200);
        range("behavior.targeting.player_anger_ticks", t.playerAngerTicks, 1, 10_000_000);
        range("behavior.targeting.reacquire_ticks", t.reacquireTicks, 1, 1_000_000);
        range("behavior.targeting.player_pursuit_multiplier", t.playerPursuitMultiplier, 0.1, 10);
        range("behavior.targeting.sprint_speed_multiplier", t.sprintSpeedMultiplier, 0.01, 10);
        range("behavior.targeting.unreachable_ticks", t.unreachableTicks, 1, 1_000_000);
        range("behavior.targeting.unseen_ticks", t.unseenTicks, 1, 1_000_000);
        range("behavior.targeting.repath_ticks", t.repathTicks, 1, 1200);
        range("behavior.targeting.stalled_repath_ticks", t.stalledRepathTicks, 1, 1200);

        Herd h = behavior.herd;
        range("behavior.herd.min_check_ticks", h.minCheckTicks, 1, 1_000_000);
        range("behavior.herd.max_check_ticks", h.maxCheckTicks, h.minCheckTicks, 1_000_000);
        range("behavior.herd.search_radius_blocks", h.searchRadiusBlocks, 1, 64);
        range("behavior.herd.search_height_blocks", h.searchHeightBlocks, 0, 64);
        range("behavior.herd.spacing_blocks", h.spacingBlocks, 0, h.searchRadiusBlocks);
        range("behavior.herd.separation_buffer_blocks", h.separationBufferBlocks, 0, h.searchRadiusBlocks);
        range("behavior.herd.alert_radius_blocks", h.alertRadiusBlocks, 0, 64);
        range("behavior.herd.alert_chance", h.alertChance, 0, 1);
        range("behavior.herd.alert_cooldown_ticks", h.alertCooldownTicks, 1, 1_000_000);

        Rest r = behavior.rest;
        range("behavior.rest.min_interval_ticks", r.minIntervalTicks, 1, 1_000_000);
        range("behavior.rest.max_interval_ticks", r.maxIntervalTicks, r.minIntervalTicks, 1_000_000);
        range("behavior.rest.min_duration_ticks", r.minDurationTicks, 1, 1_000_000);
        range("behavior.rest.max_duration_ticks", r.maxDurationTicks, r.minDurationTicks, 1_000_000);
        range("behavior.rest.posture_ticks", r.postureTicks, 1, 1200);
        range("behavior.rest.wake_radius_blocks", r.wakeRadiusBlocks, 0, 64);
        range("behavior.rest.wake_speed_blocks_per_tick", r.wakeSpeedBlocksPerTick, 0, 10);
        range("behavior.rest.wake_fall_blocks", r.wakeFallBlocks, 0.01, 64);

        Gestures g = behavior.gestures;
        range("behavior.gestures.min_interval_ticks", g.minIntervalTicks, 1, 1_000_000);
        range("behavior.gestures.max_interval_ticks", g.maxIntervalTicks, g.minIntervalTicks, 1_000_000);
        range("behavior.gestures.scan_ticks", g.scanTicks, 1, 1200);
        range("behavior.gestures.shake_ticks", g.shakeTicks, 1, 1200);
        range("behavior.gestures.shake_chance", g.shakeChance, 0, 1);

        Wander w = behavior.wander;
        range("behavior.wander.speed_multiplier", w.speedMultiplier, 0.01, 10);
        range("behavior.wander.interval_ticks", w.intervalTicks, 1, 1_000_000);
        range("behavior.wander.water_chance", w.waterChance, 0, 1);
        range("behavior.wander.pasture_preference", w.pasturePreference, -100, 100);
        range("behavior.look.player_range_blocks", behavior.look.playerRangeBlocks, 0.1, 64);
        range("behavior.look.player_chance", behavior.look.playerChance, 0, 1);
        range("behavior.look.mob_range_blocks", behavior.look.mobRangeBlocks, 0.1, 64);
        range("behavior.look.mob_chance", behavior.look.mobChance, 0, 1);
    }

    private void validateAttacks() {
        Bite b = attacks.bite;
        range("attacks.bite.chance", b.chance, 0, 1);
        range("attacks.bite.damage", b.damage, 0, 2048);
        range("attacks.bite.range_blocks", b.rangeBlocks, 0.01, 32);
        range("attacks.bite.min_facing_cosine", b.minFacingCosine, -1, 1);
        range("attacks.bite.duration_ticks", b.durationTicks, 2, 1200);
        range("attacks.bite.contact_ticks", b.contactTicks, 1, b.durationTicks - 1);
        range("attacks.bite.cooldown_ticks", b.cooldownTicks, 1, 1_000_000);
        range("attacks.bite.knockback", b.knockback, 0, 10);
        b.effect.validate("attacks.bite.effect");

        Charge c = attacks.charge;
        range("attacks.charge.chance", c.chance, 0, 1);
        range("attacks.charge.damage", c.damage, 0, 2048);
        range("attacks.charge.min_range_blocks", c.minRangeBlocks, 0, 64);
        range("attacks.charge.max_range_blocks", c.maxRangeBlocks, Math.max(0.1, c.minRangeBlocks), 64);
        range("attacks.charge.max_height_difference_blocks", c.maxHeightDifferenceBlocks, 0, 16);
        range("attacks.charge.backstep_blocks_per_tick", c.backstepBlocksPerTick, 0.01, 1);
        range("attacks.charge.backstep_limit_ticks", c.backstepLimitTicks, 0, 1200);
        range("attacks.charge.speed_multiplier", c.speedMultiplier, 0.01, 10);
        range("attacks.charge.knockback", c.knockback, 0, 10);
        range("attacks.charge.min_launch_height_blocks", c.minLaunchHeightBlocks, 0, 32);
        range("attacks.charge.max_launch_height_blocks", c.maxLaunchHeightBlocks, c.minLaunchHeightBlocks, 32);
        range("attacks.charge.windup_ticks", c.windupTicks, 1, 1200);
        range("attacks.charge.min_contact_ticks", c.minContactTicks, 0, 1200);
        if (c.maxDurationTicks != 0) {
            range("attacks.charge.max_duration_ticks", c.maxDurationTicks, c.minContactTicks + 1, 1_000_000);
        }
        range("attacks.charge.cooldown_ticks", c.cooldownTicks, 1, 1_000_000);
        range("attacks.charge.recovery_ticks", c.recoveryTicks, 1, 1200);
        range("attacks.charge.blocked_retry_ticks", c.blockedRetryTicks, 1, 1200);
        range("attacks.charge.turn_degrees_per_tick", c.turnDegreesPerTick, 0.01, 180);
        range("attacks.charge.pivot_degrees_per_tick", c.pivotDegreesPerTick, 0.01, 180);
        range("attacks.charge.pivot_angle_degrees", c.pivotAngleDegrees, 1, 180);
        c.effect.validate("attacks.charge.effect");
    }
}
