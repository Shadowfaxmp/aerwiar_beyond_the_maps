package com.micah.aerwiar.entity.ponkfin;

import com.micah.aerwiar.Aerwiar;
import com.micah.aerwiar.config.MobConfigs;
import java.util.EnumSet;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.Dolphin;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

@EventBusSubscriber(modid = Aerwiar.MODID)
public final class SeagrassJumpGoal extends Goal {
    private static final String SIGNALED = "aerwiar:ponkfin_signaled";
    private final Ponkfin fish;
    private int deadline;

    SeagrassJumpGoal(Ponkfin fish) {
        this.fish = fish;
        setFlags(EnumSet.of(Flag.MOVE, Flag.JUMP));
    }

    // Notify the whole pod before any one dolphin can pick up and toss the item again.
    @SubscribeEvent
    public static void onSplash(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof ItemEntity item) || item.level().isClientSide
                || !item.isAlive() || !item.getItem().is(Items.SEAGRASS) || !item.isInWater()
                || item.getPersistentData().getBoolean(SIGNALED)) return;
        item.getPersistentData().putBoolean(SIGNALED, true);
        if (item.getOwner() instanceof Dolphin || !enabled()) return;
        double radius = MobConfigs.PONKFIN.get().behavior().seagrassJump().radiusBlocks();
        for (var fish : item.level().getEntitiesOfClass(Ponkfin.class, item.getBoundingBox().inflate(radius))) {
            if (fish.isAlive() && fish.isInWater() && fish.distanceToSqr(item) <= radius * radius) {
                fish.respondToSeagrass();
            }
        }
    }

    private static boolean enabled() {
        var behavior = MobConfigs.PONKFIN.get().behavior();
        return behavior.jumpEnabled() && behavior.seagrassJump().enabled();
    }

    void request() {
        deadline = fish.tickCount + MobConfigs.PONKFIN.get().behavior().seagrassJump().timeoutTicks();
    }

    @Override public boolean canUse() {
        return fish.tickCount < deadline && enabled() && fish.isInWater();
    }

    @Override public boolean requiresUpdateEveryTick() { return true; }

    @Override public void tick() {
        fish.getNavigation().stop();
        var jump = MobConfigs.PONKFIN.get().behavior().seagrassJump();
        var above = fish.blockPosition().above();
        boolean surface = !fish.level().getFluidState(above).is(FluidTags.WATER);
        if (surface && !fish.level().noCollision(fish, fish.getBoundingBox().expandTowards(0, 4, 0))) {
            deadline = 0;
            return;
        }
        // Rise in separate columns so the pack doesn't crowd a single launch point.
        var drift = fish.getDeltaMovement().scale(0.6);
        fish.setDeltaMovement(drift.x, surface ? jump.launchSpeedBlocksPerTick() : jump.riseSpeedBlocksPerTick(), drift.z);
        if (surface) {
            deadline = 0;
            fish.playJump(true);
            fish.playSound(SoundEvents.DOLPHIN_JUMP, 1, 1);
        }
    }
}
