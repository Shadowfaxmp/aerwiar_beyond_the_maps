package com.micah.aerwiar.entity.thwap;

import com.micah.aerwiar.Aerwiar;
import com.micah.aerwiar.TotatoVineBlock;
import com.micah.aerwiar.config.Difficulty;
import com.micah.aerwiar.config.DifficultyConfig;
import com.micah.aerwiar.config.MobConfigs;
import java.util.Comparator;
import java.util.HashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class GardenThwap extends PathfinderMob implements GeoEntity {
    public enum Action { FREE, RUN, JUMP, EAT, BURROW, HIDDEN, PEEK, DOWN, EMERGE }
    enum Gait { REST, WADDLE, WALK, RUN }
    private static final Gait[] GAITS = Gait.values();
    private static final EntityDataAccessor<Integer> GAIT = SynchedEntityData.defineId(GardenThwap.class, EntityDataSerializers.INT);

    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(GardenThwap.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> START = SynchedEntityData.defineId(GardenThwap.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> DURATION = SynchedEntityData.defineId(GardenThwap.class, EntityDataSerializers.INT);
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private ThwapConfig settings;
    private Difficulty difficulty;
    private BlockPos target;
    private ItemStack meal = ItemStack.EMPTY;
    private boolean hasTotato;
    private int nextSearch;
    private int nextWander;
    private int fleeUntil;

    public GardenThwap(EntityType<? extends GardenThwap> type, Level level) {
        super(type, level);
        if (!level.isClientSide) applySettings();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return MobConfigs.GARDEN_THWAP.defaults().attributes().register(createMobAttributes());
    }

    public static boolean canSpawn(EntityType<GardenThwap> type, ServerLevelAccessor level, MobSpawnType reason,
                                   BlockPos pos, RandomSource random) {
        var spawn = MobConfigs.GARDEN_THWAP.get().spawning();
        if (!spawn.group().enabled()) return false;
        int radius = spawn.gardenRadiusBlocks();
        for (BlockPos soil : BlockPos.withinManhattan(pos.below(), radius, 2, radius)) {
            if (level.hasChunkAt(soil) && (level.getBlockState(soil).is(Blocks.FARMLAND)
                    || level.getBlockState(soil.above()).is(Aerwiar.TOTATO_VINE.get()))) return true;
        }
        return false;
    }

    private void applySettings() {
        settings = MobConfigs.GARDEN_THWAP.get();
        difficulty = DifficultyConfig.current();
        settings.attributes().apply(this, difficulty);
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        hasTotato = tag.getBoolean("HasTotato");
        if (!level().isClientSide) applySettings();
        if (!level().isClientSide && tag.contains("Burrow")) {
            target = BlockPos.of(tag.getLong("Burrow"));
            begin(Action.HIDDEN, settings.behavior().hideTicks());
        }
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("HasTotato", hasTotato);
        if (underground()) tag.putLong("Burrow", target.asLong());
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder data) {
        super.defineSynchedData(data);
        data.define(ACTION, 0);
        data.define(GAIT, Gait.REST.ordinal());
        data.define(START, 0L);
        data.define(DURATION, 0);
    }

    private static final Action[] ACTIONS = Action.values();
    public Action action() { return ACTIONS[entityData.get(ACTION)]; }
    Gait gait() { return GAITS[entityData.get(GAIT)]; }
    public int duration() { return entityData.get(DURATION); }
    public long age() { return Math.max(0, level().getGameTime() - entityData.get(START)); }
    private boolean underground() {
        return switch (action()) {
            case HIDDEN, PEEK, DOWN, EMERGE -> true;
            default -> false;
        };
    }

    boolean occupies(BlockPos pos) { return isAlive() && underground() && pos.equals(target); }
    @Override public boolean isPushable() { return !underground() && super.isPushable(); }
    @Override public boolean isPickable() { return action() != Action.HIDDEN && super.isPickable(); }
    @Override protected void registerGoals() { goalSelector.addGoal(0, new FloatGoal(this)); }
    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new ThwapAnimationController(this));
    }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }

    private void begin(Action action, int ticks) {
        navigation.stop();
        entityData.set(GAIT, Gait.REST.ordinal());
        entityData.set(ACTION, action.ordinal());
        entityData.set(START, level().getGameTime());
        entityData.set(DURATION, ticks);
    }

    @Override protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack sack = player.getItemInHand(hand);
        if ((!sack.is(Aerwiar.BURLAP_SACK.get()) && !sack.is(Aerwiar.THWAP_BUNDLE.get()))
                || sack.getCount() != 1 || !isAlive() || action() == Action.HIDDEN
                || isPassenger() || isVehicle() || player.isSpectator()) {
            return super.mobInteract(player, hand);
        }
        if (level().isClientSide) return InteractionResult.SUCCESS;
        if (!MobConfigs.GARDEN_THWAP.get().behavior().bundlePickupEnabled()) return InteractionResult.PASS;
        var thwaps = ThwapBundleItem.contents(sack);
        if (thwaps.size() >= ThwapBundleItem.CAPACITY) return InteractionResult.FAIL;

        reset();
        if (isLeashed()) dropLeash(true, true);
        CompoundTag data = saveWithoutId(new CompoundTag());
        // Copied sacks must release distinct entities.
        data.remove("UUID");
        thwaps.add(data);
        player.setItemInHand(hand, ThwapBundleItem.withContents(sack, thwaps));
        playSound(SoundEvents.BUNDLE_INSERT);
        discard();
        return InteractionResult.CONSUME;
    }

    private void reset() {
        if (underground() && level().hasChunkAt(target) && level().getBlockState(target).is(Aerwiar.THWAP_BURROW_GRASS.get())) {
            level().removeBlock(target, false);
        }
        target = null;
        meal = ItemStack.EMPTY;
        nextSearch = 0;
        begin(Action.FREE, 0);
    }

    @Override public void tick() {
        if (!level().isClientSide && (settings != MobConfigs.GARDEN_THWAP.get() || difficulty != DifficultyConfig.current())) {
            applySettings();
        }
        super.tick();
    }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        var behavior = settings.behavior();
        Player player = behavior.fleeEnabled() ? level().getNearestPlayer(getX(), getY(), getZ(),
                behavior.fearRadiusBlocks(), entity -> entity instanceof Player p && p.isAlive() && !p.isCreative() && !p.isSpectator() && hasLineOfSight(p)) : null;
        if (underground() || action() == Action.BURROW) {
            hide(player);
            return;
        }
        if (player != null) {
            var attack = settings.attacks().totatoThrow();
            if (hasTotato && attack.enabled()) {
                lookAt(player, 180, 90);
                var fruit = new ThrownTotato(this, player, (float) (attack.damage() * difficulty.damage()),
                        (float) attack.speedBlocksPerTick());
                if (level().addFreshEntity(fruit)) {
                    hasTotato = false;
                    playSound(SoundEvents.SNOWBALL_THROW);
                }
            }
            fleeUntil = tickCount + behavior.fleeTicks();
        }
        if (behavior.fleeEnabled() && tickCount < fleeUntil) {
            flee(player);
            return;
        }
        if (action() == Action.RUN) reset();
        if (action() == Action.EAT) {
            if (age() >= duration()) reset();
            else if (age() % 7 == 1) {
                playSound(SoundEvents.GENERIC_EAT, 0.5F, 1.4F);
                ((ServerLevel) level()).sendParticles(new ItemParticleOption(ParticleTypes.ITEM, meal),
                        getX(), getY() + 0.25, getZ(), 5, 0.1, 0.08, 0.1, 0.02);
            }
            return;
        }
        if (!behavior.raidEnabled() || !EventHooks.canEntityGrief(level(), this)) {
            if (target != null) reset();
            wander();
            return;
        }
        if (action() == Action.JUMP) {
            if (age() == Math.round(duration() * 0.7 / 1.04)) land();
            if (age() >= duration()) {
                if (meal.isEmpty()) reset();
                else begin(Action.EAT, settings.animations().eatTicks());
            }
            return;
        }
        if (target != null && level().getBlockState(target).is(Aerwiar.TOTATO_VINE.get())) {
            if (!behavior.stealTotatoesEnabled() || TotatoVineBlock.firstRipeSection(level(), target) == null) reset();
            else if (canReachFruit(target)) begin(Action.JUMP, settings.animations().jumpTicks());
            else if (navigation.isDone()) reset();
            return;
        }
        if (target != null && !level().getBlockState(target).is(Blocks.FARMLAND)) reset();
        if (target != null && above(target)) {
            begin(Action.JUMP, settings.animations().jumpTicks());
        } else if (target != null && target.above().distToCenterSqr(position()) < 2.25) {
            // Navigation can finish while the hitbox still rests on the taller grass beside the field.
            getMoveControl().setWantedPosition(target.getX() + 0.5, getY(), target.getZ() + 0.5,
                    behavior.raidSpeedMultiplier());
        } else if (tickCount >= nextSearch) {
            nextSearch = tickCount + 30;
            int radius = behavior.gardenRadiusBlocks();
            target = null;
            if (behavior.stealTotatoesEnabled() && !hasTotato && seekTotato(radius)) return;
            for (BlockPos soil : BlockPos.withinManhattan(blockPosition().below(), radius, 2, radius)) {
                if (!level().hasChunkAt(soil) || !level().getBlockState(soil).is(Blocks.FARMLAND)) continue;
                if (level().getBlockState(soil.above()).is(Aerwiar.TOTATO_VINE.get())) continue;
                if (above(soil) || navigation.moveTo(soil.getX() + 0.5, soil.getY() + 1, soil.getZ() + 0.5,
                        behavior.raidSpeedMultiplier())) {
                    target = soil.immutable();
                    entityData.set(GAIT, Gait.REST.ordinal());
                    break;
                }
            }
        }
        if (target == null) wander();
    }

    private boolean seekTotato(int radius) {
        for (BlockPos pos : BlockPos.withinManhattan(blockPosition(), radius, 2, radius)) {
            if (!level().hasChunkAt(pos)) continue;
            var state = level().getBlockState(pos);
            if (!state.is(Aerwiar.TOTATO_VINE.get()) || !state.getValue(TotatoVineBlock.ROOT)
                    || TotatoVineBlock.firstRipeSection(level(), pos) == null) continue;
            if (!canReachFruit(pos)) {
                // Ground navigation can redirect a solid destination to the top of the trellis.
                var approaches = new HashSet<BlockPos>();
                for (Direction side : Direction.Plane.HORIZONTAL) {
                    BlockPos beside = pos.relative(side);
                    if (level().hasChunkAt(beside) && level().getBlockState(beside).getCollisionShape(level(), beside).isEmpty()) {
                        approaches.add(beside);
                    }
                }
                if (approaches.isEmpty()) continue;
                var path = navigation.createPath(approaches, 0);
                if (path == null || !path.canReach() || !navigation.moveTo(path, settings.behavior().raidSpeedMultiplier())) continue;
            }
            target = pos.immutable();
            entityData.set(GAIT, Gait.REST.ordinal());
            return true;
        }
        return false;
    }

    private boolean canReachFruit(BlockPos pos) {
        return onGround() && pos.distToCenterSqr(getEyePosition()) <= 2.25
                && level().clip(new ClipContext(getEyePosition(), Vec3.atCenterOf(pos), ClipContext.Block.COLLIDER,
                        ClipContext.Fluid.NONE, this)).getBlockPos().equals(pos);
    }

    private void wander() {
        var b = settings.behavior();
        if (!b.wanderEnabled()) {
            if (gait() != Gait.REST) begin(Action.FREE, 0);
            return;
        }
        if (gait() != Gait.REST) {
            if (!navigation.isDone()) return;
            entityData.set(GAIT, Gait.REST.ordinal());
            nextWander = tickCount + random.nextInt(b.wanderPauseTicks() + 1);
        }
        if (tickCount < nextWander) return;
        nextWander = tickCount + 10;
        Vec3 pos = LandRandomPos.getPos(this, b.wanderRadiusBlocks(), 4);
        if (pos == null || pos.distanceToSqr(position()) < 1) return;

        // A casual run must not enter the flee action, which can trigger digging.
        Gait pace = random.nextDouble() < b.wanderRunChance() ? Gait.RUN
                : random.nextBoolean() ? Gait.WADDLE : Gait.WALK;
        double speed = switch (pace) {
            case WADDLE -> b.waddleSpeedMultiplier();
            case RUN -> b.runSpeedMultiplier();
            default -> b.walkSpeedMultiplier();
        };
        if (navigation.moveTo(pos.x, pos.y, pos.z, speed)) entityData.set(GAIT, pace.ordinal());
    }

    // Farmland's top is one pixel below the next block boundary.
    private boolean above(BlockPos soil) {
        return onGround() && BlockPos.containing(getX(), getY() - 0.1, getZ()).equals(soil);
    }

    private void land() {
        if (level().getBlockState(target).is(Aerwiar.TOTATO_VINE.get())) {
            // Another Thwap may have picked the lower section during our jump.
            BlockPos fruit = TotatoVineBlock.firstRipeSection(level(), target);
            if (settings.behavior().stealTotatoesEnabled() && fruit != null && canReachFruit(target)
                    && TotatoVineBlock.pick((ServerLevel) level(), fruit, this)) {
                if (settings.attacks().totatoThrow().enabled()) hasTotato = true;
                else meal = new ItemStack(Aerwiar.TOTATO.get());
            }
            return;
        }
        if (!above(target) || !level().getBlockState(target).is(Blocks.FARMLAND)) return;
        BlockPos top = target.above();
        var crop = level().getBlockState(top);
        if (crop.is(BlockTags.CROPS) && !crop.hasBlockEntity()) {
            var drops = Block.getDrops(crop, (ServerLevel) level(), top, null, this, ItemStack.EMPTY);
            if (!level().destroyBlock(top, false, this)) return;
            // Prefer produce over seeds, but also eat immature crops.
            drops.stream().filter(stack -> !stack.isEmpty())
                    .max(Comparator.comparing(stack -> stack.has(DataComponents.FOOD)))
                    .ifPresent(stack -> meal = stack.split(1));
            for (var stack : drops) {
                Block.popResource(level(), top, stack);
            }
        }
        level().setBlockAndUpdate(target, Blocks.DIRT.defaultBlockState());
        playSound(SoundEvents.ROOTED_DIRT_BREAK, 0.7F, 1);
    }

    private void flee(Player player) {
        var b = settings.behavior();
        if (action() != Action.RUN) {
            reset();
            begin(Action.RUN, 0);
        }
        if (b.burrowEnabled() && age() >= b.runBeforeDigTicks() && onGround() && canDig(blockPosition())) {
            target = blockPosition();
            setPos(Vec3.atBottomCenterOf(target));
            begin(Action.BURROW, settings.animations().burrowTicks());
            return;
        }
        if (tickCount < nextSearch) return;
        nextSearch = tickCount + 12;
        if (b.burrowEnabled()) {
            for (BlockPos pos : BlockPos.withinManhattan(blockPosition(), 7, 2, 7)) {
                if (pos.distSqr(blockPosition()) < 9 || !level().hasChunkAt(pos)) continue;
                if (player != null && pos.distToCenterSqr(player.position()) <= distanceToSqr(player) + 4) continue;
                if (canDig(pos) && navigation.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5,
                        b.runSpeedMultiplier())) return;
            }
        }
        Vec3 away = player == null ? DefaultRandomPos.getPos(this, 8, 4)
                : DefaultRandomPos.getPosAway(this, 12, 5, player.position());
        if (away != null) navigation.moveTo(away.x, away.y, away.z, b.runSpeedMultiplier());
    }

    private boolean canDig(BlockPos pos) {
        return level().getBlockState(pos.below()).is(Blocks.GRASS_BLOCK) && level().isEmptyBlock(pos)
                && EventHooks.canEntityGrief(level(), this);
    }

    private void hide(Player player) {
        var b = settings.behavior();
        var marker = Aerwiar.THWAP_BURROW_GRASS.get();
        if (!b.burrowEnabled() || !blockPosition().equals(target) || !level().getBlockState(target.below()).is(Blocks.GRASS_BLOCK)
                || (underground() && !level().getBlockState(target).is(marker))) {
            reset();
            return;
        }
        if (action() == Action.PEEK) {
            double range = b.lookRadiusBlocks();
            level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(range),
                    e -> e != this && e.isAlive() && !e.isSpectator() && distanceToSqr(e) <= range * range && hasLineOfSight(e))
                    .stream().min(Comparator.comparingDouble(this::distanceToSqr))
                    .ifPresent(e -> {
                        // Turn in the hole so the head can follow a player approaching from behind.
                        lookAt(e, 15, 20);
                        getLookControl().setLookAt(e, 25, 20);
                    });
        }
        if (age() < duration()) return;
        switch (action()) {
            case BURROW -> {
                if (canDig(target) && level().setBlockAndUpdate(target, marker.defaultBlockState())) {
                    begin(Action.HIDDEN, b.hideTicks());
                } else reset();
            }
            case HIDDEN -> {
                if (b.peekEnabled()) begin(Action.PEEK, b.peekTicks());
                else if (player == null) begin(Action.EMERGE, settings.animations().burrowTicks());
            }
            case PEEK -> begin(Action.DOWN, 8);
            case DOWN -> {
                if (player != null) begin(Action.HIDDEN, b.hideTicks());
                else begin(Action.EMERGE, settings.animations().burrowTicks());
            }
            case EMERGE -> reset();
            default -> {}
        }
    }
}
