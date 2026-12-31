package com.micah.aerwiar.entity.waxter;

import com.micah.aerwiar.config.Difficulty;
import com.micah.aerwiar.config.DifficultyConfig;
import com.micah.aerwiar.config.MobConfigs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.UUID;

public final class Waxter extends PathfinderMob implements GeoEntity {
    private static final EntityDataAccessor<Integer> MOTION =
            SynchedEntityData.defineId(Waxter.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> RATE =
            SynchedEntityData.defineId(Waxter.class, EntityDataSerializers.FLOAT);

    private enum Motion {
        IDLE(RawAnimation.begin().thenLoop("idle")),
        WALK(RawAnimation.begin().thenLoop("walk")),
        RUN(RawAnimation.begin().thenLoop("run")),
        HURT(RawAnimation.begin().thenPlayAndHold("hurt")),
        HIDE(RawAnimation.begin().thenPlayAndHold("hide")),
        HIDDEN(RawAnimation.begin().thenLoop("hidden")),
        POP_UP(RawAnimation.begin().thenPlayAndHold("pop_up")),
        JUMP(RawAnimation.begin().thenPlayAndHold("jump_start")),
        LAND(RawAnimation.begin().thenPlayAndHold("jump_end"));

        final RawAnimation clip;
        Motion(RawAnimation clip) { this.clip = clip; }
    }

    private static final Motion[] MOTIONS = Motion.values();
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private WaxterConfig settings;
    private Difficulty difficulty;
    private Vec3 threat;
    private UUID aggressor;
    private int remaining;
    private int fleeUntil;
    private int landingTicks;
    private WaterAvoidingRandomStrollGoal wander;

    public Waxter(EntityType<? extends Waxter> type, Level level) {
        super(type, level);
        goalSelector.addGoal(0, new FloatGoal(this));
        if (!level.isClientSide) applySettings();
    }

    public static AttributeSupplier.Builder createAttributes() {
        var defaults = MobConfigs.WAXTER.defaults();
        return defaults.attributes().register(createMobAttributes());
    }

    public static boolean canSpawn(EntityType<Waxter> type, ServerLevelAccessor level, MobSpawnType reason,
                                   BlockPos pos, RandomSource random) {
        var ground = level.getBlockState(pos.below());
        return MobConfigs.WAXTER.get().spawnGroup(level.getBiome(pos)).enabled()
                && (ground.is(BlockTags.ANIMALS_SPAWNABLE_ON) || ground.is(Blocks.MYCELIUM))
                && level.getRawBrightness(pos, 0) > 8;
    }

    @Override public boolean removeWhenFarAway(double distance) { return false; }

    @Override public int getMaxSpawnClusterSize() {
        return MobConfigs.WAXTER.get().spawnGroup(level().getBiome(blockPosition())).maxGroupSize();
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(MOTION, Motion.IDLE.ordinal());
        builder.define(RATE, 1F);
    }

    private void applySettings() {
        settings = MobConfigs.WAXTER.get();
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
        };
        if (settings.behavior().wanderEnabled()) goalSelector.addGoal(5, wander);
    }

    private Motion motion() { return MOTIONS[entityData.get(MOTION)]; }
    private boolean roaming() { return remaining == 0 && fleeUntil == 0 && !isDisguised(); }
    public boolean isDisguised() { return motion() == Motion.HIDDEN; }

    private boolean canHideHere() {
        if (!settings.behavior().hideEnabled() || !onGround() || isInWater()) return false;
        BlockPos below = blockPosition().below();
        var ground = level().getBlockState(below);
        // Match mushroom support rules independently of ambient light.
        if (ground.is(BlockTags.MUSHROOM_GROW_BLOCK)) return true;
        var support = ground.canSustainPlant(level(), below, Direction.UP, Blocks.RED_MUSHROOM.defaultBlockState());
        return support.isDefault() ? ground.isSolidRender(level(), below) : support.isTrue();
    }

    private boolean seesAggressor() {
        if (aggressor == null) return false;
        var attacker = ((ServerLevel) level()).getEntity(aggressor);
        return attacker != null && attacker.isAlive() && hasLineOfSight(attacker);
    }

    private void play(Motion next, float rate) {
        entityData.set(MOTION, next.ordinal());
        entityData.set(RATE, rate);
    }

    private void begin(Motion next, int ticks, int clipTicks) {
        remaining = ticks;
        play(next, (float) clipTicks / ticks);
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (isDisguised() && aggressor != null) tag.putUUID("HiddenFrom", aggressor);
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (!level().isClientSide) {
            applySettings();
            if (tag.hasUUID("HiddenFrom")) {
                aggressor = tag.getUUID("HiddenFrom");
                play(Motion.HIDDEN, 1);
            }
        }
    }

    @Override public boolean hurt(DamageSource source, float damage) {
        if (!super.hurt(source, damage)) return false;
        if (!level().isClientSide && isAlive() && !isNoAi()) {
            var attacker = source.getEntity();
            aggressor = attacker == null ? null : attacker.getUUID();
            threat = attacker == null ? source.getSourcePosition() : attacker.position();
            getNavigation().stop();
            fleeUntil = landingTicks = 0;
            begin(Motion.HURT, settings.animations().hurtTicks(), 5);
        }
        return true;
    }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide || !isAlive()) return;
        if (settings != MobConfigs.WAXTER.get() || difficulty != DifficultyConfig.current()) applySettings();
        if (!isNoAi()) updateBehavior();
    }

    private void updateBehavior() {
        var behavior = settings.behavior();
        var clips = settings.animations();
        if (isDisguised() || motion() == Motion.HIDE) {
            if (!canHideHere() || !seesAggressor()) {
                begin(Motion.POP_UP, clips.popUpTicks(), 8);
            } else if (motion() == Motion.HIDE && --remaining == 0) {
                play(Motion.HIDDEN, 1);
            }
            return;
        }
        if (remaining > 0) {
            if (--remaining > 0) return;
            if (motion() == Motion.HURT) fleeUntil = tickCount + behavior.fleeTicks();
        }

        if (fleeUntil > 0) {
            if (!behavior.fleeEnabled() || tickCount >= fleeUntil) {
                getNavigation().stop();
                if (behavior.hideEnabled() && !isInWater() && !onGround()) {
                    play(Motion.JUMP, 1);
                    return;
                }
                if (canHideHere() && seesAggressor()) {
                    fleeUntil = landingTicks = 0;
                    begin(Motion.HIDE, clips.hideTicks(), 3);
                    return;
                }
                fleeUntil = 0;
            } else if (getNavigation().isDone()) {
                int radius = behavior.fleeRadiusBlocks();
                Vec3 dest = threat == null ? LandRandomPos.getPos(this, radius, 4)
                        : LandRandomPos.getPosAway(this, radius, 4, threat);
                if (dest != null) getNavigation().moveTo(dest.x, dest.y, dest.z, behavior.fleeSpeed());
            }
        }

        if (!onGround() && !isInWater() && (motion() == Motion.JUMP || getDeltaMovement().y > 0)) {
            play(Motion.JUMP, 1);
            landingTicks = 4;
        } else if (landingTicks > 0) {
            landingTicks--;
            play(Motion.LAND, 1);
        } else if (getNavigation().isDone()) {
            play(Motion.IDLE, 1);
        } else if (fleeUntil > 0) {
            play(Motion.RUN, clips.runSpeed());
        } else {
            play(Motion.WALK, clips.walkSpeed());
        }
    }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<Waxter>(this, "body", 0, frame -> {
            frame.getController().setAnimationSpeed(entityData.get(RATE));
            return frame.setAndContinue(motion().clip);
        }));
    }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}
