package com.micah.aerwiar.entity.fang.squadronleader;

import com.micah.aerwiar.entity.fang.AbstractFang;
import com.micah.aerwiar.entity.fang.FangSpear;

import com.micah.aerwiar.config.Difficulty;
import com.micah.aerwiar.config.DifficultyConfig;
import com.micah.aerwiar.config.MobConfigs;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.phys.Vec3;
import java.util.EnumSet;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class FangSquadronLeader extends AbstractFang implements GeoEntity {
    // Ticks in the supplied clips at their original playback rate.
    public enum Action {
        IDLE(null, 0), DRAW("sword_draw", 23), READY(null, 0), SHEATHE("sword_sheathe", 28),
        SWIPE("sword_swipe", 20), COMBO("sword_combo", 39), LUNGE("sword_lunge", 23), THROW("throw", 29);

        final RawAnimation clip;
        final int ticks;
        Action(String name, int ticks) {
            this.ticks = ticks;
            clip = name == null ? null : RawAnimation.begin().thenPlayAndHold("animation.big_fang." + name);
        }
    }

    private static final Action[] ACTIONS = Action.values();
    private static final EntityDataAccessor<Integer> ACTION =
            SynchedEntityData.defineId(FangSquadronLeader.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> START =
            SynchedEntityData.defineId(FangSquadronLeader.class, EntityDataSerializers.LONG);
    private static final int RELEASE = 14;
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private static final RawAnimation SIT = RawAnimation.begin().thenPlayAndHold("sit_ground_start");
    private static final RawAnimation REST = RawAnimation.begin().thenLoop("sit_ground_loop");
    private static final RawAnimation WARM = RawAnimation.begin().thenLoop("sit_warm_hands");
    private static final RawAnimation RISE = RawAnimation.begin().thenPlayAndHold("sit_ground_end");
    final RawAnimation campAnimation() {
        long start = seatTime();
        if (start == -1) return null;
        if (start < -1) return RISE;
        long age = level().getGameTime() - start;
        if (age < SIT_TICKS) return SIT;
        // One three-second warm-up and one four-second sitting loop.
        return (age - SIT_TICKS) % 140 < 60 ? WARM : REST;
    }

    private FangConfig settings;
    private Difficulty difficulty;
    private HurtByTargetGoal retaliation;
    private NearestAttackableTargetGoal<Player> hunt;
    private final TravelGoal travel = new TravelGoal();

    private final class TravelGoal extends Goal {
        private Vec3 destination;
        private int nextTrip;
        private int deadline;
        private int nextStep;

        TravelGoal() { setFlags(EnumSet.of(Flag.MOVE)); }

        private boolean available() {
            return settings.behavior().travel().enabled() && !isColdNight() && canCamp();
        }

        @Override public boolean canUse() {
            if (!available()) return false;
            if (nextTrip == 0) nextTrip = tickCount + settings.behavior().travel().intervalTicks();
            return tickCount >= nextTrip;
        }

        @Override public void start() {
            var options = settings.behavior().travel();
            double angle = random.nextDouble() * Math.PI * 2;
            destination = position().add(Math.cos(angle) * options.distanceBlocks(), 0,
                    Math.sin(angle) * options.distanceBlocks());
            nextTrip = tickCount + options.intervalTicks();
            deadline = tickCount + options.distanceBlocks() * 20;
            nextStep = tickCount;
        }

        @Override public boolean canContinueToUse() {
            return destination != null && available() && tickCount < deadline
                    && destination.subtract(position()).horizontalDistanceSqr() > 16;
        }

        @Override public void tick() {
            if (!getNavigation().isDone() || tickCount < nextStep) return;
            nextStep = tickCount + 20;
            // Use short, walkable waypoints within the leader's pathfinding range.
            var aim = new Vec3(destination.x, getY(), destination.z);
            var step = distanceToSqr(aim) <= 144 ? aim
                    : DefaultRandomPos.getPosTowards(FangSquadronLeader.this, 12, 5, aim, Math.PI / 5);
            if (step != null) getNavigation().moveTo(step.x, step.y, step.z, settings.behavior().travel().speedMultiplier());
        }

        @Override public void stop() {
            destination = null;
            getNavigation().stop();
        }
    }

    private int cooldown;
    private boolean comboNext;

    public FangSquadronLeader(EntityType<? extends FangSquadronLeader> type, Level level) {
        super(type, level);
        if (!level.isClientSide) {
            applySettings();
            goalSelector.addGoal(3, travel);
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return MobConfigs.FANG_SQUADRON_LEADER.defaults().attributes().register(createMonsterAttributes());
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        retaliation = new HurtByTargetGoal(this);
        hunt = new NearestAttackableTargetGoal<>(this, Player.class, true);
    }

    private void applySettings() {
        FangConfig next = MobConfigs.FANG_SQUADRON_LEADER.get();
        difficulty = DifficultyConfig.current();
        applyAttributes(next.attributes(), next.behavior().night(), difficulty);
        if (settings == null || !settings.behavior().equals(next.behavior())) {
            targetSelector.removeGoal(retaliation);
            targetSelector.removeGoal(hunt);
            if (next.behavior().retaliate()) targetSelector.addGoal(1, retaliation);
            if (next.behavior().attackOnSight()) targetSelector.addGoal(2, hunt);
        }
        settings = next;
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (!level().isClientSide) applySettings();
    }

    @Override
    public void tick() {
        if (!level().isClientSide && (settings != MobConfigs.FANG_SQUADRON_LEADER.get()
                || nightChanged() || difficulty != DifficultyConfig.current())) applySettings();
        super.tick();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ACTION, 0);
        builder.define(START, 0L);
    }

    @Override protected Maggotloaf loafSettings() { return settings.behavior().maggotloaf(); }
    @Override protected Alert alertSettings() { return settings.behavior().alert(); }

    @Override protected boolean canCamp() { return super.canCamp() && action() == Action.IDLE; }

    public Action action() { return ACTIONS[entityData.get(ACTION)]; }
    int age() { return (int)(level().getGameTime() - entityData.get(START)); }

    public boolean holdingSword() {
        return switch (action()) {
            case DRAW -> age() >= 8;
            case SHEATHE -> age() < 18;
            case READY, SWIPE, COMBO, LUNGE -> true;
            default -> false;
        };
    }

    public boolean holdingSpear() { return action() == Action.THROW && age() < RELEASE; }

    private void begin(Action action) {
        getNavigation().stop();
        entityData.set(START, level().getGameTime());
        entityData.set(ACTION, action.ordinal());
    }

    private FangConfig.Attack attack(Action action) {
        var a = settings.attacks();
        return switch (action) {
            case SWIPE -> a.swipe();
            case COMBO -> a.combo();
            case LUNGE -> a.lunge();
            case THROW -> a.spear();
            default -> null;
        };
    }

    private boolean reaches(Action action, double distance) {
        var attack = attack(action);
        return attack.enabled() && distance <= attack.rangeBlocks();
    }

    private Action choose(double distance) {
        if (comboNext && reaches(Action.COMBO, distance)) return Action.COMBO;
        if (reaches(Action.SWIPE, distance)) return Action.SWIPE;
        if (reaches(Action.COMBO, distance)) return Action.COMBO;
        if (reaches(Action.LUNGE, distance)) return Action.LUNGE;
        if (reaches(Action.THROW, distance)) return Action.THROW;
        return Action.IDLE;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (cooldown > 0) cooldown--;
        LivingEntity target = getTarget();
        boolean valid = target != null && canAttack(target);
        if (valid) {
            getLookControl().setLookAt(target, 30, 30);
            lookAt(target, 30, 30);
            setYBodyRot(getYRot());
        }
        Action current = action();
        if (current.ticks > 0) {
            var attack = attack(current);
            if (age() >= current.ticks) {
                if (attack != null) cooldown = difficulty.cooldownTicks(attack.cooldownTicks());
                begin(current == Action.THROW || current == Action.SHEATHE ? Action.IDLE : Action.READY);
            } else if (valid && attack != null && reaches(current, distanceTo(target)) && hasLineOfSight(target)) {
                strike(target, current, attack);
            }
            return;
        }
        if (!valid) {
            if (current == Action.READY) begin(Action.SHEATHE);
            else if (!camping() && !pursuingLoaf() && travel.destination == null) getNavigation().stop();
            return;
        }
        double distance = distanceTo(target);
        Action next = choose(distance);
        if (next == Action.IDLE || !hasLineOfSight(target)) {
            if (tickCount % 10 == 0) getNavigation().moveTo(target, settings.behavior().pursuitSpeedMultiplier());
        } else if (next == Action.THROW && current == Action.READY) {
            begin(Action.SHEATHE);
        } else if (next != Action.THROW && current == Action.IDLE) {
            begin(Action.DRAW);
        } else if (cooldown == 0) {
            begin(next);
            if (next == Action.SWIPE || next == Action.COMBO) comboNext = next == Action.SWIPE;
        } else if (next == Action.THROW) {
            if (tickCount % 10 == 0) getNavigation().moveTo(target, settings.behavior().pursuitSpeedMultiplier());
        } else {
            getNavigation().stop();
        }
    }

    private void strike(LivingEntity target, Action action, FangConfig.Attack attack) {
        int t = age();
        double damage = attack.damage() * difficulty.damage();
        if (action == Action.THROW && t == RELEASE) {
            var spear = new FangSpear(this, damage);
            float speed = settings.attacks().spearSpeedBlocksPerTick();
            var aim = target.getBoundingBox().getCenter().subtract(spear.position());
            double flight = aim.length() / speed;
            spear.shoot(aim.x, aim.y + 0.025 * flight * flight, aim.z, speed, 0);
            level().addFreshEntity(spear);
            playSound(SoundEvents.DROWNED_SHOOT, 1, 1);
        }
        if ((action == Action.SWIPE && t == 9) || (action == Action.LUNGE && t == 11)
                || (action == Action.COMBO && (t == 7 || t == 17 || t == 29))) {
            playSound(SoundEvents.PLAYER_ATTACK_SWEEP);
            target.hurt(damageSources().mobAttack(this), (float)damage);
        }
    }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new FangController(this));
    }
}
