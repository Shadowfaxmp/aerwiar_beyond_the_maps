package com.micah.aerwiar.entity.toothycow;

import com.micah.aerwiar.config.Difficulty;
import com.micah.aerwiar.config.DifficultyConfig;
import com.micah.aerwiar.config.MobConfigs;
import java.util.ArrayList;
import java.util.List;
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
import net.minecraft.world.entity.ai.goal.Goal;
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

public final class ToothyCow extends PathfinderMob implements GeoEntity {
    private static final EntityDataAccessor<Byte> STATE =
            SynchedEntityData.defineId(ToothyCow.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Long> START =
            SynchedEntityData.defineId(ToothyCow.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Float> PLAYBACK =
            SynchedEntityData.defineId(ToothyCow.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DURATION =
            SynchedEntityData.defineId(ToothyCow.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> CONTACT =
            SynchedEntityData.defineId(ToothyCow.class, EntityDataSerializers.INT);
    // The resting clip drops the torso and head by 8.44 model pixels.
    private static final EntityDimensions REST_SIZE = EntityDimensions.scalable(0.95F, 1.08F).withEyeHeight(0.82F);
    private final AnimatableInstanceCache animations = GeckoLibUtil.createInstanceCache(this);
    private final CowAnger anger = new CowAnger();
    private final List<Goal> ambientGoals = new ArrayList<>();
    private ToothyCowConfig applied;
    private Difficulty difficulty;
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
        if (!level.isClientSide) {
            applySettings();
            scheduleCheck();
        }
    }

    static ToothyCowConfig config() {
        return MobConfigs.TOOTHY_COW.get();
    }

    public static AttributeSupplier.Builder createAttributes() {
        var defaults = MobConfigs.TOOTHY_COW.defaults();
        return defaults.attributes().register(createMobAttributes())
                .add(Attributes.ATTACK_DAMAGE, defaults.attacks().bite().damage());
    }

    @Override
    public void tick() {
        if (!level().isClientSide && (applied != config() || difficulty != DifficultyConfig.current())) {
            applySettings();
        }
        super.tick();
    }

    private void applySettings() {
        var settings = config();
        difficulty = DifficultyConfig.current();
        settings.attributes().apply(this, difficulty);
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(settings.attacks().bite().damage() * difficulty.damage());
        if (applied == null || !applied.behavior().wander().equals(settings.behavior().wander())
                || !applied.behavior().look().equals(settings.behavior().look())) {
            configureAmbientGoals(settings.behavior());
        }
        applied = settings;
        if (state().loop) syncAnimation(state());
    }

    public static boolean canSpawn(EntityType<ToothyCow> type, ServerLevelAccessor level, MobSpawnType reason,
                                   BlockPos pos, RandomSource random) {
        var spawn = config().spawning();
        return spawn.group().enabled() && pos.getY() >= spawn.minY() && pos.getY() <= spawn.maxY()
                && (!spawn.requireAnimalGround() || level.getBlockState(pos.below()).is(BlockTags.ANIMALS_SPAWNABLE_ON))
                && (!spawn.requireSky() || level.canSeeSky(pos)) && level.getRawBrightness(pos, 0) >= spawn.minLight()
                && level.noCollision(type.getSpawnAABB(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5));
    }

    @Override public int getMaxSpawnClusterSize() { return config().spawnGroup().maxGroupSize(); }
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
        return level.getBlockState(pos.below()).is(BlockTags.ANIMALS_SPAWNABLE_ON)
                ? config().behavior().wander().pasturePreference() : super.getWalkTargetValue(pos, level);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new CowCombatGoal(this));
        goalSelector.addGoal(2, new CowRestGoal(this));
        goalSelector.addGoal(3, new HerdGoal(this));
    }

    // Vanilla goals capture their constructor arguments. Replace just these goals on an edit.
    private void configureAmbientGoals(ToothyCowConfig.Behavior behavior) {
        ambientGoals.forEach(goalSelector::removeGoal);
        ambientGoals.clear();
        var wander = behavior.wander();
        for (PathType path : List.of(PathType.DANGER_FIRE, PathType.DAMAGE_OTHER, PathType.POWDER_SNOW)) {
            setPathfindingMalus(path, wander.avoidHazards() ? -1 : path.getMalus());
        }
        navigation.setCanFloat(wander.floatInWater());
        if (wander.floatInWater()) addAmbientGoal(0, new FloatGoal(this));
        if (wander.enabled()) {
            var goal = new WaterAvoidingRandomStrollGoal(this, wander.speedMultiplier(), wander.waterChance());
            goal.setInterval(wander.intervalTicks());
            addAmbientGoal(4, goal);
        }
        var look = behavior.look();
        if (look.enabled()) {
            addAmbientGoal(5, new LookAtPlayerGoal(this, Player.class, look.playerRangeBlocks(), look.playerChance()));
            addAmbientGoal(6, new LookAtPlayerGoal(this, LivingEntity.class, look.mobRangeBlocks(), look.mobChance()));
        }
    }

    private void addAmbientGoal(int priority, Goal goal) {
        ambientGoals.add(goal);
        goalSelector.addGoal(priority, goal);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(STATE, (byte)0);
        builder.define(START, 0L);
        builder.define(PLAYBACK, 1F);
        builder.define(DURATION, 0);
        builder.define(CONTACT, 0);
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
            syncAnimation(state);
        }
    }

