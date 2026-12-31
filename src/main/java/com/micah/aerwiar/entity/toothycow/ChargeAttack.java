package com.micah.aerwiar.entity.toothycow;

import com.micah.aerwiar.Aerwiar;
import com.micah.aerwiar.config.DifficultyConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import static com.micah.aerwiar.entity.toothycow.CowState.*;
import static com.micah.aerwiar.entity.toothycow.ToothyCow.config;

final class ChargeAttack {
    private static final ResourceKey<DamageType> CHARGE_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(Aerwiar.MODID, "toothy_cow_charge"));
    private final ToothyCow cow;
    private int readyAt, launchedAt;
    private double launchDistance;
    private Vec3 direction;

    ChargeAttack(ToothyCow cow) {
        this.cow = cow;
    }

    boolean roll() {
        var charge = config().attacks().charge();
        if (charge.chance() == 1 || cow.getRandom().nextFloat() < charge.chance()) return true;
        // A failed opening roll must not immediately retry as an ordinary charge.
        readyAt = Math.max(readyAt, cow.tickCount + DifficultyConfig.current().cooldownTicks(charge.cooldownTicks()));
        return false;
    }

    boolean tryStart(LivingEntity target, double distance, boolean opening) {
        var charge = config().attacks().charge();
        if (!charge.available() || cow.tickCount < readyAt
                || (!opening && distance < charge.minRangeBlocks()) || distance > charge.maxRangeBlocks()
                || !cow.onGround() || cow.getDeltaMovement().y > 0.1
                || Math.abs(cow.getY() - target.getY()) > charge.maxHeightDifferenceBlocks()) return false;
        direction = target.position().subtract(cow.position()).multiply(1, 0, 1).normalize();
        if (direction.lengthSqr() == 0) return false;

        // A melee provocation needs a run-up. If cornered, commit to a shorter rush instead.
        if (opening && distance < charge.minRangeBlocks() && charge.backstepLimitTicks() > 0
                && (cow.state() != BACKING_UP || cow.stateAge() < charge.backstepLimitTicks())
                && clearStep(-charge.backstepBlocksPerTick() - cow.getBbWidth() / 2)) {
            cow.getNavigation().stop();
            CowCombatGoal.face(cow, direction);
            cow.enter(BACKING_UP);
            cow.setDeltaMovement(direction.scale(-charge.backstepBlocksPerTick()).add(0, cow.getDeltaMovement().y, 0));
            return true;
        }
        // Prefer pathfinding on broken ground, even if the target is visible above an obstacle.
        for (double d = 0.5; d < distance - 1; d += 0.5) {
            if (!clearStep(d)) {
                readyAt = cow.tickCount + charge.blockedRetryTicks();
                return false;
            }
        }
        if (!opening && !roll()) return false;
        cow.getNavigation().stop();
        CowCombatGoal.face(cow, direction);
        cow.enter(CHARGE_WINDUP);
        cow.playSound(CowSounds.WINDUP, 1, 0.8F);
        return true;
    }

    private boolean clearStep(double distance) {
        Vec3 offset = direction.scale(distance);
        BlockPos feet = BlockPos.containing(cow.position().add(offset));
        BlockPos below = feet.below();
        BlockState ground = cow.level().getBlockState(below);
        BlockState block = cow.level().getBlockState(feet);
        return ground.isFaceSturdy(cow.level(), below, Direction.UP) && !ground.is(Blocks.MAGMA_BLOCK)
                && block.getFluidState().isEmpty() && !block.is(BlockTags.FIRE) && !block.is(Blocks.SWEET_BERRY_BUSH)
                && cow.level().noCollision(cow, cow.getBoundingBox().move(offset));
    }

    boolean tick(LivingEntity target) {
        var charge = config().attacks().charge();
        boolean expired = charge.maxDurationTicks() > 0 && cow.tickCount - launchedAt >= charge.maxDurationTicks();
        if (cow.state() != CHARGE_WINDUP && (expired || cow.horizontalCollision || !cow.onGround()
                || !cow.getSensing().hasLineOfSight(target))) {
            recover();
            return false;
        }
        if (!steer(target)) return false;

        Vec3 horns = cow.position().add(direction.scale(0.92)).add(0, 0.96, 0);
        AABB contact = AABB.ofSize(horns, 0.95, 1.05, 0.95);
        if (contact.intersects(target.getBoundingBox()) && cow.hasLineOfSight(target)) {
            // Even a point-blank rush must be visible before the impact and recovery.
            if (cow.stateAge() < charge.minContactTicks()) return false;
            recover(); // Leave CHARGING before damage callbacks. This charge can never hit twice.
            cow.playSound(CowSounds.IMPACT, 1, 0.9F);
            float damage = (float)(charge.damage() * DifficultyConfig.current().damage());
            boolean hit = target.hurt(cow.damageSources().source(CHARGE_DAMAGE, cow), damage);
            if (hit) {
                if (charge.knockback() > 0) target.knockback(charge.knockback(), -direction.x, -direction.z);
                launch(target, charge);
                charge.effect().apply(cow, target);
            }
            return hit;
        }

        // Ground travel at ordinary block friction is about 0.48 blocks/tick per unit of movement speed.
        double speed = cow.getAttributeValue(Attributes.MOVEMENT_SPEED) * charge.speedMultiplier() * 0.48;
        if (speed < 0.003 || !clearStep(speed)) {
            recover();
            return false;
        }
        cow.setDeltaMovement(direction.scale(speed).add(0, cow.getDeltaMovement().y, 0));
        if (cow.tickCount % 3 == 0 && cow.level() instanceof ServerLevel server) {
            BlockState ground = server.getBlockState(cow.getOnPos());
            server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), cow.getX(), cow.getY() + 0.1,
                    cow.getZ(), 3, 0.23, 0.08, 0.23, 0.035);
        }
        return false;
    }

    private void launch(LivingEntity target, ToothyCowConfig.Charge charge) {
        double span = charge.maxRangeBlocks() - charge.minRangeBlocks();
        double fraction = span > 0 ? Mth.clamp((launchDistance - charge.minRangeBlocks()) / span, 0, 1) : 0;
        double height = Mth.lerp(fraction, charge.minLaunchHeightBlocks(), charge.maxLaunchHeightBlocks());
        if (height <= 0) return;

        // Find the lowest initial speed that reaches the requested height under vanilla gravity and drag.
        double low = 0, high = 3.9; // Maximum velocity sent in a motion packet.
        for (int i = 0; i < 14; i++) {
            double speed = (low + high) / 2;
            double rise = 0;
            for (double v = speed; v > 0 && rise < height; v = (v - 0.08) * 0.98) rise += v;
            if (rise < height) low = speed;
            else high = speed;
        }
        Vec3 motion = target.getDeltaMovement();
        target.setDeltaMovement(motion.x, high, motion.z);
        target.hurtMarked = true;
    }

    /** Use the same bounded heading for the body, horn contact, velocity and knockback. */
    private boolean steer(LivingEntity target) {
        var charge = config().attacks().charge();
        Vec3 delta = target.position().subtract(cow.position());
        float yaw = cow.getYRot();
        float error = delta.horizontalDistanceSqr() < 1.0E-6 ? 0
                : Mth.wrapDegrees(CowCombatGoal.yawTo(delta) - yaw);
        if (cow.state() == CHARGING && Math.abs(error) >= charge.pivotAngleDegrees()) {
            // Leaving CHARGING brakes the cow. A miss is still part of this attack.
            cow.enter(CHARGE_TURN);
            return false;
        }

        float limit = cow.state() == CHARGING ? charge.turnDegreesPerTick() : charge.pivotDegreesPerTick();
        float turn = Mth.clamp(error, -limit, limit);
        yaw += turn;
        CowCombatGoal.face(cow, yaw);
        direction = Vec3.directionFromRotation(0, yaw);
        if (cow.state() == CHARGING) return true;

        if (cow.state() == CHARGE_WINDUP && cow.stateAge() < cow.actionTicks()) return false;
        if (!cow.onGround() || !cow.getSensing().hasLineOfSight(target)) {
            cow.enter(PURSUING);
            return false;
        }
        // Finish turning before accelerating. A pivot skips the usual cooldown and long windup.
        if (Math.abs(error) > charge.turnDegreesPerTick()) return false;
        if (cow.state() == CHARGE_WINDUP) {
            launchedAt = cow.tickCount;
            launchDistance = delta.horizontalDistance();
        }
        cow.enter(CHARGING);
        return true;
    }

    private void recover() {
        readyAt = cow.tickCount + DifficultyConfig.current().cooldownTicks(config().attacks().charge().cooldownTicks());
        cow.enter(RECOVERING);
    }
}
