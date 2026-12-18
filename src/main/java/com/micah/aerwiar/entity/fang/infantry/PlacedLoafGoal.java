package com.micah.aerwiar.entity.fang.infantry;

import com.micah.aerwiar.Aerwiar;
import com.micah.aerwiar.MaggotloafBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

import java.util.EnumSet;

final class PlacedLoafGoal extends Goal {
    static final int BITE_TICKS = 32;
    private final Fang fang;
    private BlockPos target;
    private int nextSearch;
    private int chewing;
    private int deadline;

    PlacedLoafGoal(Fang fang) {
        this.fang = fang;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    int chewingTicks() { return chewing; }

    boolean active() { return target != null; }

    private boolean available(BlockPos pos) {
        var level = fang.level();
        if (!level.hasChunkAt(pos)) return false;
        var state = level.getBlockState(pos);
        if (!state.is(Aerwiar.MAGGOTLOAF_BLOCK.get())
                || state.getValue(MaggotloafBlock.BITES) >= state.getValue(MaggotloafBlock.FANG_LIMIT)
                || !pos.closerToCenterThan(fang.position(), fang.loafSettings().searchRadiusBlocks())) return false;
        var hit = level.clip(new ClipContext(fang.getEyePosition(), Vec3.atBottomCenterOf(pos).add(0, 0.03, 0),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, fang));
        return hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(pos);
    }

    @Override
    public boolean canUse() {
        if (fang.tickCount < nextSearch || !fang.canEatPlacedLoaf()) return false;
        nextSearch = fang.tickCount + 40;
        if (!EventHooks.canEntityGrief(fang.level(), fang)) return false;
        int radius = (int) Math.ceil(fang.loafSettings().searchRadiusBlocks());
        target = BlockPos.findClosestMatch(fang.blockPosition(), radius, radius, this::available).orElse(null);
        return target != null;
    }

    @Override
    public boolean canContinueToUse() {
        return fang.tickCount < deadline && fang.canEatPlacedLoaf() && available(target);
    }

    @Override public boolean requiresUpdateEveryTick() { return true; }
    @Override public void start() { deadline = fang.tickCount + 200; }

    @Override
    public void stop() {
        fang.getNavigation().stop();
        chewing = 0;
        target = null;
    }

    @Override
    public void tick() {
        var settings = fang.loafSettings();
        Vec3 center = Vec3.atBottomCenterOf(target);
        fang.getLookControl().setLookAt(center.x, center.y, center.z);
        if (!target.closerToCenterThan(fang.position(), settings.pickupRangeBlocks())) {
            chewing = 0;
            if (fang.getNavigation().isDone()) fang.getNavigation().moveTo(center.x, center.y, center.z, settings.speedMultiplier());
            return;
        }
        fang.getNavigation().stop();
        if (chewing == BITE_TICKS) chewing = 0;
        if (++chewing == BITE_TICKS) {
            // Other Fangs or players may have taken a bite during this chewing cycle.
            if (fang.canEatPlacedLoaf() && available(target) && EventHooks.canEntityGrief(fang.level(), fang)) {
                MaggotloafBlock.bite(fang.level(), target, fang.level().getBlockState(target), fang);
            }
        }
    }
}