    // Capture committed action timing once so a reload cannot move a bite's contact frame mid-attack.
    private void syncAnimation(CowState state) {
        var animations = config().animations();
        var behavior = config().behavior();
        var attacks = config().attacks();
        entityData.set(PLAYBACK, switch (state) {
            case WALKING, PURSUING, BACKING_UP -> animations.walkSpeed();
            case CHARGING -> animations.chargeSpeed();
            case CHARGE_TURN -> animations.pivotSpeed();
            case RESTING -> animations.restingSpeed();
            default -> animations.idleSpeed();
        });
        entityData.set(DURATION, switch (state) {
            case CHARGE_WINDUP -> attacks.charge().windupTicks();
            case BITING -> attacks.bite().durationTicks();
            case ANGRY -> behavior.gestures().shakeTicks();
            case LOOKING -> behavior.gestures().scanTicks();
            case LYING_DOWN, STANDING_UP -> behavior.rest().postureTicks();
            default -> 0;
        });
        entityData.set(CONTACT, state == CowState.BITING ? attacks.bite().contactTicks() : 0);
    }

    float playback() { return entityData.get(PLAYBACK); }
    public int actionTicks() { return entityData.get(DURATION); }
    int contactTicks() { return entityData.get(CONTACT); }

    boolean validTarget(LivingEntity other) {
        var targeting = config().behavior().targeting();
        var attacks = config().attacks();
        if (!attacks.bite().available() && !attacks.charge().available()) return false;
        if (other instanceof Player ? !targeting.players() : !targeting.otherMobs()) return false;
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
        if (!level().isClientSide) applySettings();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!super.hurt(source, amount)) return false;
        if (!level().isClientSide && !isNoAi()) {
            if (source.getEntity() instanceof LivingEntity attacker && validTarget(attacker)) {
                var behavior = config().behavior();
                var herd = behavior.herd();
                if (isAlive() && behavior.targeting().retaliate()) provoke(attacker, false);
                // Only actual damage may alert neighbours. Joining a fight never sends another alert.
                boolean playerAttack = attacker instanceof Player;
                if (herd.alertsEnabled() && (playerAttack || tickCount >= nextHerdAlert)) {
                    if (!playerAttack) nextHerdAlert = tickCount + herd.alertCooldownTicks();
                    double radius = herd.alertRadiusBlocks();
                    double chance = difficulty.aggressionChance(herd.alertChance());
                    for (ToothyCow other : level().getEntitiesOfClass(ToothyCow.class, getBoundingBox().inflate(radius))) {
                        if (other == this || !other.isAlive() || distanceTo(other) > radius) continue;
                        if (playerAttack) {
                            other.provoke(attacker, false);
                        } else if (other.getTarget() == null && random.nextFloat() < chance && other.hasLineOfSight(this)) {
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

    private void scheduleCheck() {
        var t = config().behavior().targeting();
        nextCheck = tickCount + random.nextIntBetweenInclusive(t.minCheckTicks(), t.maxCheckTicks());
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (getTarget() != null) return;
        var targeting = config().behavior().targeting();
        // Reacquiring a player never restarts the anger timer.
        if (targeting.players() && tickCount % targeting.reacquireTicks() == 0 && anger.hasPlayers(level().getGameTime())) {
            Player known = level().getNearestPlayer(getX(), getY(), getZ(), getAttributeValue(Attributes.FOLLOW_RANGE),
                    e -> e instanceof Player player && remembers(player) && validTarget(player));
            if (known != null) {
                engage(known, false);
                return;
            }
        }
        if (targeting.players() && targeting.spontaneous() && tickCount >= nextCheck) {
            scheduleCheck();
            if (!anger.hasPlayers(level().getGameTime())) {
                double range = targeting.noticeRangeBlocks();
                Player nearby = level().getNearestPlayer(getX(), getY(), getZ(), range,
                        e -> e instanceof Player player && distanceToSqr(player) <= range * range
                                && validTarget(player) && hasLineOfSight(player));
                if (nearby != null && random.nextFloat() < difficulty.aggressionChance(targeting.chance())) {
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
