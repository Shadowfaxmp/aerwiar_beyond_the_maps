package com.micah.aerwiar.entity.fang.infantry;

import com.micah.aerwiar.entity.fang.AbstractFang;

import com.micah.aerwiar.config.MobAttributes;
import com.micah.aerwiar.config.MobSettings;

import static com.micah.aerwiar.config.MobSettings.range;

public record FangInfantryConfig(MobAttributes attributes, Behavior behavior, Attacks attacks, Animations animations,
                                 Spawning spawning) implements MobSettings {
    public record Spawning(int minRottenFlesh, int maxRottenFlesh) {}
    public record Animations(boolean campGesturesEnabled, int gestureIntervalTicks, boolean sniffEnabled,
                             int sniffRadiusBlocks, int sniffIntervalTicks) {}
    public record Squad(boolean followLeader, int regroupBlocks, boolean campRoles, int lookoutBlocks, boolean huntAnimals) {}
    public record Behavior(Squad squad, boolean attackOnSight, boolean retaliate, AbstractFang.Night night, AbstractFang.Maggotloaf maggotloaf, AbstractFang.Alert alert,
                           boolean openDoors, boolean climbLadders, boolean climbWalls, double climbSpeedBlocksPerTick,
                           boolean wander, double wanderSpeedMultiplier, boolean lookAround, Warning warning,
                           double pursuitSpeedMultiplier, boolean huntZombiesAtNight, boolean collectRottenFlesh) {}
    public record Warning(boolean enabled, double rangeBlocks, int intervalTicks) {}
    public record Attacks(Melee melee, Melee axe, Ranged bow, Ranged spear) {}
    public record Melee(boolean enabled, double damage, double rangeBlocks, int cooldownTicks) {
        void validate(String path) {
            range(path + ".damage", damage, 0, 2048);
            range(path + ".range_blocks", rangeBlocks, 1, 8);
            range(path + ".cooldown_ticks", cooldownTicks, 1, 12000);
        }
    }
    public record Ranged(boolean enabled, double damage, double rangeBlocks, int cooldownTicks,
                         float speedBlocksPerTick) {
        void validate(String path) {
            range(path + ".damage", damage, 0, 2048);
            range(path + ".cooldown_ticks", cooldownTicks, 1, 12000);
            range(path + ".range_blocks", rangeBlocks, 1, 64);
            range(path + ".speed_blocks_per_tick", speedBlocksPerTick, 0.5, 5);
        }
    }

    @Override
    public void validate() {
        attributes.validate();
        range("behavior.climb_speed_blocks_per_tick", behavior.climbSpeedBlocksPerTick(), 0.05, 0.5);
        range("behavior.squad.regroup_blocks", behavior.squad().regroupBlocks(), 12, 48);
        range("behavior.squad.lookout_blocks", behavior.squad().lookoutBlocks(), 5, behavior.squad().regroupBlocks() - 3);
        range("spawning.min_rotten_flesh", spawning.minRottenFlesh(), 0, 64);
        range("spawning.max_rotten_flesh", spawning.maxRottenFlesh(), spawning.minRottenFlesh(), 64);
        range("animations.gesture_interval_ticks", animations.gestureIntervalTicks(), 40, 12000);
        range("animations.sniff_radius_blocks", animations.sniffRadiusBlocks(), 1, 16);
        range("animations.sniff_interval_ticks", animations.sniffIntervalTicks(), 40, 12000);
        behavior.alert().validate();
        behavior.maggotloaf().validate();
        behavior.night().validate();
        range("behavior.wander_speed_multiplier", behavior.wanderSpeedMultiplier(), 0.1, 3);
        range("behavior.pursuit_speed_multiplier", behavior.pursuitSpeedMultiplier(), 0.1, 3);
        range("behavior.warning.range_blocks", behavior.warning().rangeBlocks(), 1, 64);
        range("behavior.warning.interval_ticks", behavior.warning().intervalTicks(), 30, 12000);
        attacks.melee().validate("attacks.melee");
        attacks.axe().validate("attacks.axe");
        attacks.bow().validate("attacks.bow");
        attacks.spear().validate("attacks.spear");
    }
}
