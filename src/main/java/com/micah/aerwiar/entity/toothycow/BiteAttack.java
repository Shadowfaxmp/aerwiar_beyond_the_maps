package com.micah.aerwiar.entity.toothycow;

import com.micah.aerwiar.config.DifficultyConfig;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

import static com.micah.aerwiar.entity.toothycow.ToothyCow.config;

final class BiteAttack {
    private final ToothyCow cow;
    private int readyAt;
    private Vec3 facing;

    BiteAttack(ToothyCow cow) {
        this.cow = cow;
    }

    boolean inReach(LivingEntity target) {
        var bite = config().attacks().bite();
        return bite.available()
                && target.getBoundingBox().distanceToSqr(cow.position().add(0, 1, 0)) <= bite.rangeBlocks() * bite.rangeBlocks();
    }

    void tryStart() {
        if (cow.tickCount < readyAt) return;
        facing = cow.getForward().multiply(1, 0, 1).normalize();
        // Let the cow regain its footing after knockback before committing to a bite.
        if (cow.getDeltaMovement().dot(facing) < -0.05 || !cow.onGround() && !cow.isInWater()) return;
        var bite = config().attacks().bite();
        readyAt = cow.tickCount + DifficultyConfig.current().cooldownTicks(bite.cooldownTicks());
        if (bite.chance() < 1 && cow.getRandom().nextFloat() >= bite.chance()) return;
        cow.enter(CowState.BITING);
    }

    boolean tick(LivingEntity target) {
        var bite = config().attacks().bite();
        CowCombatGoal.face(cow, facing);
        if (!bite.available() || cow.stateAge() >= cow.actionTicks()) {
            cow.enter(CowState.PURSUING);
        } else if (cow.stateAge() == cow.contactTicks()) {
            // Only damage on the synced jaw closure tick. No catch-up hits.
            cow.playSound(CowSounds.BITE, 0.9F, 0.85F);
            Vec3 delta = target.position().subtract(cow.position()).multiply(1, 0, 1);
            if (inReach(target) && cow.hasLineOfSight(target) && delta.normalize().dot(facing) >= bite.minFacingCosine()) {
                float damage = (float)cow.getAttributeValue(Attributes.ATTACK_DAMAGE);
                boolean hit = target.hurt(cow.damageSources().mobAttack(cow), damage);
                if (hit) {
                    if (bite.knockback() > 0) target.knockback(bite.knockback(), -facing.x, -facing.z);
                    bite.effect().apply(cow, target);
                }
                return hit;
            }
        }
        return false;
    }
}
