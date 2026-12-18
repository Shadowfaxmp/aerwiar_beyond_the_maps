package com.micah.aerwiar.entity.fang.infantry;

import com.micah.aerwiar.entity.fang.squadronleader.FangSquadronLeader;
import com.micah.aerwiar.entity.fang.AbstractFang;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.UUID;

final class FangSquadGoal extends Goal {
    enum Duty { SOLO, BUILDER, LOOKOUT, HUNTER, CAMPER }

    private final Fang fang;
    UUID leaderId;
    private FangSquadronLeader leader;
    private Fang builder;
    private Duty duty = Duty.SOLO;
    private int nextPath;
    private double angle;

    FangSquadGoal(Fang fang) {
        this.fang = fang;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    void join(FangSquadronLeader leader) {
        this.leader = leader;
        leaderId = leader.getUUID();
    }

    void update(ServerLevel level) {
        var options = fang.squadSettings();
        if (leaderId != null) {
            leader = level.getEntity(leaderId) instanceof FangSquadronLeader found && found.isAlive() ? found : null;
        }
        if (leader == null) {
            level.getEntitiesOfClass(FangSquadronLeader.class, fang.getBoundingBox().inflate(options.regroupBlocks()),
                    other -> other.isAlive() && fang.closerThan(other, options.regroupBlocks())).stream()
                    .min(Comparator.comparingDouble(fang::distanceToSqr)).ifPresent(this::join);
        }
        duty = Duty.SOLO;
        builder = null;
        if (!fang.campNight() || !options.campRoles()) return;
        Entity center = leader == null ? fang : leader;
        var members = level.getEntitiesOfClass(Fang.class, center.getBoundingBox().inflate(options.regroupBlocks()),
                other -> other.isAlive() && !other.isNoAi() && other.closerThan(center, options.regroupBlocks())
                        && (leader == null ? other.squad.leader == null : other.squad.leaderId == null
                        || leaderId.equals(other.squad.leaderId)));
        // Stable ordering gives replacements the same duties after a death or chunk reload.
        members.sort(Comparator.comparing(Entity::getUUID));
        int index = members.indexOf(fang);
        if (index < 0) {
            duty = Duty.CAMPER;
            return;
        }
        if (members.size() == 1) return;
        builder = members.getFirst();
        if (index == 0) duty = Duty.BUILDER;
        else if (index == 1 || index % 5 == 0) duty = Duty.LOOKOUT;
        else if (index % 5 == 2) duty = Duty.HUNTER;
        else duty = Duty.CAMPER;
    }

    AbstractFang campHost() {
        if (leader != null) return leader;
        return builder != null ? builder : fang;
    }

    Duty duty() { return duty; }
    boolean lookout() { return duty == Duty.LOOKOUT && fang.campNight(); }

    boolean inRange(Entity target) {
        return leader == null || !fang.squadSettings().followLeader()
                || leader.closerThan(target, fang.squadSettings().regroupBlocks());
    }

    private boolean regroup(int radius) {
        return leader != null && leader.isAlive() && fang.squadSettings().followLeader()
                && !fang.closerThan(leader, radius);
    }

    @Override public boolean canUse() {
        return fang.getTarget() == null && (lookout() || regroup(fang.campNight()
                ? fang.squadSettings().lookoutBlocks() : fang.squadSettings().regroupBlocks()));
    }

    @Override public boolean canContinueToUse() {
        return fang.getTarget() == null && (lookout() || regroup(fang.campNight()
                ? 4 : fang.squadSettings().regroupBlocks() / 2));
    }

    @Override public void start() {
        fang.getNavigation().stop();
        nextPath = 0;
        angle = fang.getRandom().nextDouble() * Math.PI * 2;
        fang.setAggressive(lookout());
    }

    @Override public void tick() {
        fang.setAggressive(lookout());
        Vec3 center = campHost().position();
        Vec3 destination = center;
        if (lookout()) {
            var fire = campHost().campfirePosition();
            if (fire != null) center = fire.getCenter();
            int radius = fang.squadSettings().lookoutBlocks();
            Vec3 outward = new Vec3(Math.cos(angle), 0, Math.sin(angle));
            destination = center.add(outward.scale(radius));
            if (Math.abs(center.subtract(fang.position()).horizontalDistance() - radius) <= 1.5) {
                fang.getNavigation().stop();
                var watch = fang.position().subtract(center).yRot((float) Math.sin(fang.tickCount * 0.03) * 0.65F);
                fang.getLookControl().setLookAt(fang.getX() + watch.x, fang.getEyeY(), fang.getZ() + watch.z);
                fang.setYBodyRot(fang.getYHeadRot());
                return;
            }
        }
        if (fang.tickCount < nextPath) return;
        nextPath = fang.tickCount + 20;
        if (destination.distanceToSqr(fang.position()) > 20 * 20) {
            destination = DefaultRandomPos.getPosTowards(fang, 14, 5, destination, Math.PI / 5);
            if (destination == null) return;
        }
        if (!fang.getNavigation().moveTo(destination.x, destination.y, destination.z, fang.regroupSpeed())) {
            angle += Math.PI / 3;
        }
    }

    @Override public void stop() {
        fang.setAggressive(false);
        fang.getNavigation().stop();
    }
}
