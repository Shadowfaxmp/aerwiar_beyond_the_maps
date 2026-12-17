package com.micah.aerwiar.entity.toothycow;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.LookControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathType;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

import static com.micah.aerwiar.entity.toothycow.CowTuning.*;

public final class ToothyCow extends PathfinderMob implements GeoEntity {
    private static final EntityDataAccessor<Byte> STATE =
            SynchedEntityData.defineId(ToothyCow.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Long> START =
            SynchedEntityData.defineId(ToothyCow.class, EntityDataSerializers.LONG);
    // The resting clip drops the torso and head by 8.44 model pixels.
    private static final EntityDimensions REST_SIZE = EntityDimensions.scalable(0.95F, 1.08F).withEyeHeight(0.82F);
    private final AnimatableInstanceCache animations = GeckoLibUtil.createInstanceCache(this);
    private final CowAnger anger = new CowAnger();
    private int nextCheck, nextHerdAlert;

    public ToothyCow(EntityType<? extends ToothyCow> type, Level level) {
        super(type, level);
        lookControl = new LookControl(this) {
            @Override
            public void tick() {
                float previousPitch = getXRot();
                super.tick();
                setXRot(Mth.approachDegrees(previousPitch, getXRot(), 5));
            }
        };
        setPathfindingMalus(PathType.DANGER_FIRE, -1);
        setPathfindingMalus(PathType.DAMAGE_OTHER, -1);
        setPathfindingMalus(PathType.POWDER_SNOW, -1);
        nextCheck = random.nextIntBetweenInclusive(CHECK_MIN, CHECK_MAX);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return createMobAttributes().add(Attributes.MAX_HEALTH, HEALTH).add(Attributes.MOVEMENT_SPEED, SPEED)
                .add(Attributes.ATTACK_DAMAGE, BITE_DAMAGE).add(Attributes.FOLLOW_RANGE, FOLLOW_RANGE)
                .add(Attributes.KNOCKBACK_RESISTANCE, KNOCKBACK_RESISTANCE);
    }

    public static boolean canSpawn(EntityType<ToothyCow> type, ServerLevelAccessor level, MobSpawnType reason,
                                   BlockPos pos, RandomSource random) {
        return level.getBlockState(pos.below()).is(BlockTags.ANIMALS_SPAWNABLE_ON)
                && level.canSeeSky(pos) && level.getRawBrightness(pos, 0) > 8
                && level.noCollision(type.getSpawnAABB(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5));
    }

    @Override public int getMaxSpawnClusterSize() { return 6; }
    @Override public int getMaxHeadYRot() { return 52; }
    @Override public int getHeadRotSpeed() { return 7; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }

    @Override
    protected float tickHeadTurn(float yaw, float step) {
        float result = super.tickHeadTurn(yaw, step);
        // Vanilla delays turning a stationary body to follow the head. Attacks need the body facing now.
        switch (state()) {
            case WARNING, BITING, BACKING_UP, CHARGE_WINDUP, CHARGING, CHARGE_TURN -> yBodyRot = getYRot();
        }
        return result;
    }

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        return state() == CowState.RESTING ? REST_SIZE : super.getDefaultDimensions(pose);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (key == STATE && getBbHeight() != getDimensions(getPose()).height()) refreshDimensions();
    }

