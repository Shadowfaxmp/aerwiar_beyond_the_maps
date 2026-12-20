package com.micah.aerwiar.entity.fang.infantry;

import com.micah.aerwiar.Aerwiar;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.item.ItemEntity;
import com.micah.aerwiar.entity.fang.squadronleader.FangSquadronLeader;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ServerLevelAccessor;
import net.neoforged.neoforge.event.EventHooks;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import software.bernie.geckolib.animation.PlayState;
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
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.Comparator;
import java.util.EnumSet;

public final class Fang extends AbstractFang implements GeoEntity {
    private static final EntityDataAccessor<Boolean> CLIMBING =
            SynchedEntityData.defineId(Fang.class, EntityDataSerializers.BOOLEAN);
    private static final RawAnimation CLIMB = RawAnimation.begin().thenLoop("climb");

    @Override protected PathNavigation createNavigation(Level level) { return new FangNavigation(this, level); }
    FangInfantryConfig.Behavior behavior() { return settings.behavior(); }
    void setClimbing(boolean value) { entityData.set(CLIMBING, value); }

    private static final EntityDataAccessor<Integer> ACTIVITY =
            SynchedEntityData.defineId(Fang.class, EntityDataSerializers.INT);
    private static final RawAnimation SIT = RawAnimation.begin().thenPlayAndHold("sit_ground_start");
    private static final RawAnimation REST = RawAnimation.begin().thenLoop("sit_ground_loop");
    private static final RawAnimation RISE = RawAnimation.begin().thenPlayAndHold("sit_ground_end");

    public enum Activity {
        NONE(null, 0),
        SNIFF("sniff_air", 30), WIPE("wipe_mouth", 24), YAWN("yawn", 40),
        SCRATCH("scratch_head", 40), LAUGH("laugh", 36), WARM("sit_warm_hands", 60),
        EAT_START("eat_start", 10), EAT("eat_loop", 24), EAT_END("eat_end", 10),
        SIT_EAT_START("sit_eat_start", 8), SIT_EAT("sit_eat_loop", 24), SIT_EAT_END("sit_eat_end", 8);

        final RawAnimation clip;
        final int ticks;

        Activity(String name, int ticks) {
            this.clip = name == null ? null : RawAnimation.begin().thenPlayAndHold(name);
            this.ticks = ticks;
        }
    }

    private static final Activity[] ACTIVITIES = Activity.values();
    private static final Activity[] GESTURES = {Activity.WARM, Activity.YAWN, Activity.WIPE, Activity.SCRATCH, Activity.LAUGH};
    private int gestureIndex;
    private int nextGesture;
    private int nextSniff;
    private int activityEnd;

