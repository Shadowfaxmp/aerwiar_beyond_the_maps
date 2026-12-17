package com.micah.aerwiar.entity.rockroach;

import com.micah.aerwiar.config.Difficulty;
import com.micah.aerwiar.config.DifficultyConfig;
import com.micah.aerwiar.config.MobConfigs;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.WalkAnimationState;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class GargonRockroach extends Monster implements GeoEntity {
    public enum Action {
        FREE, BITE, STING, SPRAY_START, SPRAY_LOOP, SPRAY_END, EAT;

        private static final Action[] BY_ID = values();
    }

    private static final EntityDataAccessor<Byte> ACTION =
            SynchedEntityData.defineId(GargonRockroach.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Long> START =
            SynchedEntityData.defineId(GargonRockroach.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> DURATION =
            SynchedEntityData.defineId(GargonRockroach.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> CONTACT =
            SynchedEntityData.defineId(GargonRockroach.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<ItemStack> MOUTH_FOOD =
            SynchedEntityData.defineId(GargonRockroach.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<Float> IDLE_SPEED = playbackKey();
    private static final EntityDataAccessor<Float> WALK_STRIDE = playbackKey();
    private static final EntityDataAccessor<Float> RUN_STRIDE = playbackKey();
    private static final EntityDataAccessor<Float> RUN_THRESHOLD = playbackKey();
    private static final EntityDataAccessor<Float> SPRAY_SPEED = playbackKey();

    private static EntityDataAccessor<Float> playbackKey() {
        return SynchedEntityData.defineId(GargonRockroach.class, EntityDataSerializers.FLOAT);
    }

    private final AnimatableInstanceCache animations = GeckoLibUtil.createInstanceCache(this);
    final WalkAnimationState travel = new WalkAnimationState();
    RockroachEatGoal eating;
    private WaterAvoidingRandomStrollGoal wander;
    private RockroachConfig applied;
    private Difficulty difficulty;

    public GargonRockroach(EntityType<? extends GargonRockroach> type, Level level) {
        super(type, level);
        if (!level.isClientSide) applySettings();
    }

    static RockroachConfig config() { return MobConfigs.GARGON_ROCKROACH.get(); }

    public static AttributeSupplier.Builder createAttributes() {
        var defaults = MobConfigs.GARGON_ROCKROACH.defaults();
        return defaults.attributes().register(createMonsterAttributes())
                .add(Attributes.ATTACK_DAMAGE, defaults.attacks().bite().damage());
    }

    public static boolean canSpawn(EntityType<GargonRockroach> type, ServerLevelAccessor level, MobSpawnType reason,
                                   BlockPos pos, RandomSource random) {
        var spawn = config().spawning();
        return spawn.group().enabled() && pos.getY() >= spawn.minY() && pos.getY() <= spawn.maxY()
                && (!spawn.requireCover() || !level.canSeeSky(pos))
                && checkMonsterSpawnRules(type, level, reason, pos, random);
    }

    @Override public int getMaxSpawnClusterSize() { return config().spawnGroup().maxGroupSize(); }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        eating = new RockroachEatGoal(this);
        goalSelector.addGoal(1, eating);
        goalSelector.addGoal(2, new RockroachCombatGoal(this));
    }

    @Override
    public void tick() {
        if (!level().isClientSide && (applied != config() || difficulty != DifficultyConfig.current())) applySettings();
        super.tick();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (!mouthFood().isEmpty()) tag.put("MouthFood", mouthFood().save(registryAccess()));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (!level().isClientSide) applySettings();
        if (tag.contains("MouthFood")) {
            var food = ItemStack.parseOptional(registryAccess(), tag.getCompound("MouthFood"));
            if (!food.isEmpty()) startEating(food);
        }
    }

    private void applySettings() {
        var settings = config();
        difficulty = DifficultyConfig.current();
        settings.attributes().apply(this, difficulty);
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(settings.attacks().bite().damage() * difficulty.damage());
        var behavior = settings.behavior();
        if (applied == null || !applied.behavior().equals(behavior)) {
            if (wander != null) goalSelector.removeGoal(wander);
            if (behavior.wanderEnabled()) {
                wander = new WaterAvoidingRandomStrollGoal(this, behavior.wanderSpeedMultiplier());
                goalSelector.addGoal(3, wander);
            }
        }
        var playback = settings.animations();
        entityData.set(IDLE_SPEED, playback.idleSpeed());
        entityData.set(WALK_STRIDE, playback.walkStrideBlocks());
        entityData.set(RUN_STRIDE, playback.runStrideBlocks());
        entityData.set(RUN_THRESHOLD, playback.runThresholdBlocksPerTick());
        entityData.set(SPRAY_SPEED, playback.sprayLoopSpeed());
        applied = settings;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ACTION, (byte)0);
        builder.define(START, 0L);
        builder.define(DURATION, 0);
        builder.define(CONTACT, 0);
        builder.define(MOUTH_FOOD, ItemStack.EMPTY);
        var defaults = MobConfigs.GARGON_ROCKROACH.defaults().animations();
        builder.define(IDLE_SPEED, defaults.idleSpeed());
        builder.define(WALK_STRIDE, defaults.walkStrideBlocks());
        builder.define(RUN_STRIDE, defaults.runStrideBlocks());
        builder.define(RUN_THRESHOLD, defaults.runThresholdBlocksPerTick());
        builder.define(SPRAY_SPEED, defaults.sprayLoopSpeed());
    }

    void enter(Action action, int duration, int contact) {
        entityData.set(ACTION, (byte)action.ordinal());
        entityData.set(START, level().getGameTime());
        entityData.set(DURATION, duration);
        entityData.set(CONTACT, contact);
    }

    public Action action() { return Action.BY_ID[entityData.get(ACTION)]; }
    public long actionAge() { return Math.max(0, level().getGameTime() - entityData.get(START)); }
    public int duration() { return entityData.get(DURATION); }
    public ItemStack mouthFood() { return entityData.get(MOUTH_FOOD); }

    void startEating(ItemStack food) {
        entityData.set(MOUTH_FOOD, food);
        enter(Action.EAT, config().behavior().eating().durationTicks(), 0);
    }

    void finishEating(boolean consumed) {
        var food = mouthFood();
        entityData.set(MOUTH_FOOD, ItemStack.EMPTY);
        enter(Action.FREE, 0, 0);
        if (!consumed && !food.isEmpty()) spawnAtLocation(food);
    }

    @Override
    protected void dropEquipment() {
        super.dropEquipment();
        if (!mouthFood().isEmpty()) finishEating(false);
    }

    int contact() { return entityData.get(CONTACT); }
    float idleSpeed() { return entityData.get(IDLE_SPEED); }
    float stride(boolean running) { return entityData.get(running ? RUN_STRIDE : WALK_STRIDE); }
    float runThreshold() { return entityData.get(RUN_THRESHOLD); }
    float spraySpeed() { return entityData.get(SPRAY_SPEED); }

    @Override
    protected void updateWalkAnimation(float distance) {
        super.updateWalkAnimation(distance);
        // Vanilla caps limb swing at 0.25 blocks/tick. Keep uncapped travel for the run cycle.
        travel.update(distance, 0.4F);
    }

    @Override
    protected float tickHeadTurn(float yaw, float step) {
        float result = super.tickHeadTurn(yaw, step);
        if (action() != Action.FREE) yBodyRot = getYRot();
        return result;
    }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new RockroachAnimationController(this));
    }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return animations; }
    @Override protected SoundEvent getAmbientSound() { return SoundEvents.SPIDER_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.SPIDER_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.SPIDER_DEATH; }
}
