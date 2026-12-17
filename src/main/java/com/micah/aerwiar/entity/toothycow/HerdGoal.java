package com.micah.aerwiar.entity.toothycow;

import java.util.Comparator;
import java.util.EnumSet;
import net.minecraft.world.entity.ai.goal.Goal;

import static com.micah.aerwiar.entity.toothycow.ToothyCow.config;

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
        var herd = config().behavior().herd();
        if (!herd.enabled() || !cow.onGround() || cow.tickCount < nextCheck || cow.getTarget() != null) return false;
        nextCheck = cow.tickCount + cow.getRandom().nextIntBetweenInclusive(herd.minCheckTicks(), herd.maxCheckTicks());
        var area = cow.getBoundingBox().inflate(herd.searchRadiusBlocks(), herd.searchHeightBlocks(), herd.searchRadiusBlocks());
        neighbour = cow.level().getEntitiesOfClass(ToothyCow.class, area,
                        other -> other != cow && other.isAlive() && other.getTarget() == null && cow.hasLineOfSight(other))
                .stream().min(Comparator.comparingDouble(cow::distanceToSqr)).orElse(null);
        return neighbour != null && cow.distanceTo(neighbour) > herd.spacingBlocks() + herd.separationBufferBlocks();
    }

    @Override
    public void start() {
        cow.getNavigation().moveTo(neighbour, config().behavior().wander().speedMultiplier());
    }

    @Override
    public boolean canContinueToUse() {
        var herd = config().behavior().herd();
        return herd.enabled() && neighbour.isAlive() && neighbour.getTarget() == null && cow.getTarget() == null
                && cow.distanceTo(neighbour) > herd.spacingBlocks() && !cow.getNavigation().isDone();
    }

    @Override
    public void stop() {
        cow.getNavigation().stop();
        neighbour = null;
    }
}
