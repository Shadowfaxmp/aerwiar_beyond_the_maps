package com.micah.aerwiar.entity.fang.squadronleader;

import com.micah.aerwiar.entity.fang.AbstractFang;

import com.micah.aerwiar.config.MobAttributes;
import com.micah.aerwiar.config.MobSettings;

import static com.micah.aerwiar.config.MobSettings.range;

public record FangConfig(MobAttributes attributes, Behavior behavior, Attacks attacks) implements MobSettings {
    public record Behavior(boolean attackOnSight, boolean retaliate, double pursuitSpeedMultiplier,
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