    @Override
    public float getWalkTargetValue(BlockPos pos, LevelReader level) {
        return level.getBlockState(pos.below()).is(BlockTags.ANIMALS_SPAWNABLE_ON) ? 10 : super.getWalkTargetValue(pos, level);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new CowCombatGoal(this));
        goalSelector.addGoal(2, new CowRestGoal(this));
        goalSelector.addGoal(3, new HerdGoal(this));
        goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, WANDER_SPEED));
        goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 7, 0.008F));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, LivingEntity.class, 5, 0.006F));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(STATE, (byte)0);
        builder.define(START, 0L);
    }

    public CowState state() {
        return CowState.BY_ID[entityData.get(STATE)];
    }

    public int stateAge() {
        return (int)Math.max(0, level().getGameTime() - entityData.get(START));
    }

    void enter(CowState state) {
        if (state != state()) {
            // Every exit, including retargeting mid-charge, cancels the previous rush.
            if (state() == CowState.CHARGING || state() == CowState.BACKING_UP) {
                setDeltaMovement(getDeltaMovement().multiply(0, 1, 0));
            }
            entityData.set(STATE, (byte)state.ordinal());
            entityData.set(START, level().getGameTime());
        }
    }

    boolean validTarget(LivingEntity other) {
        return other != null && other != this && other.level() == level() && !other.isRemoved()
                && !(other instanceof Player p && (p.isCreative() || p.isSpectator()))
                && canAttack(other) && !isAlliedTo(other);
    }

    private void provoke(LivingEntity attacker, boolean warn) {
        if (isNoAi() || !validTarget(attacker)) return;
        if (attacker instanceof Player player) anger.remember(player, level().getGameTime());
        engage(attacker, warn);
    }

    private void engage(LivingEntity attacker, boolean warn) {
        if (getTarget() == attacker && state() != CowState.WARNING) return;
        setTarget(attacker);
        if (getTarget() != attacker) return;
        getNavigation().stop();
        setAggressive(true);
        enter(warn ? CowState.WARNING : CowState.PURSUING);
        if (warn) playSound(CowSounds.WARNING, 0.7F, 1.2F);
    }

    boolean remembers(Player player) {
        return anger.remembers(player, level().getGameTime());
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        anger.save(tag);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        anger.load(tag);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!super.hurt(source, amount)) return false;
        if (!level().isClientSide && !isNoAi()) {
            if (source.getEntity() instanceof LivingEntity attacker && validTarget(attacker)) {
                if (isAlive()) provoke(attacker, false);
                // Only actual damage may alert neighbours. Joining a fight never sends another alert.
                if (tickCount >= nextHerdAlert) {
                    nextHerdAlert = tickCount + HERD_ALERT_COOLDOWN;
                    for (ToothyCow other : level().getEntitiesOfClass(ToothyCow.class, getBoundingBox().inflate(HERD_RADIUS))) {
                        if (other != this && other.isAlive() && other.getTarget() == null && distanceTo(other) <= HERD_RADIUS
                                && random.nextFloat() < HERD_CHANCE && other.hasLineOfSight(this)) {
                            other.provoke(attacker, true);
                        }
                    }
                }
            } else if (getTarget() == null) {
                enter(CowState.IDLE);
            }
        }
        return true;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (getTarget() != null) return;
        // Reacquiring a player never restarts the one-day clock.
        if (tickCount % 10 == 0 && anger.hasPlayers(level().getGameTime())) {
            Player known = level().getNearestPlayer(getX(), getY(), getZ(), getAttributeValue(Attributes.FOLLOW_RANGE),
                    e -> e instanceof Player player && remembers(player) && validTarget(player));
            if (known != null) {
                engage(known, false);
                return;
            }
        }
        if (tickCount >= nextCheck) {
            nextCheck = tickCount + random.nextIntBetweenInclusive(CHECK_MIN, CHECK_MAX);
            if (!anger.hasPlayers(level().getGameTime())) {
                Player nearby = level().getNearestPlayer(getX(), getY(), getZ(), NOTICE_RANGE,
                        e -> e instanceof Player player && distanceToSqr(player) <= NOTICE_RANGE * NOTICE_RANGE
                                && validTarget(player) && hasLineOfSight(player));
                if (nearby != null && random.nextFloat() < RANDOM_CHANCE) {
                    provoke(nearby, true);
                    return;
                }
            }
        }
        if (state().ambient()) {
            enter(!navigation.isDone() ? CowState.WALKING : lookControl.isLookingAtTarget() ? CowState.ALERT : CowState.IDLE);
        }
    }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new CowAnimationController(this));
    }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return animations; }
    @Override public int getAmbientSoundInterval() { return 140; }
    @Override protected SoundEvent getAmbientSound() { return getTarget() == null ? CowSounds.AMBIENT : null; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return CowSounds.HURT; }
    @Override protected SoundEvent getDeathSound() { return CowSounds.DEATH; }

    @Override
    protected void playStepSound(BlockPos pos, BlockState block) {
        playSound(CowSounds.STEP, state() == CowState.CHARGING ? 0.35F : 0.15F, 0.9F);
    }
}
