package com.micah.aerwiar.entity.toothycow;

import java.util.EnumSet;
import net.minecraft.world.entity.ai.goal.Goal;

import static com.micah.aerwiar.entity.toothycow.CowState.*;
import static com.micah.aerwiar.entity.toothycow.CowTuning.*;

/** Owns movement and gaze until the entire posture change or idle gesture finishes. */
final class CowRestGoal extends Goal {
    private final ToothyCow cow;
    private int nextRest, nextGesture, restLength;

    CowRestGoal(ToothyCow cow) {
        this.cow = cow;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        scheduleRest();
        scheduleGesture();
    }

    private void scheduleRest() {
        nextRest = cow.tickCount + cow.getRandom().nextIntBetweenInclusive(REST_INTERVAL_MIN, REST_INTERVAL_MAX);
    }

    private void scheduleGesture() {
        nextGesture = cow.tickCount + cow.getRandom().nextIntBetweenInclusive(FIDGET_MIN, FIDGET_MAX);
    }

    private boolean disturbed() {
        return cow.getDeltaMovement().horizontalDistanceSqr() > 0.01
                || cow.level().getNearestPlayer(cow.getX(), cow.getY(), cow.getZ(), 3,
                        e -> !e.isSpectator() && e.isAlive() && cow.distanceToSqr(e) < 9 && cow.hasLineOfSight(e)) != null;
    }

    @Override
    public boolean canUse() {
        return cow.getTarget() == null && cow.onGround() && !cow.isInWaterOrBubble() && !cow.isOnFire()
                && cow.getNavigation().isDone() && cow.hurtTime == 0
                && (cow.tickCount >= nextGesture || (cow.tickCount >= nextRest && !disturbed()));
    }

    @Override
    public void start() {
        cow.getNavigation().stop();
        if (cow.tickCount >= nextRest && !disturbed()) {
            restLength = cow.getRandom().nextIntBetweenInclusive(REST_MIN, REST_MAX);
            cow.enter(LYING_DOWN);
        } else {
            cow.enter(cow.getRandom().nextFloat() < SHAKE_CHANCE ? ANGRY : LOOKING);
        }
        scheduleGesture();
    }

    @Override
    public boolean canContinueToUse() {
        return cow.getTarget() == null && !cow.isOnFire() && !cow.isInWaterOrBubble() && cow.fallDistance < 0.2F
                && switch (cow.state()) {
                    case LOOKING -> cow.stateAge() < SCAN_DURATION;
                    case ANGRY -> cow.stateAge() < SHAKE_DURATION;
                    case LYING_DOWN, RESTING -> true;
                    case STANDING_UP -> cow.stateAge() < CHANGE_POSTURE;
                    default -> false;
                };
    }

    @Override public boolean requiresUpdateEveryTick() { return true; }

    @Override
    public void tick() {
        if (cow.getTarget() != null) return;
        if (cow.state() == LYING_DOWN && cow.stateAge() >= CHANGE_POSTURE) cow.enter(RESTING);
        if (cow.state() == RESTING && (cow.stateAge() >= restLength || disturbed())) cow.enter(STANDING_UP);
    }

    @Override
    public void stop() {
        if (cow.tickCount >= nextRest) scheduleRest();
        if (cow.getTarget() == null) cow.enter(IDLE);
    }
}