    private static final EntityDataAccessor<Boolean> LOOKING =
            SynchedEntityData.defineId(Fang.class, EntityDataSerializers.BOOLEAN);
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
    private static final RawAnimation SWIM = RawAnimation.begin().thenLoop("swim");
    private static final RawAnimation SPRINT = RawAnimation.begin().thenLoop("sprint");
    private static final RawAnimation LOOK = RawAnimation.begin().thenPlay("look_around");
    private static final EntityDataAccessor<Long> WARNING_END =
            SynchedEntityData.defineId(Fang.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Long> SPEAR_RETURN =
            SynchedEntityData.defineId(Fang.class, EntityDataSerializers.LONG);

    public enum Role {
        SWORD(RawAnimation.begin().thenPlay("sword_slash_horizontal_right"), 7),
        AXE(RawAnimation.begin().thenPlay("axe_overhead"), 13),
        BOW(RawAnimation.begin().thenPlay("bow_nock").thenPlay("bow_draw").thenPlay("bow_release"), 12 + 16 + 2),
        SPEAR(RawAnimation.begin().thenPlay("spear_throw_start").thenPlay("spear_throw_release"), 12 + 4);

        final RawAnimation attack;
        final int contactTick;

        Role(RawAnimation attack, int contactTick) {
            this.attack = attack;
            this.contactTick = contactTick;
        }
    }

    // Independent of the low UUID bits used for armor. Stable across saves and on tracking clients.
    public Role role() {
        return switch ((int)(getUUID().getMostSignificantBits() >>> 62)) {
            case 0 -> Role.SWORD;
            case 1 -> Role.AXE;
            case 2 -> Role.BOW;
            default -> Role.SPEAR;
        };
    }

    public boolean weaponVisible() {
        long now = level().getGameTime();
        return (isAggressive() || now < entityData.get(WARNING_END)) && now >= entityData.get(SPEAR_RETURN);
    }

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final Goal retaliation = new HurtByTargetGoal(this);
    private final SimpleContainer inventory = new SimpleContainer(3);
    private final Goal hunt = new NearestAttackableTargetGoal<>(this, Player.class, true);
    private final Goal look = new RandomLookAroundGoal(this) {
        @Override public boolean canUse() { return getTarget() == null && super.canUse(); }
        @Override public void start() { super.start(); entityData.set(LOOKING, true); }
        @Override public void stop() { super.stop(); entityData.set(LOOKING, false); }
    };
    private Goal wander;
    private final PlacedLoafGoal placedLoaf = new PlacedLoafGoal(this);
    final FangSquadGoal squad = new FangSquadGoal(this);

    public void joinSquad(FangSquadronLeader leader) { squad.join(leader); }
    FangInfantryConfig.Squad squadSettings() { return settings.behavior().squad(); }
    double regroupSpeed() { return settings.behavior().pursuitSpeedMultiplier(); }
    public boolean campNight() { return isColdNight() && settings.behavior().night().campfireEnabled(); }
    @Override protected AbstractFang campHost() { return squad.campHost(); }
    public boolean buildsCamp() {
        return squad.duty() == FangSquadGoal.Duty.SOLO || squad.duty() == FangSquadGoal.Duty.BUILDER;
    }

    @Override protected boolean canCamp() { return super.canCamp() && !squad.lookout(); }

    private final Goal combat = new CombatGoal();
    private long nextWarning;
    private FangInfantryConfig settings;
    private Difficulty difficulty;
    private long nextAttack;

    public Fang(EntityType<? extends Fang> type, Level level) {
        super(type, level);
        if (!level.isClientSide) {
            goalSelector.addGoal(0, new FloatGoal(this));
            goalSelector.addGoal(1, combat);
            goalSelector.addGoal(1, placedLoaf);
            goalSelector.addGoal(1, new CollectFoodGoal());
            goalSelector.addGoal(1, squad);
            targetSelector.addGoal(3, new FoodHuntGoal());
            applySettings();
        }
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
                                        MobSpawnType type, SpawnGroupData data) {
        var result = super.finalizeSpawn(level, difficulty, type, data);
        var spawn = settings.spawning();
        int count = random.nextIntBetweenInclusive(spawn.minRottenFlesh(), spawn.maxRottenFlesh());
        if (count > 0) inventory.addItem(new ItemStack(Items.ROTTEN_FLESH, count));
        return result;
    }

    // CampfireBlockEntity consumes one item directly from this stack on success.
    public ItemStack cookingFlesh() {
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            var stack = inventory.getItem(slot);
            if (stack.is(Items.ROTTEN_FLESH)) return stack;
        }
        return ItemStack.EMPTY;
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        super.dropCustomDeathLoot(level, source, recentlyHit);
        inventory.removeAllItems().forEach(this::spawnAtLocation);
    }

    private boolean prey(LivingEntity entity) {
        if (!squad.inRange(entity)) return false;
        if (entity.getType() == EntityType.ZOMBIE) return settings.behavior().huntZombiesAtNight()
                && inventory.canAddItem(Items.ROTTEN_FLESH.getDefaultInstance());
        return squad.duty() == FangSquadGoal.Duty.HUNTER && squadSettings().huntAnimals()
                && (entity.getType() == EntityType.RABBIT || entity.getType() == EntityType.CHICKEN)
                && entity instanceof Animal animal && !animal.isBaby() && !animal.isLeashed() && !animal.hasCustomName();
    }

