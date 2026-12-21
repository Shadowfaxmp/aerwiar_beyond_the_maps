package com.micah.aerwiar.entity.armadiller;

import com.micah.aerwiar.config.Difficulty;
import com.micah.aerwiar.config.DifficultyConfig;
import com.micah.aerwiar.config.MobConfigs;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.Comparator;

public final class Armadiller extends PathfinderMob implements GeoEntity {
    private static final EntityDataAccessor<Integer> MOTION =
            SynchedEntityData.defineId(Armadiller.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> RATE =
            SynchedEntityData.defineId(Armadiller.class, EntityDataSerializers.FLOAT);

    private enum Motion {
        IDLE(null),
        WALK(RawAnimation.begin().thenLoop("walk")),
        CURL(RawAnimation.begin().thenPlayAndHold("curl")),
        OPEN(RawAnimation.begin().thenPlayAndHold("uncurl")),
        RUN(RawAnimation.begin().thenLoop("run")),
        EAT(RawAnimation.begin().thenPlayAndHold("eat"));

        final RawAnimation clip;
        Motion(RawAnimation clip) { this.clip = clip; }
    }

    private static final Motion[] MOTIONS = Motion.values();
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private ArmadillerConfig settings;
    private Difficulty difficulty;
    private ItemEntity cocoa;
    private int remaining;
    private WaterAvoidingRandomStrollGoal wander;

    public Armadiller(EntityType<? extends Armadiller> type, Level level) {
        super(type, level);
        if (!level.isClientSide) applySettings();
    }

    public static AttributeSupplier.Builder createAttributes() {
        var defaults = MobConfigs.ARMADILLER.defaults();
        return defaults.attributes().register(createMobAttributes());
    }

    public static boolean canSpawn(EntityType<Armadiller> type, ServerLevelAccessor level, MobSpawnType reason,
                                   BlockPos pos, RandomSource random) {
        return MobConfigs.ARMADILLER.get().spawnGroup().enabled()
                && level.getBlockState(pos.below()).is(BlockTags.ANIMALS_SPAWNABLE_ON)
                && level.getRawBrightness(pos, 0) > 8;
    }

    @Override public boolean removeWhenFarAway(double distance) { return false; }

    @Override public int getMaxSpawnClusterSize() {
        return MobConfigs.ARMADILLER.get().spawnGroup().maxGroupSize();
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(MOTION, Motion.IDLE.ordinal());
        builder.define(RATE, 1F);
    }

    private void applySettings() {
        settings = MobConfigs.ARMADILLER.get();
        difficulty = DifficultyConfig.current();
        settings.attributes().apply(this, difficulty);
        if (wander != null) goalSelector.removeGoal(wander);
        wander = new WaterAvoidingRandomStrollGoal(this, settings.behavior().wanderSpeed()) {
            @Override public boolean canUse() {
                return roaming() && super.canUse();
            }

            @Override public boolean canContinueToUse() {
                return roaming() && super.canContinueToUse();
            }

            @Override public void stop() {
                if (motion() != Motion.RUN) super.stop();
            }
        };
        if (settings.behavior().wanderEnabled()) goalSelector.addGoal(5, wander);
    }

    private Motion motion() { return MOTIONS[entityData.get(MOTION)]; }
    private boolean roaming() { return motion() == Motion.IDLE || motion() == Motion.WALK; }
    public boolean isCurled() { return motion() == Motion.CURL; }

    private void play(Motion next, float rate) {
        entityData.set(MOTION, next.ordinal());
        entityData.set(RATE, rate);
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Curled", isCurled());
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (!level().isClientSide) {
            applySettings();
            if (tag.getBoolean("Curled")) play(Motion.CURL, settings.animations().curlSpeed());
        }
    }

    @Override public boolean isInvulnerableTo(DamageSource source) {
        return (isCurled() && !source.is(DamageTypes.GENERIC_KILL) && !source.is(DamageTypes.FELL_OUT_OF_WORLD))
                || super.isInvulnerableTo(source);
    }

    @Override public void tick() {
        if (!level().isClientSide && isAlive()) {
            if (settings != MobConfigs.ARMADILLER.get() || difficulty != DifficultyConfig.current()) applySettings();
            updateBehavior();
        }
        super.tick();
    }

    private boolean validBean(ItemEntity item) {
        double radius = settings.behavior().cocoaRadiusBlocks();
        return item.isAlive() && item.getItem().is(Items.COCOA_BEANS) && distanceToSqr(item) <= radius * radius
                && hasLineOfSight(item);
    }

    private void updateBehavior() {
        var behavior = settings.behavior();
        var clips = settings.animations();
        if (motion() == Motion.EAT && --remaining > 0) return;
        if (motion() == Motion.OPEN && --remaining > 0) return;
        if (motion() == Motion.OPEN) remaining = behavior.approachTimeoutTicks();

        if (behavior.cocoaEnabled() && cocoa == null && tickCount % 5 == 0) {
            cocoa = level().getEntitiesOfClass(ItemEntity.class,
                    getBoundingBox().inflate(behavior.cocoaRadiusBlocks()), this::validBean)
                    .stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
            if (cocoa != null) {
                getNavigation().stop();
                if (isCurled()) {
                    remaining = clips.uncurlTicks();
                    play(Motion.OPEN, 7.2F / remaining);
                    return;
                }
                remaining = behavior.approachTimeoutTicks();
            }
        }
        if (cocoa != null) {
            if (behavior.cocoaEnabled() && validBean(cocoa) && remaining-- > 0) {
                getLookControl().setLookAt(cocoa);
                if (distanceToSqr(cocoa) <= behavior.eatReachBlocks() * behavior.eatReachBlocks()) {
                    getNavigation().stop();
                    var stack = cocoa.getItem().copy();
                    stack.shrink(1);
                    if (stack.isEmpty()) cocoa.discard();
                    else cocoa.setItem(stack);
                    cocoa = null;
                    playSound(SoundEvents.GENERIC_EAT, 0.8F, 1.2F);
                    remaining = clips.eatTicks();
                    play(Motion.EAT, 48F / remaining);
                    return;
                }
                if (motion() != Motion.RUN || tickCount % 10 == 0) {
                    getNavigation().moveTo(cocoa.getX(), cocoa.getY(), cocoa.getZ(), behavior.approachSpeed());
                }
                if (getNavigation().isDone() && distanceToSqr(cocoa) < 4) {
                    getMoveControl().setWantedPosition(cocoa.getX(), cocoa.getY(), cocoa.getZ(), behavior.approachSpeed());
                }
                play(Motion.RUN, clips.runSpeed());
                return;
            }
            cocoa = null;
            getNavigation().stop();
        }

        double radius = behavior.threatRadiusBlocks();
        if (behavior.curlEnabled() && (isCurled() || !level().getEntitiesOfClass(LivingEntity.class,
                getBoundingBox().inflate(radius), e -> (e instanceof Player || e instanceof Enemy)
                        && e.isAlive() && !e.isSpectator() && distanceToSqr(e) <= radius * radius).isEmpty())) {
            getNavigation().stop();
            play(Motion.CURL, clips.curlSpeed());
        } else {
            play(getNavigation().isDone() ? Motion.IDLE : Motion.WALK, clips.walkSpeed());
        }
    }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<Armadiller>(this, "body", 0, frame -> {
            if (motion() == Motion.IDLE) return PlayState.STOP;
            frame.getController().setAnimationSpeed(entityData.get(RATE));
            return frame.setAndContinue(motion().clip);
        }));
    }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}
