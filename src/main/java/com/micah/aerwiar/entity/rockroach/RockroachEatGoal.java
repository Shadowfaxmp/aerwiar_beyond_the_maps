package com.micah.aerwiar.entity.rockroach;

import com.micah.aerwiar.Aerwiar;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.EnumSet;
import net.minecraft.core.component.DataComponents;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.item.ItemEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;

import static com.micah.aerwiar.entity.rockroach.GargonRockroach.config;

@EventBusSubscriber(modid = Aerwiar.MODID)
public final class RockroachEatGoal extends Goal {
    private final GargonRockroach mob;
    private final ArrayDeque<ItemEntity> drops = new ArrayDeque<>();
    private int approachTicks, nextSearch;

    RockroachEatGoal(GargonRockroach mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDrops(LivingDropsEvent event) {
        if (event.getEntity() instanceof Mob && event.getSource().getEntity() instanceof GargonRockroach killer
                && !killer.level().isClientSide && config().behavior().eating().enabled()) {
            for (var drop : event.getDrops()) {
                if (drop.getItem().has(DataComponents.FOOD)) killer.eating.drops.add(drop);
            }
        }
    }

    @Override
    public boolean canUse() {
        // A fresh kill takes priority over scavenging and bypasses the search interval.
        if (canContinueToUse()) return true;
        var behavior = config().behavior();
        if (!behavior.eating().enabled() || mob.tickCount < nextSearch) return false;
        nextSearch = mob.tickCount + behavior.checkIntervalTicks();
        double radius = behavior.eating().searchRadiusBlocks();
        mob.level().getEntitiesOfClass(ItemEntity.class, mob.getBoundingBox().inflate(radius),
                item -> item.isAlive() && item.getItem().has(DataComponents.FOOD)
                        && mob.distanceToSqr(item) <= radius * radius && mob.hasLineOfSight(item))
                .stream().min(Comparator.comparingDouble(mob::distanceToSqr)).ifPresent(drops::add);
        return !drops.isEmpty();
    }

    @Override
    public boolean canContinueToUse() {
        if (!config().behavior().eating().enabled()) {
            drops.clear();
            if (!mob.mouthFood().isEmpty()) mob.finishEating(false);
            return false;
        }
        if (!mob.mouthFood().isEmpty()) return true;
        while (!drops.isEmpty()) {
            var drop = drops.element();
            if (drop.isAlive() && drop.isAddedToLevel() && drop.level() == mob.level()
                    && drop.getItem().has(DataComponents.FOOD)) return true;
            drops.remove();
        }
        return false;
    }

    @Override public boolean requiresUpdateEveryTick() { return true; }

    @Override
    public void stop() {
        mob.getNavigation().stop();
        mob.finishEating(false);
        approachTicks = 0;
    }

    @Override
    public void tick() {
        if (!canContinueToUse()) {
            stop();
            return;
        }
        if (!mob.mouthFood().isEmpty()) {
            if (mob.actionAge() < mob.duration()) return;
            mob.finishEating(true);
            mob.playSound(SoundEvents.GENERIC_EAT, 1, 1);
            if (!canContinueToUse()) return;
        }
        var drop = drops.element();
        var behavior = config().behavior();
        var eating = behavior.eating();
        mob.getLookControl().setLookAt(drop, 30, 30);
        mob.lookAt(drop, 180, 90);
        if (mob.distanceTo(drop) > eating.rangeBlocks() || !mob.hasLineOfSight(drop)) {
            if (approachTicks >= eating.approachTimeoutTicks()) {
                drops.remove();
                nextSearch = mob.tickCount + eating.approachTimeoutTicks();
                stop();
            } else if (approachTicks++ % behavior.repathTicks() == 0) {
                mob.getNavigation().moveTo(drop, behavior.pursuitSpeedMultiplier());
            }
            return;
        }
        mob.getNavigation().stop();
        approachTicks = 0;
        var remaining = drop.getItem().copy();
        var bite = remaining.split(1);
        if (remaining.isEmpty()) {
            drop.discard();
            drops.remove();
        } else {
            drop.setItem(remaining);
        }
        mob.startEating(bite);
    }
}
