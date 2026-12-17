package com.micah.aerwiar.entity.toothycow;

import java.util.EnumSet;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import static com.micah.aerwiar.entity.toothycow.CowState.*;
import static com.micah.aerwiar.entity.toothycow.CowTuning.*;

/** A single MOVE/LOOK owner prevents a path request or a second attack from cancelling a committed action. */
final class CowCombatGoal extends Goal {
    private final ToothyCow cow;
    private final ChargeAttack charge;
    private final BiteAttack bite;
    private LivingEntity opponent;
    private boolean openingCharge;
    private int repathAt, unseen, lastProgress;
    private double closest;

    CowCombatGoal(ToothyCow cow) {
        this.cow = cow;
        charge = new ChargeAttack(cow);
        bite = new BiteAttack(cow);
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override public boolean canUse() { return cow.getTarget() != null; }
    @Override public boolean requiresUpdateEveryTick() { return true; }

    @Override
    public void tick() {
        LivingEntity target = cow.getTarget();
        boolean playerFight = target instanceof Player;
        double pursuitRange = cow.getAttributeValue(Attributes.FOLLOW_RANGE) * (playerFight ? PLAYER_PURSUIT_MULTIPLIER : 1);
        if ((target instanceof Player player && !cow.remembers(player))
                || !cow.validTarget(target) || cow.distanceTo(target) > pursuitRange) {
            disengage();
            return;
        }
        if (target != opponent) {
            opponent = target;
            openingCharge = playerFight;
            cow.getNavigation().stop();
            closest = Double.MAX_VALUE;
            repathAt = 0;
            unseen = 0;
            cow.setAggressive(true);
            if (cow.state() != WARNING) cow.enter(PURSUING);
        }

        double distance = cow.distanceTo(target);
        boolean visible = cow.getSensing().hasLineOfSight(target);
        unseen = visible ? 0 : unseen + 1;
        if (distance < closest - 0.5) {
            closest = distance;
            lastProgress = cow.tickCount;
        }
        boolean rushing = cow.state() == CHARGING || cow.state() == CHARGE_TURN;
        boolean stalled = unseen > UNSEEN_TICKS || (!rushing && cow.tickCount - lastProgress > UNREACHABLE_TICKS);
        if (stalled && !playerFight) {
            disengage();
            return;
        }

        switch (cow.state()) {
            case WARNING -> {
                face(cow, target.position().subtract(cow.position()));
                cow.getLookControl().setLookAt(target, 20, 25);
                if (cow.stateAge() >= WARNING_TICKS) cow.enter(PURSUING);
            }
            case CHARGE_WINDUP, CHARGING, CHARGE_TURN -> {
                if (charge.tick(target)) recordContact();
                if (cow.state() == CHARGING || cow.state() == RECOVERING) openingCharge = false;
            }
            case BITING -> {
                if (bite.tick(target)) recordContact();
            }
            case RECOVERING -> {
                cow.getLookControl().setLookAt(target, 15, 20);
                if (cow.stateAge() >= RECOVERY) cow.enter(PURSUING);
            }
            default -> {
                cow.getLookControl().setLookAt(target, 20, 25);
                if (visible && !openingCharge && bite.inReach(target)) {
                    cow.getNavigation().stop();
                    face(cow, target.position().subtract(cow.position()));
                    bite.tryStart();
                } else if (visible && charge.tryStart(target, distance, openingCharge)) {
                    repathAt = 0;
                } else {
                    if (cow.state() == BACKING_UP) cow.enter(PURSUING);
                    if (cow.tickCount >= repathAt) {
                        // Recheck blocked routes less often without forgetting the player.
                        repathAt = cow.tickCount + (stalled ? 30 : 8);
                        cow.getNavigation().moveTo(target, PURSUIT_SPEED);
                    }
                }
            }
        }
    }

    private void recordContact() {
        lastProgress = cow.tickCount;
        closest = Double.MAX_VALUE;
    }

    static float yawTo(Vec3 direction) {
        return (float)(Mth.atan2(direction.z, direction.x) * Mth.RAD_TO_DEG) - 90;
    }

    static void face(ToothyCow cow, Vec3 direction) {
        face(cow, yawTo(direction));
    }

    static void face(ToothyCow cow, float yaw) {
        cow.setYRot(yaw);
        cow.setYBodyRot(yaw);
        cow.setYHeadRot(yaw);
    }

    private void disengage() {
        cow.getNavigation().stop();
        cow.setTarget(null);
        cow.setAggressive(false);
        cow.enter(IDLE);
        opponent = null;
    }

    @Override
    public void stop() {
        if (opponent != null) disengage();
    }
}
