package com.micah.aerwiar.entity.chorkney;

import com.micah.aerwiar.Aerwiar;
import com.micah.aerwiar.config.Difficulty;
import com.micah.aerwiar.config.DifficultyConfig;
import com.micah.aerwiar.config.MobConfigs;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class Chorkney extends AbstractHorse implements GeoEntity {
    public enum Motion {
        IDLE, WALK("walk"), RUN("run"), JUMP_START("jump_start", 2.4), AIR("jump_air"),
        JUMP_LAND("jump_land", 2.8), GLIDE_START("glide_start", 2.8), GLIDE("glide"),
        LAND("land", 16), FLAP_GLIDE("flap_glide", 5.2), FLAP_CLOSED("flap_closed", 7.2);

        final RawAnimation clip;
        final double ticks;

        Motion() { clip = null; ticks = 0; }
        Motion(String name) { clip = RawAnimation.begin().thenLoop(name); ticks = 0; }
        Motion(String name, double ticks) {
            clip = RawAnimation.begin().thenPlayAndHold(name);
            this.ticks = ticks;
        }
    }

    private static final Motion[] MOTIONS = Motion.values();
    private static final EntityDataAccessor<Integer> MOTION = SynchedEntityData.defineId(Chorkney.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> FLAP_SEQUENCE = SynchedEntityData.defineId(Chorkney.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> RATE = SynchedEntityData.defineId(Chorkney.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> WALK_MULTIPLIER = SynchedEntityData.defineId(Chorkney.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> WATER_SPEED = SynchedEntityData.defineId(Chorkney.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> FALL_LIMIT = SynchedEntityData.defineId(Chorkney.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> BOOST = SynchedEntityData.defineId(Chorkney.class, EntityDataSerializers.FLOAT);
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private ChorkneyConfig settings;
    private Difficulty difficulty;
    private int tamingFishRemaining;
    private int motionEnd;
    private int renderedFlap;
    private int nextFlap;
    private int nextJump;
    private boolean jumpHeld;
    private boolean airborne;
    private boolean gliding;
    private boolean chasingPonkfin;
    private double takeoffY;

    public Chorkney(EntityType<? extends Chorkney> type, Level level) {
        super(type, level);
        if (!level.isClientSide) applySettings();
    }

    public static AttributeSupplier.Builder createAttributes() {
        var defaults = MobConfigs.CHORKNEY.defaults();
        return defaults.attributes().register(createBaseHorseAttributes())
                .add(Attributes.JUMP_STRENGTH, defaults.behavior().jumpStrength());
    }

    public static boolean canSpawn(EntityType<Chorkney> type, ServerLevelAccessor level, MobSpawnType reason,
                                   BlockPos pos, RandomSource random) {
        return MobConfigs.CHORKNEY.get().spawnGroup().enabled() && checkAnimalSpawnRules(type, level, reason, pos, random);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(MOTION, Motion.IDLE.ordinal());
        builder.define(FLAP_SEQUENCE, 0);
        builder.define(RATE, 1F);
        builder.define(WALK_MULTIPLIER, (float)MobConfigs.CHORKNEY.defaults().behavior().riddenWalkMultiplier());
        builder.define(WATER_SPEED, 0F);
        builder.define(FALL_LIMIT, 0F);
        builder.define(BOOST, 1F);
    }

    private void applySettings() {
        settings = MobConfigs.CHORKNEY.get();
        difficulty = DifficultyConfig.current();
        settings.attributes().apply(this, difficulty);
        var b = settings.behavior();
        getAttribute(Attributes.JUMP_STRENGTH).setBaseValue(b.jumpStrength());
        entityData.set(WALK_MULTIPLIER, (float)b.riddenWalkMultiplier());
        entityData.set(WATER_SPEED, b.waterRunningEnabled() ? (float)b.waterMinSpeed() : 0F);
        entityData.set(RATE, (float)settings.animations().playbackSpeed());
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (!isTamed() && tamingFishRemaining > 0) tag.putInt("TamingFishRemaining", tamingFishRemaining);
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        tamingFishRemaining = Math.max(0, tag.getInt("TamingFishRemaining"));
        if (!level().isClientSide) applySettings();
    }

    @Override protected void addBehaviourGoals() {
        goalSelector.addGoal(3, new TemptGoal(this, 1.0,
                Chorkney::isFish, false) {
            @Override public boolean canUse() {
                return !isVehicle() && settings.behavior().fishTemptation().enabled() && super.canUse();
            }

            @Override public void tick() {
                super.tick();
                var lure = settings.behavior().fishTemptation();
                chasingPonkfin = player.isHolding(Aerwiar.PONKFIN.get());
                getNavigation().setSpeedModifier(chasingPonkfin ? lure.ponkfinMultiplier() : lure.walkMultiplier());
            }

            @Override public void stop() {
                super.stop();
                chasingPonkfin = false;
            }
        });
        super.addBehaviourGoals();
    }

    @Override protected boolean canPerformRearing() { return false; }

    private static boolean isFish(ItemStack stack) {
        return stack.is(ItemTags.FISHES) || stack.is(Aerwiar.PONKFIN.get());
    }

    @Override public boolean isFood(ItemStack stack) {
        return stack.is(Aerwiar.PONKFIN.get()) || super.isFood(stack);
    }

    @Override protected boolean handleEating(Player player, ItemStack stack) {
        // Use vanilla hay healing and growth. fedFood consumes the actual held item.
        return super.handleEating(player, stack.is(Aerwiar.PONKFIN.get()) ? new ItemStack(Items.HAY_BLOCK) : stack);
    }

    @Override public InteractionResult mobInteract(Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (isTamed()) {
            if (stack.is(Items.HAY_BLOCK) || stack.is(Aerwiar.PONKFIN.get())) {
                if (!level().isClientSide) fedFood(player, stack);
                return InteractionResult.sidedSuccess(level().isClientSide);
            }
            return super.mobInteract(player, hand);
        }

        if (!isFish(stack)) return InteractionResult.PASS;
        if (!level().isClientSide && settings.behavior().tamingEnabled()) {
            if (tamingFishRemaining == 0) {
                var b = settings.behavior();
                tamingFishRemaining = random.nextIntBetweenInclusive(b.minTamingFish(), b.maxTamingFish());
            }
            if (tamingFishRemaining > 1 || tameWithName(player)) {
                tamingFishRemaining--;
                stack.consume(1, player);
            }
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override protected void doPlayerRide(Player player) {
        if (isTamed() && isSaddled()) super.doPlayerRide(player);
    }

    @Override public boolean canSprint() { return true; }

    private static boolean running(Player rider) {
        return rider.zza > 0 && rider.isSprinting();
    }

    @Override public float getRiddenSpeed(Player rider) {
        float speed = super.getRiddenSpeed(rider);
        return running(rider) ? speed : speed * entityData.get(WALK_MULTIPLIER);
    }

    // The rider simulates travel locally. On the server the horse's own velocity is
    // cleared each tick, so use the displacement from the last accepted vehicle move.
    private Vec3 velocity() {
        return getControllingPassenger() instanceof ServerPlayer rider ? rider.getKnownMovement() : getDeltaMovement();
    }

    @Override public boolean canStandOnFluid(FluidState fluid) {
        return fluid.is(FluidTags.WATER) && runningOnWater();
    }

    private boolean runningOnWater() {
        float min = entityData.get(WATER_SPEED);
        return min > 0 && getControllingPassenger() instanceof Player rider
                && running(rider) && velocity().horizontalDistanceSqr() >= min * min;
    }

    private boolean supported() {
        return level().getBlockCollisions(this, getBoundingBox().contract(0, getBbHeight(), 0).expandTowards(0, -0.04, 0)).iterator().hasNext();
    }

    // The client sends presses directly instead of charging a second jump on release.
    @Override public boolean canJump() {
        return !level().isClientSide && isTamed() && isSaddled() && isAlive();
    }

    public float boost() { return entityData.get(BOOST); }

    @Override public void handleStopJump() { jumpHeld = false; }

    @Override protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        jumpHeld = false;
    }

    @Override public void handleStartJump(int power) {
        if (!canJump() || !(getControllingPassenger() instanceof ServerPlayer rider)) return;
        jumpHeld = true;
        if (tickCount < nextJump || (hasFlapMotion() && tickCount < motionEnd)) return;
        var b = settings.behavior();
        Vec3 speed = velocity();
        float strength = boost();
        if (supported()) {
            if (airborne) return;
            takeoffY = getY();
            airborne = true;
            play(Motion.JUMP_START);
        } else {
            if (!b.airJumpEnabled() || isInWater() || isInLava()) return;
            airborne = true;
            boolean flap = b.flapEnabled() && rider.zza > 0 && tickCount >= nextFlap;
            play(flap ? Motion.FLAP_GLIDE : Motion.FLAP_CLOSED);
            entityData.set(FLAP_SEQUENCE, entityData.get(FLAP_SEQUENCE) + 1);
            if (flap) {
                speed = speed.add(Vec3.directionFromRotation(0, rider.getYRot()).scale(b.flapBoost() * strength));
                nextFlap = tickCount + b.flapCooldownTicks();
            }
        }
        nextJump = tickCount + b.jumpCooldownTicks();
        entityData.set(BOOST, (float)Math.max(b.minimumBoost(), strength * b.jumpRetention()));
        speed = new Vec3(speed.x, getJumpPower(1F) * strength, speed.z);
        rider.connection.send(new ClientboundSetEntityMotionPacket(getId(), speed));
        resetFallDistance();
    }

    @Override public void travel(Vec3 input) {
        float limit = entityData.get(FALL_LIMIT);
        if (limit > 0) {
            resetFallDistance();
            Vec3 speed = getDeltaMovement();
            if (speed.y < -limit) setDeltaMovement(speed.x, -limit, speed.z);
        }
        super.travel(input);
    }

    @Override public void tick() {
        if (!level().isClientSide && (settings != MobConfigs.CHORKNEY.get() || difficulty != DifficultyConfig.current())) {
            applySettings();
        }
        super.tick();
        if (level().isClientSide || !isAlive()) return;
        if (isVehicle() && isInWater() && !runningOnWater()) {
            ejectPassengers();
            setDeltaMovement(0, -0.2, 0);
        }
        updateMotion();
    }

    private void updateMotion() {
        var b = settings.behavior();
        boolean riding = getControllingPassenger() instanceof Player;
        boolean grounded = riding ? supported() : onGround();
        if (grounded || isInWater() || isInLava()) {
            // Allow the command to reach the rider before treating takeoff as a landing.
            if (motion() == Motion.JUMP_START && tickCount < motionEnd && riding) return;
            if (airborne) {
                play(gliding ? Motion.LAND : Motion.JUMP_LAND);
                nextJump = nextFlap = 0;
                entityData.set(BOOST, 1F);
                airborne = gliding = false;
                entityData.set(FALL_LIMIT, 0F);
            }
            takeoffY = getY();
            if (tickCount >= motionEnd) {
                double speed = velocity().horizontalDistance();
                boolean run = getControllingPassenger() instanceof Player rider
                        ? running(rider) : chasingPonkfin || speed > getAttributeValue(Attributes.MOVEMENT_SPEED) * 0.85;
                play(speed < 0.01 ? Motion.IDLE : run ? Motion.RUN : Motion.WALK);
            }
            return;
        }

        if (!airborne) {
            airborne = true;
            if (tickCount == 1) takeoffY = getY();
        }
        if (tickCount > nextJump && boost() < 1F) {
            entityData.set(BOOST, Math.min(1F, boost() + 1F / b.boostRecoveryTicks()));
        }
        boolean glide = b.glideEnabled() && (riding ? jumpHeld : takeoffY - getY() >= b.glideDropBlocks());
        if (glide != gliding) {
            gliding = glide;
            if (!hasFlapMotion() && motion() != Motion.JUMP_START) {
                play(gliding ? Motion.GLIDE_START : Motion.AIR);
            }
        }
        if (tickCount >= motionEnd) play(gliding ? Motion.GLIDE : Motion.AIR);
        double limit = motion() == Motion.FLAP_GLIDE ? b.flapFallSpeed() : b.glideFallSpeed();
        entityData.set(FALL_LIMIT, gliding ? (float)limit : 0F);
        if (gliding) resetFallDistance();
    }

    public Motion motion() { return MOTIONS[entityData.get(MOTION)]; }

    private boolean hasFlapMotion() {
        return motion() == Motion.FLAP_GLIDE || motion() == Motion.FLAP_CLOSED;
    }

    private void play(Motion motion) {
        entityData.set(MOTION, motion.ordinal());
        motionEnd = tickCount + (int)Math.ceil(motion.ticks / entityData.get(RATE));
    }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<Chorkney>(this, "body", 0, frame -> {
            // Consecutive flaps can reach the client without an intervening air pose.
            if (hasFlapMotion() && renderedFlap != entityData.get(FLAP_SEQUENCE)) {
                renderedFlap = entityData.get(FLAP_SEQUENCE);
                frame.getController().forceAnimationReset();
            }
            frame.getController().setAnimationSpeed(entityData.get(RATE));
            return motion() == Motion.IDLE ? PlayState.STOP : frame.setAndContinue(motion().clip);
        }));
    }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}
