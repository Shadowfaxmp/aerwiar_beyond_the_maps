package com.micah.aerwiar.entity.thwap;

import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;

final class ThwapAnimationController extends AnimationController<GardenThwap> {
    // The alert clip ends in the relaxed standing pose.
    private static final RawAnimation IDLE = RawAnimation.begin().thenPlayAndHold("alert");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("trot");
    private static final RawAnimation WADDLE = RawAnimation.begin().thenLoop("waddle");
    private static final RawAnimation RUN = RawAnimation.begin().thenLoop("run");
    private static final RawAnimation JUMP = RawAnimation.begin().thenPlayAndHold("jump");
    private static final RawAnimation EAT = RawAnimation.begin().thenPlayAndHold("eat_ground");
    private static final RawAnimation DIG = RawAnimation.begin().thenPlayAndHold("burrow");
    private static final RawAnimation UP = RawAnimation.begin().thenPlayAndHold("peek_up");
    private static final RawAnimation DOWN = RawAnimation.begin().thenPlayAndHold("peek_down");

    ThwapAnimationController(GardenThwap mob) {
        super(mob, "body", 0, ThwapAnimationController::select);
    }

    private static PlayState select(AnimationState<GardenThwap> frame) {
        return frame.setAndContinue(switch (frame.getAnimatable().action()) {
            // Limb swing tracks actual travel even when a slow waddle falls below GeckoLib's velocity threshold.
            case FREE -> frame.getLimbSwingAmount() < 0.02F ? IDLE : switch (frame.getAnimatable().gait()) {
                case WADDLE -> WADDLE;
                case RUN -> RUN;
                case REST, WALK -> WALK;
            };
            case RUN -> RUN;
            case JUMP -> JUMP;
            case EAT -> EAT;
            case BURROW, EMERGE -> DIG;
            case HIDDEN, PEEK -> UP;
            case DOWN -> DOWN;
        });
    }

    @Override protected double adjustTick(double tick) {
        double local = super.adjustTick(tick);
        if (animationState != State.RUNNING || animatable.duration() == 0) return local;
        double age = animatable.age() + tick - Math.floor(tick);
        double progress = Math.min(1, age / animatable.duration());
        return switch (animatable.action()) {
            case JUMP -> progress * 20.8;
            case EAT -> progress * 36;
            case BURROW -> progress * 18.4;
            case EMERGE -> (1 - progress) * 18.4;
            case HIDDEN -> 0;
            case PEEK -> Math.min(8.99, age);
            case DOWN -> progress * 8;
            default -> local;
        };
    }
}
