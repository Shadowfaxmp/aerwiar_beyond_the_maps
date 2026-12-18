package com.micah.aerwiar.entity.fang;

import com.micah.aerwiar.entity.fang.infantry.Fang;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

import java.util.Comparator;
import java.util.EnumSet;

final class FangCampGoal extends Goal {
    private static final int FIRE_CAPACITY = 4;
    private final AbstractFang fang;
    private BlockPos fire;
    // The host remembers the site even when combat or a full fire interrupts the builder.
    private BlockPos site;
    private long siteDay;

    BlockPos firePosition() {
        if (site != null && (siteDay != fang.level().getDayTime() / 24000L
                || !fang.level().hasChunkAt(site)
                || !(fang.level().getBlockState(site).getBlock() instanceof CampfireBlock))) site = null;
        return site;
    }

    private void claim(BlockPos pos) {
        fire = pos.immutable();
        var host = fang.campHost().campGoal;
        if (host.firePosition() == null) {
            host.site = fire;
            host.siteDay = fang.level().getDayTime() / 24000L;
        }
    }

    private BlockPos reservedSeat;
    private boolean settled;
    private boolean cooking;
    private long retry;
    private long deadline;
    private long risingUntil;

    FangCampGoal(AbstractFang fang) {
        this.fang = fang;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override public boolean requiresUpdateEveryTick() { return true; }

    @Override
    public boolean canUse() {
        return fang.camping() && fang.onGround() && fang.level().getGameTime() >= retry;
    }

    @Override
    public boolean canContinueToUse() {
        return fire != null && fang.canCamp() && (fang.camping() || fang.isSeated()
                || fang.level().getGameTime() < risingUntil);
    }

    @Override
    public void start() {
        fang.getNavigation().stop();
        var level = fang.level();
        retry = level.getGameTime() + 40;
        deadline = level.getGameTime() + 160;
        int radius = fang.night.searchRadiusBlocks();
        boolean build = EventHooks.canEntityGrief(level, fang);
        boolean availableFire = fang.campHost().campfirePosition() != null;
        boolean builder = fang instanceof Fang infantry ? infantry.buildsCamp()
                : level.getEntitiesOfClass(Fang.class, fang.getBoundingBox().inflate(radius),
                        other -> other.isAlive() && !other.isNoAi() && other.campNight()).isEmpty();
        for (var pos : BlockPos.withinManhattan(fang.blockPosition(), radius, 2, radius)) {
            if (pos.distSqr(fang.blockPosition()) > radius * radius || !level.hasChunkAt(pos)
                    || !level.getWorldBorder().isWithinBounds(pos)) continue;
            var state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof CampfireBlock) || state.getValue(CampfireBlock.WATERLOGGED)
                    || (!build && !state.getValue(CampfireBlock.LIT))) continue;
            availableFire = true;
            if (fang instanceof Fang && full(pos, true)) continue;
            if ((near(pos) && visible(fang.position(), pos)) || approach(pos)) {
                claim(pos);
                return;
            }
        }
        if (!build || !builder || availableFire) return;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            var pos = fang.blockPosition().relative(side, 2);
            if (!level.hasChunkAt(pos) || !level.getWorldBorder().isWithinBounds(pos)
                    || !level.isEmptyBlock(pos) || !level.isEmptyBlock(pos.above())
                    || !level.isEmptyBlock(pos.relative(side.getOpposite()))
                    || !level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)
                    || !level.getEntities(fang, new AABB(pos)).isEmpty()) continue;
            if (level.setBlockAndUpdate(pos, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true))) {
                claim(pos);
                fang.playSound(SoundEvents.FLINTANDSTEEL_USE, 1, 1);
                return;
            }
        }
    }

    private boolean full(BlockPos pos, boolean countBystanders) {
        // Include incoming campers even when their own search radius is larger than ours.
        return fang.level().getEntitiesOfClass(AbstractFang.class, new AABB(pos).inflate(20),
                other -> other != fang && other.isAlive() && (other.campGoal.fire == null
                        ? countBystanders && other.campGoal.near(pos)
                        : pos.equals(other.campGoal.fire))).size() >= FIRE_CAPACITY;
    }

    private boolean near(BlockPos pos) {
        double distance = fang.position().distanceToSqr(Vec3.atBottomCenterOf(pos));
        return distance >= 1.5 && distance <= 7 && Math.abs(fang.getY() - pos.getY()) < 0.6;
    }

    private boolean visible(Vec3 feet, BlockPos pos) {
        var hit = fang.level().clip(new ClipContext(feet.add(0, 0.75, 0), pos.getCenter(),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, fang));
        return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(pos);
    }

    private boolean approach(BlockPos pos) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            var seat = pos.relative(side, 2);
            if (approachSeat(pos, seat)) return true;
        }
        if (fang instanceof Fang) {
            for (var seat : BlockPos.betweenClosed(pos.offset(-2, 0, -2), pos.offset(2, 0, 2))) {
                if (seat.getX() != pos.getX() && seat.getZ() != pos.getZ()
                        && seat.distSqr(pos) <= 7 && approachSeat(pos, seat)) return true;
            }
        }
        return false;
    }

    private boolean approachSeat(BlockPos pos, BlockPos seat) {
        if (!fang.level().hasChunkAt(seat) || !visible(Vec3.atBottomCenterOf(seat), pos)
                || !fang.level().getEntities(fang, new AABB(seat)).isEmpty()) return false;
        var path = fang.getNavigation().createPath(seat, 0);
        return path != null && path.canReach() && fang.getNavigation().moveTo(path, 1);
    }

    @Override
    public void tick() {
        if (fire == null) return;
        var level = fang.level();
        long now = level.getGameTime();
        if (!fang.camping()) {
            if (fang.isSeated()) {
                fang.seatedAt(-2);
                risingUntil = now + AbstractFang.SIT_TICKS;
            }
            return;
        }
        var state = level.getBlockState(fire);
        if (!(state.getBlock() instanceof CampfireBlock) || state.getValue(CampfireBlock.WATERLOGGED)) {
            stop();
            return;
        }
        // Leaders choose fires independently. Yield an infantry spot if one joins a full camp.
        if (fang instanceof Fang && (now + fang.getId()) % 20 == 0 && full(fire, false)) {
            stop();
            return;
        }
        if (reservedSeat != null) {
            if (!usableSlab(reservedSeat) || now >= deadline) {
                stop();
                return;
            }
            var top = reservedSeat.getCenter();
            if (fang.position().distanceToSqr(top) > 0.64) {
                if (fang.getNavigation().isDone()) stop();
                return;
            }
            fang.setPos(top);
            reservedSeat = null;
            fang.seatedAt(now);
        }
        if (!near(fire) || !fang.onGround() || (!fang.isSeated() && !visible(fang.position(), fire))) {
            if (fang.isSeated() || now >= deadline || fang.getNavigation().isDone()) stop();
            return;
        }
        fang.getNavigation().stop();
        if (!state.getValue(CampfireBlock.LIT)) {
            if (!EventHooks.canEntityGrief(level, fang)
                    || !level.setBlockAndUpdate(fire, state.setValue(CampfireBlock.LIT, true))) {
                stop();
                return;
            }
            fang.playSound(SoundEvents.FLINTANDSTEEL_USE, 1, 1);
        }
        Vec3 center = fire.getCenter();
        fang.getLookControl().setLookAt(center.x, center.y, center.z, 30, 30);
        fang.setYRot(fang.getYHeadRot());
        fang.setYBodyRot(fang.getYRot());
        if (!settled) {
            settled = true;
            // Stand, sit on the ground, or sit on a slab for this entire visit.
            int choice = fang.getRandom().nextInt(fang.night.slabSeatingEnabled() ? 3 : 2);
            if (choice == 2) {
                if (fang instanceof Fang && reuseSlab()) return;
                placeSeat();
            }
            if (choice != 0) fang.seatedAt(now);
        }
        if (fang.isSeated() && fang.eatsSeated()) fang.loafGoal.eatAtCamp();
        if (!cooking && fang.night.cookingEnabled() && now % 20 == 0
                && level.getBlockEntity(fire) instanceof CampfireBlockEntity campfire
                && EventHooks.canEntityGrief(level, fang)) {
            var flesh = fang instanceof Fang infantry ? infantry.cookingFlesh() : new ItemStack(Items.ROTTEN_FLESH);
            if (flesh.isEmpty()) return;
            campfire.getCookableRecipe(flesh).ifPresent(recipe ->
                    cooking = campfire.placeFood(fang, flesh, recipe.value().getCookingTime()));
        }
    }

    private boolean reuseSlab() {
        var seats = BlockPos.betweenClosedStream(fire.offset(-2, 0, -2), fire.offset(2, 0, 2))
                .filter(this::usableSlab).map(BlockPos::immutable)
                .sorted(Comparator.comparingDouble(pos -> fang.position().distanceToSqr(pos.getCenter())))
                .toList();
        for (var seat : seats) {
            var path = fang.getNavigation().createPath(seat, 0);
            if (fang.position().distanceToSqr(seat.getCenter()) <= 0.64
                    || path != null && path.canReach() && fang.getNavigation().moveTo(path, 1)) {
                reservedSeat = seat;
                deadline = fang.level().getGameTime() + 160;
                return true;
            }
        }
        return false;
    }

    private boolean usableSlab(BlockPos seat) {
        var level = fang.level();
        double distance = seat.distSqr(fire);
        if (distance < 2 || distance > 5 || !level.hasChunkAt(seat)
                || !level.getWorldBorder().isWithinBounds(seat)) return false;
        var state = level.getBlockState(seat);
        if (!(state.getBlock() instanceof SlabBlock) || state.getValue(SlabBlock.TYPE) != SlabType.BOTTOM
                || state.getValue(SlabBlock.WATERLOGGED)) return false;
        var top = seat.getCenter();
        var bounds = fang.getBoundingBox().move(top.subtract(fang.position()));
        return visible(top, fire) && level.noCollision(fang, bounds)
                && level.getEntities(fang, bounds).isEmpty()
                && level.getEntitiesOfClass(AbstractFang.class, new AABB(seat).inflate(6),
                        other -> other != fang && seat.equals(other.campGoal.reservedSeat)).isEmpty();
    }

    private void placeSeat() {
        var level = fang.level();
        var seat = fang.blockPosition();
        if (!level.isEmptyBlock(seat) || !level.getWorldBorder().isWithinBounds(seat)
                || !level.getBlockState(seat.below()).isFaceSturdy(level, seat.below(), Direction.UP)
                || !level.getEntities(fang, new AABB(seat)).isEmpty()
                || !EventHooks.canEntityGrief(level, fang)) return;

        var top = seat.getCenter();
        double distance = top.distanceToSqr(Vec3.atBottomCenterOf(fire));
        if (distance < 1.5 || distance > 7 || !visible(top, fire)
                || !level.noCollision(fang, fang.getBoundingBox().move(top.subtract(fang.position())))) return;
        if (level.setBlockAndUpdate(seat, Blocks.POLISHED_BLACKSTONE_SLAB.defaultBlockState())) {
            fang.setPos(top);
            fang.playSound(SoundEvents.STONE_PLACE, 1, 1);
        }
    }

    @Override
    public void stop() {
        if (fang.isSeated() && fang.eatsSeated()) fang.loafGoal.stopEating();
        fire = null;
        reservedSeat = null;
        settled = false;
        cooking = false;
        risingUntil = 0;
        fang.seatedAt(-1);
        fang.getNavigation().stop();
    }
}
