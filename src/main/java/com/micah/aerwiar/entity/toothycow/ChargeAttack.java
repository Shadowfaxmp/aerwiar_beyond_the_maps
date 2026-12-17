package com.micah.aerwiar.entity.toothycow;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import static com.micah.aerwiar.entity.toothycow.CowState.*;
import static com.micah.aerwiar.entity.toothycow.CowTuning.*;

final class ChargeAttack {
    private final ToothyCow cow;
    private int readyAt;
    private Vec3 direction;

    ChargeAttack(ToothyCow cow) {
        this.cow = cow;
    }

    boolean tryStart(LivingEntity target, double distance, boolean opening) {
        if (cow.tickCount < readyAt || (!opening && distance < CHARGE_MIN) || distance > CHARGE_MAX
                || !cow.onGround() || cow.getDeltaMovement().y > 0.1 || Math.abs(cow.getY() - target.getY()) > 0.75) return false;
        direction = target.position().subtract(cow.position()).multiply(1, 0, 1).normalize();
        if (direction.lengthSqr() == 0) return false;

        // A melee provocation needs a run-up. If cornered, commit to a shorter rush instead.
        if (opening && distance < CHARGE_MIN && (cow.state() != BACKING_UP || cow.stateAge() < BACKSTEP_LIMIT)
                && clearStep(-BACKSTEP_SPEED - cow.getBbWidth() / 2)) {
            cow.getNavigation().stop();
            CowCombatGoal.face(cow, direction);
            cow.enter(BACKING_UP);
            cow.setDeltaMovement(direction.scale(-BACKSTEP_SPEED).add(0, cow.getDeltaMovement().y, 0));
            return true;
        }
        // Prefer pathfinding on broken ground, even if the target is visible above an obstacle.
        for (double d = 0.5; d < distance - 1; d += 0.5) {
            if (!clearStep(d)) {
                readyAt = cow.tickCount + 10;
                return false;
            }
        }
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
        if (cow.state() != CHARGE_WINDUP && (cow.horizontalCollision || !cow.onGround()
                || !cow.getSensing().hasLineOfSight(target))) {
            recover();
            return false;
        }
        if (!steer(target)) return false;

        Vec3 horns = cow.position().add(direction.scale(0.92)).add(0, 0.96, 0);
        AABB contact = AABB.ofSize(horns, 0.95, 1.05, 0.95);
        if (contact.intersects(target.getBoundingBox()) && cow.hasLineOfSight(target)) {
            // Even a point-blank rush must be visible before the impact and recovery.
            if (cow.stateAge() < 2) return false;
            recover(); // Leave CHARGING before damage callbacks. This charge can never hit twice.
            cow.playSound(CowSounds.IMPACT, 1, 0.9F);
            boolean hit = target.hurt(cow.damageSources().mobAttack(cow), CHARGE_DAMAGE);
            if (hit) target.knockback(CHARGE_KNOCKBACK, -direction.x, -direction.z);
            return hit;
        }

        // Ground travel at ordinary block friction is about 0.48 blocks/tick per unit of movement speed.
        double speed = cow.getAttributeValue(Attributes.MOVEMENT_SPEED) * CHARGE_SPEED * 0.48;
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

    /** Use the same bounded heading for the body, horn contact, velocity and knockback. */
    private boolean steer(LivingEntity target) {
        Vec3 delta = target.position().subtract(cow.position());
        float yaw = cow.getYRot();
        float error = delta.horizontalDistanceSqr() < 1.0E-6 ? 0
                : Mth.wrapDegrees(CowCombatGoal.yawTo(delta) - yaw);
        if (cow.state() == CHARGING && Math.abs(error) >= PIVOT_ANGLE) {
            // Leaving CHARGING brakes the cow. A miss is still part of this attack.
            cow.enter(CHARGE_TURN);
            return false;
        }

        float limit = cow.state() == CHARGING ? CHARGE_TURN_RATE : PIVOT_TURN_RATE;
        float turn = Mth.clamp(error, -limit, limit);
        yaw += turn;
        CowCombatGoal.face(cow, yaw);
        direction = Vec3.directionFromRotation(0, yaw);
        if (cow.state() == CHARGING) return true;

        if (cow.state() == CHARGE_WINDUP && cow.stateAge() < WINDUP) return false;
        if (!cow.onGround() || !cow.getSensing().hasLineOfSight(target)) {
            cow.enter(PURSUING);
            return false;
        }
        // Finish turning before accelerating. A pivot skips the usual cooldown and long windup.
        if (Math.abs(error) > CHARGE_TURN_RATE) return false;
        cow.enter(CHARGING);
        return true;
    }

    private void recover() {
        readyAt = cow.tickCount + CHARGE_COOLDOWN;
        cow.enter(RECOVERING);
    }
}
