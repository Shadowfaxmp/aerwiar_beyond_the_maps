package com.micah.aerwiar.entity.ponkfin;

import com.micah.aerwiar.config.Difficulty;
import com.micah.aerwiar.config.DifficultyConfig;
import com.micah.aerwiar.config.MobConfigs;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.DolphinJumpGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.Dolphin;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class Ponkfin extends Dolphin implements GeoEntity {
    private static final EntityDataAccessor<Integer> MOTION =
            SynchedEntityData.defineId(Ponkfin.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> RATE =
            SynchedEntityData.defineId(Ponkfin.class, EntityDataSerializers.FLOAT);

    private enum Motion {
        SWIM(RawAnimation.begin().thenLoop("swim")),
        BURST(RawAnimation.begin().thenLoop("burst_and_coast")),
        JUMP(RawAnimation.begin().thenPlayAndHold("dolphin_jump")),
        MEDIUM(RawAnimation.begin().thenPlayAndHold("dolphin_jump_medium"));

        final RawAnimation clip;
        Motion(RawAnimation clip) { this.clip = clip; }
    }

    private static final Motion[] MOTIONS = Motion.values();
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private PonkfinConfig settings;
    private Difficulty difficulty;
    private int jumpTicks;
    private SeagrassJumpGoal seagrassJump;

    public Ponkfin(EntityType<? extends Ponkfin> type, Level level) {
        super(type, level);
        if (!level.isClientSide) applySettings();
    }

    public static AttributeSupplier.Builder createAttributes() {
        var defaults = MobConfigs.PONKFIN.defaults();
        return defaults.attributes().register(Dolphin.createAttributes())
                .add(Attributes.ATTACK_DAMAGE, defaults.attacks().retaliation().damage());
    }

    public static boolean canSpawn(EntityType<Ponkfin> type, ServerLevelAccessor level, MobSpawnType reason,
                                   BlockPos pos, RandomSource random) {
        return MobConfigs.PONKFIN.get().spawnGroup().enabled()
                && checkSurfaceWaterAnimalSpawnRules(type, level, reason, pos, random);
    }

    @Override public int getMaxSpawnClusterSize() {
        return MobConfigs.PONKFIN.get().spawnGroup().maxGroupSize();
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(MOTION, Motion.SWIM.ordinal());
        builder.define(RATE, 1F);
    }

    private void applySettings() {
        settings = MobConfigs.PONKFIN.get();
        difficulty = DifficultyConfig.current();
        settings.attributes().apply(this, difficulty);
        var retaliation = settings.attacks().retaliation();
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(retaliation.damage() * difficulty.damage());
        targetSelector.setControlFlag(Goal.Flag.TARGET, retaliation.enabled());
        if (!retaliation.enabled()) setTarget(null);
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (!level().isClientSide) applySettings();
    }

    @Override protected void registerGoals() {
        super.registerGoals();
        seagrassJump = new SeagrassJumpGoal(this);
        goalSelector.addGoal(1, seagrassJump);
        goalSelector.removeAllGoals(DolphinJumpGoal.class::isInstance);
        goalSelector.addGoal(5, new DolphinJumpGoal(this, 10) {
            @Override public boolean canUse() {
                return jumpTicks == 0 && settings.behavior().jumpEnabled() && super.canUse();
            }

            @Override public void start() {
                super.start();
                boolean large = random.nextDouble() < settings.behavior().largeJumpChance();
                if (!large) setDeltaMovement(getDeltaMovement().multiply(1, 0.75, 1));
                playJump(large);
            }
        });
    }

    void respondToSeagrass() {
        seagrassJump.request();
    }

    void playJump(boolean large) {
        entityData.set(MOTION, (large ? Motion.JUMP : Motion.MEDIUM).ordinal());
        entityData.set(RATE, 1F);
        jumpTicks = large ? 30 : 23; // Authored clip lengths at 20 ticks per second.
    }

    public boolean isPlayingLargeJump() {
        return entityData.get(MOTION) == Motion.JUMP.ordinal();
    }

    @Override public void tick() {
        if (!level().isClientSide && (settings != MobConfigs.PONKFIN.get() || difficulty != DifficultyConfig.current())) {
            applySettings();
        }
        super.tick();
        if (level().isClientSide) return;
        if (jumpTicks > 0) {
            jumpTicks--;
            return;
        }
        var behavior = settings.behavior();
        boolean burst = behavior.burstEnabled() && isInWater()
                && getDeltaMovement().horizontalDistance() >= behavior.burstSpeedBlocksPerTick();
        entityData.set(MOTION, (burst ? Motion.BURST : Motion.SWIM).ordinal());
        entityData.set(RATE, burst ? settings.animations().burstSpeed() : settings.animations().swimSpeed());
    }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<Ponkfin>(this, "body", 2, frame -> {
            frame.getController().setAnimationSpeed(entityData.get(RATE));
            return frame.setAndContinue(MOTIONS[entityData.get(MOTION)].clip);
        }));
    }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}
