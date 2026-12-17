package com.micah.aerwiar.entity.toothycow;

import java.util.Comparator;
import java.util.EnumSet;
import net.minecraft.world.entity.ai.goal.Goal;

import static com.micah.aerwiar.entity.toothycow.CowTuning.*;

final class HerdGoal extends Goal {
    private final ToothyCow cow;
    private ToothyCow neighbour;
    private int nextCheck;

    HerdGoal(ToothyCow cow) {
        this.cow = cow;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        if (!cow.onGround() || cow.tickCount < nextCheck || cow.getTarget() != null) return false;
        nextCheck = cow.tickCount + cow.getRandom().nextIntBetweenInclusive(100, 220);
        neighbour = cow.level().getEntitiesOfClass(ToothyCow.class, cow.getBoundingBox().inflate(16, 5, 16),
                        other -> other != cow && other.isAlive() && other.getTarget() == null && cow.hasLineOfSight(other))
                .stream().min(Comparator.comparingDouble(cow::distanceToSqr)).orElse(null);
        return neighbour != null && cow.distanceTo(neighbour) > HERD_SPACING + 2;
    }

    @Override
    public void start() {
        cow.getNavigation().moveTo(neighbour, WANDER_SPEED);
    }

    @Override
    public boolean canContinueToUse() {
        return neighbour.isAlive() && neighbour.getTarget() == null && cow.getTarget() == null
                && cow.distanceTo(neighbour) > HERD_SPACING && !cow.getNavigation().isDone();
    }

    @Override
    public void stop() {
        cow.getNavigation().stop();
        neighbour = null;
    }
}
