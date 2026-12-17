package com.micah.aerwiar.entity.rockroach;

import com.micah.aerwiar.config.DifficultyConfig;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import static com.micah.aerwiar.entity.rockroach.GargonRockroach.Action.*;
import static com.micah.aerwiar.entity.rockroach.GargonRockroach.config;

final class RockroachCombatGoal extends Goal {
    private final GargonRockroach mob;
    private final Set<Integer> sprayed = new HashSet<>();
    private int checkAt, repathAt, unseen, meleeReady, sprayReady;
    private boolean stingNext;
    private RockroachConfig.Spray spray;

    RockroachCombatGoal(GargonRockroach mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    private boolean eligible(LivingEntity target) {
        if (!mob.canAttack(target) || mob.isAlliedTo(target)) return false;
        var behavior = config().behavior();
        if (target instanceof Player player) return behavior.targetPlayers() && !player.isCreative();
        return behavior.targetPassiveMobs() && target instanceof Mob && !(target instanceof Enemy)
                && !(target instanceof NeutralMob) && target.getType().getCategory().isFriendly();
    }

    @Override
    public boolean canUse() {
        if (mob.tickCount < checkAt) return false;
        var behavior = config().behavior();
        checkAt = mob.tickCount + behavior.checkIntervalTicks();
        if (mob.getRandom().nextFloat() >= DifficultyConfig.current().aggressionChance(behavior.targetChance())) return false;
        double range = mob.getAttributeValue(Attributes.FOLLOW_RANGE);
        var nearest = mob.level().getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(range),
                e -> eligible(e) && mob.distanceToSqr(e) <= range * range && mob.getSensing().hasLineOfSight(e))
                .stream().min(Comparator.comparingDouble(mob::distanceToSqr));
        nearest.ifPresent(mob::setTarget);
        return mob.getTarget() != null;
    }

    @Override
    public boolean canContinueToUse() {
        // The spray belongs to the area, even if the original target dies or leaves.
        if (spray != null) return true;
        var target = mob.getTarget();
        return target != null && eligible(target) && mob.distanceTo(target) <= mob.getAttributeValue(Attributes.FOLLOW_RANGE)
                && unseen < config().behavior().unseenTicks();
    }

    @Override public boolean requiresUpdateEveryTick() { return true; }

    @Override public void start() { mob.setAggressive(true); }

    @Override
    public void stop() {
        mob.getNavigation().stop();
        mob.setAggressive(false);
        mob.setTarget(null);
        mob.enter(FREE, 0, 0);
        spray = null;
        sprayed.clear();
        unseen = repathAt = 0;
    }

    @Override
    public void tick() {
        if (spray != null) {
            tickSpray();
            return;
        }
        LivingEntity target = mob.getTarget();
        if (target == null || !eligible(target)) return;
        boolean visible = mob.getSensing().hasLineOfSight(target);
        unseen = visible ? 0 : unseen + 1;
        mob.getLookControl().setLookAt(target, 30, 30);
        var attacks = config().attacks();
        if (mob.action() == BITE || mob.action() == STING) {
            tickMelee(target, visible, mob.action() == BITE ? attacks.bite() : attacks.sting());
            return;
        }

        boolean bite = visible && inReach(target, attacks.bite());
        boolean sting = visible && inReach(target, attacks.sting());
        if (bite || sting) {
            mob.getNavigation().stop();
            if (mob.tickCount >= meleeReady) {
                boolean useSting = sting && (!bite || stingNext);
                var attack = useSting ? attacks.sting() : attacks.bite();
                mob.lookAt(target, 180, 90);
                mob.enter(useSting ? STING : BITE, attack.durationTicks(), attack.contactTicks());
                meleeReady = mob.tickCount + DifficultyConfig.current().cooldownTicks(attack.cooldownTicks());
                stingNext = !useSting;
            }
            return;
        }

        var settings = attacks.spray();
        if (settings.enabled() && mob.tickCount >= sprayReady) {
            var passive = exposed(settings).stream().filter(Mob.class::isInstance).findFirst();
            if (passive.isPresent()) {
                mob.getNavigation().stop();
                mob.lookAt(passive.get(), 180, 90);
                spray = settings;
                mob.enter(SPRAY_START, spray.startTicks(), 0);
                mob.playSound(SoundEvents.CAT_HISS, 0.8F, 0.6F);
                return;
            }
            sprayReady = mob.tickCount + config().behavior().checkIntervalTicks();
        }
        if (mob.tickCount >= repathAt) {
            var behavior = config().behavior();
            mob.getNavigation().moveTo(target, behavior.pursuitSpeedMultiplier());
            repathAt = mob.tickCount + behavior.repathTicks();
        }
    }

