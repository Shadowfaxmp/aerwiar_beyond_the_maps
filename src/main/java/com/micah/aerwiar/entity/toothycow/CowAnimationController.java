package com.micah.aerwiar.entity.toothycow;

import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.animation.PlayState;

/** One full-body track. Synced state and start time also reach observers who arrive mid-attack. */
final class CowAnimationController extends AnimationController<ToothyCow> {
    CowAnimationController(ToothyCow cow) {
        super(cow, "body", 3, CowAnimationController::select);
    }

    private static PlayState select(AnimationState<ToothyCow> frame) {
        CowState state = frame.getAnimatable().state();
        if ((state == CowState.WALKING || state == CowState.PURSUING) && frame.getLimbSwingAmount() < 0.04F) {
            state = CowState.IDLE;
        }
        int blendTicks = switch (state) {
            case BITING -> 0;
            case IDLE, WALKING, ALERT, WARNING, PURSUING, BACKING_UP, RECOVERING -> 3;
            default -> 1;
        };
        frame.getController().transitionLength(blendTicks);
        return frame.setAndContinue(state.animation);
    }

    @Override
    protected double adjustTick(double tick) {
        double local = super.adjustTick(tick);
        CowState state = animatable.state();
        if (animationState != State.RUNNING || !state.animation.equals(currentRawAnimation)) return local;

        float partial = (float)(tick - Math.floor(tick));
        if (!state.loop) {
            double speed = state == CowState.CHARGE_WINDUP ? (double)CowTuning.SHAKE_DURATION / CowTuning.WINDUP : 1;
            return (animatable.stateAge() + partial) * speed;
        }
        if (state == CowState.WALKING || state == CowState.PURSUING || state == CowState.BACKING_UP) {
            // Vanilla advances limb swing ~4 units per block. The 24-tick walk covers about one block.
            double phase = (animatable.walkAnimation.position(partial) * 6) % 24;
            return state == CowState.BACKING_UP ? 24 - phase : phase;
        }
        if (state == CowState.CHARGING) return ((animatable.stateAge() + partial) * 1.5) % 12;
        // A planted pivot needs footwork even though there is no forward limb swing.
        if (state == CowState.CHARGE_TURN) return ((animatable.stateAge() + partial) * 2) % 24;
        return local;
    }
}