    private final class FoodHuntGoal extends NearestAttackableTargetGoal<LivingEntity> {
        FoodHuntGoal() {
            super(Fang.this, LivingEntity.class, 10, true, false, Fang.this::prey);
        }

        private boolean hunting() {
            return isColdNight() && (squad.duty() == FangSquadGoal.Duty.HUNTER || squad.duty() == FangSquadGoal.Duty.SOLO)
                    && squad.inRange(Fang.this)
                    && (ranged() == null ? melee().enabled() : ranged().enabled());
        }

        @Override public boolean canUse() {
            return getTarget() == null && hunting() && super.canUse();
        }

        @Override public void start() {
            // A food hunt should not broadcast a squad combat alert.
            assignTarget(target);
        }

        @Override public boolean canContinueToUse() {
            return getTarget() == target && hunting() && prey(target) && super.canContinueToUse();
        }

        @Override public void stop() {
            if (getTarget() == target) super.stop();
            target = null;
        }
    }

    private final class CollectFoodGoal extends Goal {
        private ItemEntity drop;
        private int nextSearch;
        private int deadline;

        CollectFoodGoal() { setFlags(EnumSet.of(Flag.MOVE)); }

        private boolean available(ItemEntity item) {
            if (!item.isAlive() || item.hasPickUpDelay() || !squad.inRange(item) || squad.lookout()) return false;
            var stack = item.getItem();
            boolean meat = squad.duty() == FangSquadGoal.Duty.HUNTER && squadSettings().huntAnimals()
                    && (stack.is(Items.CHICKEN) || stack.is(Items.RABBIT));
            return (meat || stack.is(Items.ROTTEN_FLESH) && settings.behavior().collectRottenFlesh()
                    && inventory.canAddItem(stack)) && hasLineOfSight(item);
        }

        @Override public boolean canUse() {
            if (getTarget() != null || tickCount < nextSearch || squad.lookout()) return false;
            nextSearch = tickCount + 20;
            if (!EventHooks.canEntityGrief(level(), Fang.this)) return false;
            double range = getAttributeValue(Attributes.FOLLOW_RANGE);
            drop = level().getEntitiesOfClass(ItemEntity.class, getBoundingBox().inflate(range, 4, range),
                    this::available).stream().min(Comparator.comparingDouble(Fang.this::distanceToSqr)).orElse(null);
            return drop != null;
        }

        @Override public void start() { deadline = tickCount + 160; }

        @Override public boolean canContinueToUse() {
            return getTarget() == null && tickCount < deadline && available(drop);
        }

        @Override public void tick() {
            if (!closerThan(drop, loafSettings().pickupRangeBlocks())) {
                if (getNavigation().isDone() || tickCount % 10 == 0)
                    getNavigation().moveTo(drop, settings.behavior().pursuitSpeedMultiplier());
                return;
            }
            if (available(drop) && EventHooks.canEntityGrief(level(), Fang.this)) {
                int count = drop.getItem().getCount();
                var left = drop.getItem();
                if (left.is(Items.ROTTEN_FLESH)) left = inventory.addItem(left);
                else {
                    eat(level(), left);
                }
                take(drop, count - left.getCount());
                if (left.isEmpty()) drop.discard();
                else drop.setItem(left);
            }
            deadline = tickCount;
        }

        @Override public void stop() {
            getNavigation().stop();
            drop = null;
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        var defaults = MobConfigs.FANG.defaults();
        return defaults.attributes().register(createMonsterAttributes())
                .add(Attributes.ATTACK_DAMAGE, defaults.attacks().melee().damage());
    }

    boolean canEatPlacedLoaf() {
        return canCamp() && loafSettings().eatEnabled() && getOffhandItem().isEmpty();
    }

