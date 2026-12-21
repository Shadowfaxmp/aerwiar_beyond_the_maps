package com.micah.aerwiar.entity.armadiller;

import com.micah.aerwiar.config.MobAttributes;
import com.micah.aerwiar.config.MobSettings;

import static com.micah.aerwiar.config.MobSettings.range;

public record ArmadillerConfig(MobAttributes attributes, Behavior behavior, Spawning spawning,
                               Animations animations) implements MobSettings {
    public record Behavior(boolean curlEnabled, double threatRadiusBlocks, boolean cocoaEnabled,
                           double cocoaRadiusBlocks, double approachSpeed, int approachTimeoutTicks,
                           double eatReachBlocks, boolean wanderEnabled, double wanderSpeed) {}
    public record Spawning(SpawnGroup group) {}
    public record Animations(float curlSpeed, int uncurlTicks, int eatTicks, float walkSpeed, float runSpeed) {}

    @Override public SpawnGroup spawnGroup() { return spawning.group(); }

    @Override public void validate() {
        attributes.validate();
        spawnGroup().validate();
        range("behavior.threat_radius_blocks", behavior.threatRadiusBlocks(), 1, 64);
        range("behavior.cocoa_radius_blocks", behavior.cocoaRadiusBlocks(), 1, attributes.followRangeBlocks());
        range("behavior.approach_speed", behavior.approachSpeed(), 0.1, 4);
        range("behavior.approach_timeout_ticks", behavior.approachTimeoutTicks(), 1, 1200);
        range("behavior.eat_reach_blocks", behavior.eatReachBlocks(), 0.5, Math.min(3, behavior.cocoaRadiusBlocks()));
        range("behavior.wander_speed", behavior.wanderSpeed(), 0.1, 4);
        range("animations.curl_speed", animations.curlSpeed(), 0.1, 5);
        range("animations.uncurl_ticks", animations.uncurlTicks(), 2, 100);
        range("animations.eat_ticks", animations.eatTicks(), 10, 480);
        range("animations.walk_speed", animations.walkSpeed(), 0.1, 5);
        range("animations.run_speed", animations.runSpeed(), 0.1, 5);
    }
}
