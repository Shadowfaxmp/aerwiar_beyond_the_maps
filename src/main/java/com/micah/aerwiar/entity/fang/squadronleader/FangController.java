package com.micah.aerwiar.entity.fang.squadronleader;

import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;

final class FangController extends AnimationController<FangSquadronLeader> {
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.big_fang.walk");
    private static final RawAnimation RUN = RawAnimation.begin().thenLoop("animation.big_fang.run");
    private static final RawAnimation SWIM = RawAnimation.begin().thenLoop("animation.big_fang.swim");
    private static final RawAnimation DEATH = RawAnimation.begin().thenPlayAndHold("animation.big_fang.death");

    FangController(FangSquadronLeader mob) {
        super(mob, "body", 0, frame -> {
            if (!mob.isAlive()) return frame.setAndContinue(DEATH);
            if (mob.action().clip != null) return frame.setAndContinue(mob.action().clip);
            if (mob.campAnimation() != null) return frame.setAndContinue(mob.campAnimation());
            if (!frame.isMoving()) return PlayState.STOP;
            if (mob.isInDeepWater()) return frame.setAndContinue(SWIM);
            return frame.setAndContinue(mob.walkAnimation.speed() > 0.5F ? RUN : WALK);
        });
    }

    @Override
    protected double adjustTick(double tick) {
        double local = super.adjustTick(tick);
        if (animationState == State.RUNNING && currentRawAnimation != null && currentRawAnimation == animatable.action().clip)
            return Math.max(0, animatable.age() + tick - Math.floor(tick));
        return currentRawAnimation == DEATH ? local * 27 / 20 : local;
    }
}