    @Override protected Maggotloaf loafSettings() { return settings.behavior().maggotloaf(); }
    @Override protected Alert alertSettings() { return settings.behavior().alert(); }

    private void applySettings() {
        var previous = settings;
        settings = MobConfigs.FANG.get();
        difficulty = DifficultyConfig.current();
        applyAttributes(settings.attributes(), settings.behavior().night(), difficulty);
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(melee().damage() * difficulty.damage());
        var behavior = settings.behavior();
        if (previous != null && previous.behavior().equals(behavior)) return;
        ((GroundPathNavigation) getNavigation()).setCanOpenDoors(behavior.openDoors());
        if (previous != null) {
            goalSelector.removeGoal(wander);
            goalSelector.removeGoal(look);
            targetSelector.removeGoal(retaliation);
            targetSelector.removeGoal(hunt);
        }
        wander = new WaterAvoidingRandomStrollGoal(this, behavior.wanderSpeedMultiplier());
        if (behavior.wander()) goalSelector.addGoal(3, wander);
        if (behavior.lookAround()) goalSelector.addGoal(4, look);
        if (behavior.retaliate()) targetSelector.addGoal(1, retaliation);
        if (behavior.attackOnSight()) targetSelector.addGoal(2, hunt);
    }

    private FangInfantryConfig.Melee melee() {
        return role() == Role.AXE ? settings.attacks().axe() : settings.attacks().melee();
    }

    private FangInfantryConfig.Ranged ranged() {
        return switch (role()) {
            case BOW -> settings.attacks().bow();
            case SPEAR -> settings.attacks().spear();
            default -> null;
        };
    }

    private void openDoorOnPath() {
        var path = getNavigation().getPath();
        if (path == null || path.isDone()) return;
        var pos = path.getNextNodePos();
        if (!pos.closerToCenterThan(position(), 1.6)) return;
        var state = level().getBlockState(pos);
        if (DoorBlock.isWoodenDoor(state) && !state.getValue(DoorBlock.OPEN)) {
            ((DoorBlock) state.getBlock()).setOpen(this, level(), state, pos, true);
            triggerAnim("gesture", "open_door");
        }
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (settings.behavior().openDoors()) openDoorOnPath();
        updateActivity();
        if (activity() != Activity.NONE || isUsingItem() || pursuingLoaf() || placedLoaf.active() || camping() || getTarget() != null || role() != Role.BOW) return;
        var warning = settings.behavior().warning();
        long now = level().getGameTime();
        if (!warning.enabled() || now < nextWarning) return;
        nextWarning = now + warning.intervalTicks();
        Player player = level().getNearestPlayer(this, warning.rangeBlocks());
        if (player != null && hasLineOfSight(player)) {
            lookAt(player, 30, 30);
            setYBodyRot(getYRot());
            entityData.set(WARNING_END, now + 26); // 16 ticks to draw, 10 to cancel
            triggerAnim("body", "warning");
        }
    }

    private final class CombatGoal extends Goal {
        private LivingEntity windingUp;
        private long impact;

        CombatGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public boolean canUse() { return getTarget() != null && canAttack(getTarget()); }

        @Override public void start() {
            entityData.set(WARNING_END, 0L);
            setAggressive(true);
            getNavigation().stop();
        }

        @Override public void stop() {
            windingUp = null;
            setAggressive(false);
            setSprinting(false);
            getNavigation().stop();
        }

