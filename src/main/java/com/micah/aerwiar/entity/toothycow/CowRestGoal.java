package com.micah.aerwiar.entity.toothycow;

import java.util.EnumSet;
import net.minecraft.world.entity.ai.goal.Goal;

import static com.micah.aerwiar.entity.toothycow.CowState.*;
import static com.micah.aerwiar.entity.toothycow.ToothyCow.config;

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
        var rest = config().behavior().rest();
        nextRest = cow.tickCount + cow.getRandom().nextIntBetweenInclusive(rest.minIntervalTicks(), rest.maxIntervalTicks());
    }

    private void scheduleGesture() {
        var gestures = config().behavior().gestures();
        nextGesture = cow.tickCount + cow.getRandom().nextIntBetweenInclusive(gestures.minIntervalTicks(), gestures.maxIntervalTicks());
    }

    private boolean disturbed() {
        var rest = config().behavior().rest();
        double radius = rest.wakeRadiusBlocks();
        double speed = rest.wakeSpeedBlocksPerTick();
        return cow.getDeltaMovement().horizontalDistanceSqr() > speed * speed
                || cow.level().getNearestPlayer(cow.getX(), cow.getY(), cow.getZ(), radius,
                        e -> !e.isSpectator() && e.isAlive() && cow.distanceToSqr(e) < radius * radius && cow.hasLineOfSight(e)) != null;
    }

    private boolean readyToRest() {
        return config().behavior().rest().enabled() && cow.tickCount >= nextRest && !disturbed();
    }

    @Override
    public boolean canUse() {
        return cow.getTarget() == null && cow.onGround() && !cow.isInWaterOrBubble() && !cow.isOnFire()
                && cow.getNavigation().isDone() && cow.hurtTime == 0
                && ((config().behavior().gestures().enabled() && cow.tickCount >= nextGesture) || readyToRest());
    }

    @Override
    public void start() {
        cow.getNavigation().stop();
        if (readyToRest()) {
            var rest = config().behavior().rest();
            restLength = cow.getRandom().nextIntBetweenInclusive(rest.minDurationTicks(), rest.maxDurationTicks());
            cow.enter(LYING_DOWN);
        } else {
            cow.enter(cow.getRandom().nextFloat() < config().behavior().gestures().shakeChance() ? ANGRY : LOOKING);
        }
        scheduleGesture();
    }

    @Override
    public boolean canContinueToUse() {
        var behavior = config().behavior();
        return cow.getTarget() == null && !cow.isOnFire() && !cow.isInWaterOrBubble() && cow.fallDistance < behavior.rest().wakeFallBlocks()
                && switch (cow.state()) {
                    case LOOKING, ANGRY -> behavior.gestures().enabled() && cow.stateAge() < cow.actionTicks();
                    case LYING_DOWN, RESTING -> behavior.rest().enabled();
                    case STANDING_UP -> cow.stateAge() < cow.actionTicks();
                    default -> false;
                };
    }

    @Override public boolean requiresUpdateEveryTick() { return true; }

    @Override
    public void tick() {
        if (cow.getTarget() != null) return;
        if (cow.state() == LYING_DOWN && cow.stateAge() >= cow.actionTicks()) cow.enter(RESTING);
        if (cow.state() == RESTING && (cow.stateAge() >= restLength || disturbed())) cow.enter(STANDING_UP);
    }

    @Override
    public void stop() {
        if (cow.tickCount >= nextRest) scheduleRest();
        if (cow.getTarget() == null) cow.enter(IDLE);
    }
}