    private boolean inReach(LivingEntity target, RockroachConfig.Melee attack) {
        return attack.enabled() && target.getBoundingBox().distanceToSqr(mob.getEyePosition())
                <= attack.rangeBlocks() * attack.rangeBlocks();
    }

    private void tickMelee(LivingEntity target, boolean visible, RockroachConfig.Melee attack) {
        if (!attack.enabled() || mob.actionAge() >= mob.duration()) {
            mob.enter(FREE, 0, 0);
        } else if (mob.actionAge() == mob.contact()) {
            boolean bite = mob.action() == BITE;
            mob.playSound(bite ? SoundEvents.FOX_BITE : SoundEvents.BEE_STING, 0.9F, 0.8F);
            if (!visible || !inReach(target, attack)) return;
            Vec3 direction = target.position().subtract(mob.position()).multiply(1, 0, 1);
            if (direction.dot(mob.getForward()) < 0) return;
            double damage = bite ? mob.getAttributeValue(Attributes.ATTACK_DAMAGE)
                    : attack.damage() * DifficultyConfig.current().damage();
            target.hurt(mob.damageSources().mobAttack(mob), (float)damage);
        }
    }

    private List<LivingEntity> exposed(RockroachConfig.Spray settings) {
        double min = settings.minRangeBlocks(), max = settings.maxRangeBlocks();
        return mob.level().getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(max), e -> {
            double distance = mob.distanceToSqr(e);
            return distance >= min * min && distance <= max * max && eligible(e) && mob.getSensing().hasLineOfSight(e);
        });
    }

    private void tickSpray() {
        if (!config().attacks().spray().enabled() || mob.action() == SPRAY_END && mob.actionAge() >= mob.duration()) {
            sprayReady = mob.tickCount + DifficultyConfig.current().cooldownTicks(spray.cooldownTicks());
            spray = null;
            sprayed.clear();
            mob.enter(FREE, 0, 0);
            return;
        }
        if (mob.action() == SPRAY_END) return;
        if (mob.action() == SPRAY_START) {
            if (mob.actionAge() < mob.duration()) return;
            mob.enter(SPRAY_LOOP, spray.maxDurationTicks(), 0);
        }
        var victims = exposed(spray);
        if (mob.actionAge() >= mob.duration() || (mob.actionAge() >= spray.minDurationTicks()
                && victims.stream().noneMatch(Mob.class::isInstance))) {
            mob.enter(SPRAY_END, spray.endTicks(), 0);
            return;
        }
        for (var victim : victims) {
            if (sprayed.add(victim.getId())) spray.effects().apply(mob, victim);
        }
        emitSpray(victims);
    }

    private void emitSpray(List<LivingEntity> victims) {
        if (mob.actionAge() % 8 == 0) mob.playSound(SoundEvents.FIRE_EXTINGUISH, 0.4F, 1.6F);
        if (mob.actionAge() % 2 == 0) {
            Vec3 origin = mob.position().add(0, mob.getBbHeight(), 0);
            Vec3 aim = victims.isEmpty() ? mob.getForward().scale(spray.maxRangeBlocks())
                    : victims.get(mob.getRandom().nextInt(victims.size())).getBoundingBox().getCenter().subtract(origin);
            for (int i = 1; i <= 8; i++) {
                Vec3 point = origin.add(aim.scale(i / 8.0));
                ((ServerLevel)mob.level()).sendParticles(ParticleTypes.SNEEZE, point.x, point.y, point.z,
                        2, 0.03 * i, 0.03 * i, 0.03 * i, 0.015);
            }
        }
    }
}