        @Override public void tick() {
            LivingEntity target = getTarget();
            if (target == null || !canAttack(target)) return;
            getLookControl().setLookAt(target, 30, 30);
            lookAt(target, 30, 30);
            setYBodyRot(getYRot());
            var shot = ranged();
            boolean enabled = shot == null ? melee().enabled() : shot.enabled();
            double reach = shot == null ? melee().rangeBlocks() : shot.rangeBlocks();
            boolean inReach = hasLineOfSight(target) && distanceToSqr(target) <= reach * reach;
            long now = level().getGameTime();
            if (windingUp != null) {
                if (now < impact) return;
                if (target == windingUp && inReach && enabled) {
                    if (shot == null) doHurtTarget(target);
                    else fire(target, shot);
                }
                windingUp = null;
            }
            setSprinting(enabled && !inReach);
            if (isSprinting()) {
                if (getNavigation().isDone() || tickCount % 10 == 0)
                    getNavigation().moveTo(target, settings.behavior().pursuitSpeedMultiplier());
                return;
            }
            getNavigation().stop();
            if (!enabled || now < nextAttack) return;
            windingUp = target;
            impact = now + role().contactTick;
            int cooldown = shot == null ? melee().cooldownTicks() : shot.cooldownTicks();
            nextAttack = now + Math.max(role().contactTick + 1, difficulty.cooldownTicks(cooldown));
            triggerAnim("body", role().name());
        }
    }

    private void fire(LivingEntity target, FangInfantryConfig.Ranged shot) {
        boolean bow = role() == Role.BOW;
        double damage = shot.damage() * difficulty.damage();
        AbstractArrow projectile = bow ? new FangArrow(this, damage) : new FangSpear(this, damage);
        var aim = target.getBoundingBox().getCenter().subtract(projectile.position());
        double flight = aim.length() / shot.speedBlocksPerTick();
        projectile.shoot(aim.x, aim.y + 0.025 * flight * flight, aim.z, shot.speedBlocksPerTick(), 0);
        level().addFreshEntity(projectile);
        if (!bow) entityData.set(SPEAR_RETURN, nextAttack);
        playSound(bow ? SoundEvents.SKELETON_SHOOT : SoundEvents.DROWNED_SHOOT, 1, 1);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (squad.leaderId != null) tag.putUUID("SquadLeader", squad.leaderId);
        tag.put("Inventory", inventory.createTag(registryAccess()));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        squad.leaderId = tag.hasUUID("SquadLeader") ? tag.getUUID("SquadLeader") : null;
        inventory.fromTag(tag.getList("Inventory", Tag.TAG_COMPOUND), registryAccess());
        if (!level().isClientSide) applySettings();
    }

    @Override
    public void tick() {
        if (level() instanceof ServerLevel server) {
            boolean changed = settings != MobConfigs.FANG.get() || nightChanged() || difficulty != DifficultyConfig.current();
            if (changed) applySettings();
            if (changed || tickCount % 20 == 0) squad.update(server);
        }
        super.tick();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ACTIVITY, Activity.NONE.ordinal());
        builder.define(CLIMBING, false);
        builder.define(LOOKING, false);
        builder.define(WARNING_END, 0L);
        builder.define(SPEAR_RETURN, 0L);
    }

    @Override protected boolean eatsSeated() { return true; }

    public Activity activity() { return ACTIVITIES[entityData.get(ACTIVITY)]; }
    public boolean eatingLoaf() {
        return switch (activity()) {
            case EAT_START, EAT, EAT_END, SIT_EAT_START, SIT_EAT, SIT_EAT_END -> true;
            default -> false;
        };
    }

    private void play(Activity activity) {
        entityData.set(ACTIVITY, activity.ordinal());
        activityEnd = tickCount + activity.ticks;
    }

