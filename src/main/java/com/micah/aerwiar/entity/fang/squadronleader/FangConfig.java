package com.micah.aerwiar.entity.fang.squadronleader;

import com.micah.aerwiar.entity.fang.AbstractFang;

import com.micah.aerwiar.config.MobAttributes;
import com.micah.aerwiar.config.MobSettings;

import static com.micah.aerwiar.config.MobSettings.range;

public record FangConfig(MobAttributes attributes, Behavior behavior, Attacks attacks, Spawning spawning) implements MobSettings {
    public record Spawning(boolean enabled, int firstDay, int minIntervalTicks, int maxIntervalTicks,
                           double chance, int minInfantry, int maxInfantry) {
        void validate() {
            range("spawning.first_day", firstDay, 0, Integer.MAX_VALUE);
            range("spawning.min_interval_ticks", minIntervalTicks, 1, Integer.MAX_VALUE - 1);
            range("spawning.max_interval_ticks", maxIntervalTicks, minIntervalTicks, Integer.MAX_VALUE - 1);
            range("spawning.chance", chance, 0, 1);
            range("spawning.min_infantry", minInfantry, 1, 64);
            range("spawning.max_infantry", maxInfantry, minInfantry, 64);
        }
    }

    public record Travel(boolean enabled, int intervalTicks, int distanceBlocks, double speedMultiplier) {}
    public record Behavior(Travel travel, boolean attackOnSight, boolean retaliate, double pursuitSpeedMultiplier,
                           AbstractFang.Night night, AbstractFang.Maggotloaf maggotloaf, AbstractFang.Alert alert) {}
    public record Attacks(Attack swipe, Attack combo, Attack lunge, Attack spear, float spearSpeedBlocksPerTick) {}
    public record Attack(boolean enabled, float damage, double rangeBlocks, int cooldownTicks) {
        void validate(String path, double maxRange) {
            range(path + ".damage", damage, 0, 2048);
            range(path + ".range_blocks", rangeBlocks, 0.5, maxRange);
            range(path + ".cooldown_ticks", cooldownTicks, 1, 12000);
        }
    }

    @Override
    public void validate() {
        attributes.validate();
        range("behavior.travel.interval_ticks", behavior.travel().intervalTicks(), 20, 72000);
        range("behavior.travel.distance_blocks", behavior.travel().distanceBlocks(), 10, 96);
        range("behavior.travel.speed_multiplier", behavior.travel().speedMultiplier(), 0.1, 4);
        spawning.validate();
        behavior.alert().validate();
        behavior.maggotloaf().validate();
        behavior.night().validate();
        range("behavior.pursuit_speed_multiplier", behavior.pursuitSpeedMultiplier(), 0.1, 3);
        attacks.swipe().validate("attacks.swipe", 8);
        attacks.combo().validate("attacks.combo", 8);
        attacks.lunge().validate("attacks.lunge", 8);
        attacks.spear().validate("attacks.spear", 64);
        range("attacks.spear_speed_blocks_per_tick", attacks.spearSpeedBlocksPerTick(), 0.5, 5);
    }
}
