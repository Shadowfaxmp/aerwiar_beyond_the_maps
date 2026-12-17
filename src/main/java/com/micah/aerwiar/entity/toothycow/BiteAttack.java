package com.micah.aerwiar.entity.toothycow;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

import static com.micah.aerwiar.entity.toothycow.CowTuning.*;

final class BiteAttack {
    private final ToothyCow cow;
    private int readyAt;
    private Vec3 facing;

    BiteAttack(ToothyCow cow) {
        this.cow = cow;
    }

    boolean inReach(LivingEntity target) {
        return target.getBoundingBox().distanceToSqr(cow.position().add(0, 1, 0)) <= BITE_REACH * BITE_REACH;
    }

    void tryStart() {
        if (cow.tickCount < readyAt) return;
        facing = cow.getForward().multiply(1, 0, 1).normalize();
        // Let the cow regain its footing after knockback before committing to a bite.
        if (cow.getDeltaMovement().dot(facing) < -0.05 || !cow.onGround() && !cow.isInWater()) return;
        readyAt = cow.tickCount + BITE_COOLDOWN;
        cow.enter(CowState.BITING);
    }

    boolean tick(LivingEntity target) {
        CowCombatGoal.face(cow, facing);
        if (cow.stateAge() >= BITE_DURATION) {
            cow.enter(CowState.PURSUING);
        } else if (cow.stateAge() == BITE_CONTACT) {
            // lower_jaw closes from 35 degrees to zero at 0.40 seconds. No catch-up hits on later ticks.
            cow.playSound(CowSounds.BITE, 0.9F, 0.85F);
            Vec3 delta = target.position().subtract(cow.position()).multiply(1, 0, 1);
            if (inReach(target) && cow.hasLineOfSight(target) && delta.normalize().dot(facing) >= 0.5) {
                return target.hurt(cow.damageSources().mobAttack(cow), (float)cow.getAttributeValue(Attributes.ATTACK_DAMAGE));
            }
        }
        return false;
    }
}