    private void updateActivity() {
        var options = settings.animations();
        if (!canCamp()) {
            play(Activity.NONE);
            return;
        }
        int chewing = placedLoaf.chewingTicks();
        if (chewing > 0 || getUseItem().is(Aerwiar.MAGGOTLOAF.get())) {
            if (level().getGameTime() < entityData.get(WARNING_END)) {
                entityData.set(WARNING_END, 0L);
                stopTriggeredAnim("body", "warning");
            }
            boolean sit = isSeated();
            Activity start = sit ? Activity.SIT_EAT_START : Activity.EAT_START;
            Activity end = sit ? Activity.SIT_EAT_END : Activity.EAT_END;
            int remaining = chewing > 0 ? PlacedLoafGoal.BITE_TICKS - chewing : getUseItemRemainingTicks();
            int elapsed = chewing > 0 ? chewing : getTicksUsingItem();
            if (remaining <= end.ticks) play(end);
            else if (elapsed < start.ticks) play(start);
            else play(sit ? Activity.SIT_EAT : Activity.EAT);
            return;
        }
        if (eatingLoaf()) {
            if (getOffhandItem().isEmpty() && options.campGesturesEnabled()) {
                play(Activity.WIPE);
                nextGesture = tickCount + options.gestureIntervalTicks();
                return;
            }
            play(Activity.NONE);
        }
        if (weaponVisible() || seatTime() < -1 || isSeated() && level().getGameTime() - seatTime() < SIT_TICKS) {
            play(Activity.NONE);
            return;
        }
        if (tickCount < activityEnd) return;
        if (options.sniffEnabled() && tickCount >= nextSniff) {
            nextSniff = tickCount + 20;
            if (smellsFlesh(options.sniffRadiusBlocks())) {
                play(Activity.SNIFF);
                nextSniff = tickCount + options.sniffIntervalTicks();
                return;
            }
        }
        if (isSeated() && options.campGesturesEnabled() && tickCount >= nextGesture) {
            play(GESTURES[gestureIndex]);
            gestureIndex = (gestureIndex + 1) % GESTURES.length;
            nextGesture = tickCount + options.gestureIntervalTicks();
        } else {
            play(Activity.NONE);
        }
    }

    private boolean smellsFlesh(int radius) {
        // Only inspect block entities in loaded chunks, including other nearby fires.
        var origin = blockPosition();
        for (int x = (origin.getX() - radius) >> 4; x <= (origin.getX() + radius) >> 4; x++) {
            for (int z = (origin.getZ() - radius) >> 4; z <= (origin.getZ() + radius) >> 4; z++) {
                var chunk = level().getChunkSource().getChunkNow(x, z);
                if (chunk == null) continue;
                for (var block : chunk.getBlockEntities().values()) {
                    if (block instanceof CampfireBlockEntity fire && fire.getBlockPos().closerToCenterThan(position(), radius)
                            && fire.getBlockState().getValue(CampfireBlock.LIT)
                            && fire.getItems().stream().anyMatch(stack -> stack.is(Items.ROTTEN_FLESH))) return true;
                }
            }
        }
        return false;
    }

    private RawAnimation campAnimation() {
        if (eatingLoaf()) return activity().clip;
        if (seatTime() == -1) return null;
        if (!isSeated()) return RISE;
        if (level().getGameTime() - seatTime() < SIT_TICKS) return SIT;
        return activity() == Activity.WARM ? Activity.WARM.clip : REST;
    }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        var body = new AnimationController<>(this, "body", 0, state -> {
            if (entityData.get(CLIMBING)) return state.setAndContinue(CLIMB);
            var camp = campAnimation();
            if (camp != null) return state.setAndContinue(camp);
            if (state.isMoving()) {
                if (isInDeepWater()) return state.setAndContinue(SWIM);
                return state.setAndContinue(isSprinting() ? SPRINT : WALK);
            }
            return state.setAndContinue(entityData.get(LOOKING) ? LOOK : IDLE);
        });
        for (Role role : Role.values()) body.triggerableAnim(role.name(), role.attack);
        controllers.add(body.triggerableAnim("warning", RawAnimation.begin().thenPlay("bow_draw").thenPlay("bow_cancel")));
        // These clips only key upper-body bones. Keep the seated legs and tail underneath.
        controllers.add(new AnimationController<>(this, "gesture", 2, state -> {
            if (activity() == Activity.NONE || activity() == Activity.WARM || eatingLoaf()) {
                state.getController().forceAnimationReset();
                return PlayState.STOP;
            }
            return state.setAndContinue(activity().clip);
        }).triggerableAnim("open_door", RawAnimation.begin().thenPlay("open_door")));
    }
}
