package com.micah.aerwiar.entity.rockroach;

import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;

final class RockroachAnimationController extends AnimationController<GargonRockroach> {
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation ALERT = RawAnimation.begin().thenPlay("alert").thenLoop("idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
    private static final RawAnimation RUN = RawAnimation.begin().thenLoop("run");
    private static final RawAnimation JUMP = RawAnimation.begin().thenPlayAndHold("jump");
    private static final RawAnimation EAT = RawAnimation.begin().thenLoop("eat");
    private static final RawAnimation BITE = RawAnimation.begin().thenPlayAndHold("bite");
    private static final RawAnimation STING = RawAnimation.begin().thenPlayAndHold("sting");
    private static final RawAnimation START = RawAnimation.begin().thenPlayAndHold("spray_start");
    private static final RawAnimation LOOP = RawAnimation.begin().thenLoop("spray_loop");
    private static final RawAnimation END = RawAnimation.begin().thenPlayAndHold("spray_end");

    RockroachAnimationController(GargonRockroach mob) {
        super(mob, "body", 2, RockroachAnimationController::select);
    }

    private static PlayState select(AnimationState<GargonRockroach> frame) {
        var mob = frame.getAnimatable();
        frame.getController().transitionLength(mob.action() == GargonRockroach.Action.FREE ? 2 : 0);
        return frame.setAndContinue(switch (mob.action()) {
            case EAT -> EAT;
            case BITE -> BITE;
            case STING -> STING;
            case SPRAY_START -> START;
            case SPRAY_LOOP -> LOOP;
            case SPRAY_END -> END;
            case FREE -> {
                if (!mob.onGround() && !mob.isInWater()) yield JUMP;
                float speed = mob.travel.speed(frame.getPartialTick());
                if (speed < 0.005F) yield mob.isAggressive() ? ALERT : IDLE;
                yield speed < mob.runThreshold() ? WALK : RUN;
            }
        });
    }

    @Override
    protected double adjustTick(double tick) {
        double local = super.adjustTick(tick);
        if (animationState != State.RUNNING) return local;
        float partial = (float)(tick - Math.floor(tick));
        double age = animatable.actionAge() + partial;
        if (currentRawAnimation == IDLE) return local * animatable.idleSpeed();
        if (currentRawAnimation == WALK || currentRawAnimation == RUN) {
            boolean run = currentRawAnimation == RUN;
            double cycles = animatable.travel.position(partial) / animatable.stride(run);
            return (cycles % 1) * (run ? 10 : 20);
        }
        if (currentRawAnimation == LOOP) return (age * animatable.spraySpeed()) % 8;
        // Map the server contact tick to the authored impact frame even after timing edits.
        int duration = animatable.duration();
        if (duration <= 0) return local;
        if (currentRawAnimation == EAT) return age * 40 / duration;
        if (currentRawAnimation == START) return age * 16 / duration;
        if (currentRawAnimation == END) return age * 10 / duration;
        int contact = animatable.contact();
        if (contact > 0 && (currentRawAnimation == BITE || currentRawAnimation == STING)) {
            int impact = currentRawAnimation == BITE ? 7 : 8;
            int recovery = currentRawAnimation == BITE ? 7 : 10;
            return age < contact ? age * impact / contact : impact + (age - contact) * recovery / (duration - contact);
        }
        return local;
    }
}
