package com.micah.aerwiar.entity.fang;

import com.micah.aerwiar.config.Difficulty;
import com.micah.aerwiar.config.MobAttributes;
import com.micah.aerwiar.config.MobSettings;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.UUID;

public abstract class AbstractFang extends Monster {
    public record Maggotloaf(boolean eatEnabled, double searchRadiusBlocks, double pickupRangeBlocks,
                             boolean approachCarriers, boolean surroundHolders, boolean attackEaters,
                             double noticeRadiusBlocks, double circleRadiusBlocks, double speedMultiplier) {
        public void validate() {
            String path = "behavior.maggotloaf.";
            MobSettings.range(path + "search_radius_blocks", searchRadiusBlocks, 1, 32);
            MobSettings.range(path + "pickup_range_blocks", pickupRangeBlocks, 0.5, searchRadiusBlocks);
            MobSettings.range(path + "notice_radius_blocks", noticeRadiusBlocks, 2, 64);
            MobSettings.range(path + "circle_radius_blocks", circleRadiusBlocks, 1, noticeRadiusBlocks);
            MobSettings.range(path + "speed_multiplier", speedMultiplier, 0.1, 4);
        }
    }

    protected abstract Maggotloaf loafSettings();
    final FangLoafGoal loafGoal = new FangLoafGoal(this);
    final FangCampGoal campGoal = new FangCampGoal(this);

    protected final boolean pursuingLoaf() { return loafGoal.isRunning(); }

    public record Alert(boolean enabled, double radiusBlocks) {
        public void validate() {
            MobSettings.range("behavior.alert.radius_blocks", radiusBlocks, 0, 128);
        }
    }

    public record Night(boolean campfireEnabled, boolean slabSeatingEnabled, boolean cookingEnabled,
                        int searchRadiusBlocks, boolean weaknessEnabled,
                        double healthMultiplier, double speedMultiplier, double armorMultiplier) {
        public void validate() {
            MobSettings.range("behavior.night.search_radius_blocks", searchRadiusBlocks, 3, 16);
            MobSettings.range("behavior.night.health_multiplier", healthMultiplier, 0.1, 1);
            MobSettings.range("behavior.night.speed_multiplier", speedMultiplier, 0.1, 1);
            MobSettings.range("behavior.night.armor_multiplier", armorMultiplier, 0, 1);
        }
    }

    private static final EntityDataAccessor<Long> SEATED_AT =
            SynchedEntityData.defineId(AbstractFang.class, EntityDataSerializers.LONG);
    protected static final int SIT_TICKS = 24;
    Night night;
    protected AbstractFang campHost() { return this; }
    public final BlockPos campfirePosition() { return campGoal.firePosition(); }
    private boolean nighttime;
    private int unseenTicks;
    @Nullable private UUID pendingPlayer;

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        UUID id = pendingPlayer;
        if (getTarget() instanceof Player player && !player.isDeadOrDying()) id = player.getUUID();
        if (id != null) {
            tag.putUUID("FangTarget", id);
            tag.putInt("FangUnseenTicks", unseenTicks);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        pendingPlayer = tag.hasUUID("FangTarget") ? tag.getUUID("FangTarget") : null;
        unseenTicks = tag.getInt("FangUnseenTicks");
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SEATED_AT, -1L);
    }

    protected final boolean isColdNight() {
        long time = level().getDayTime() % 24000;
        return level().dimensionType().hasSkyLight() && time >= 13000 && time < 23000;
    }

    protected final boolean nightChanged() { return nighttime != isColdNight(); }

    protected final void applyAttributes(MobAttributes base, Night settings, Difficulty difficulty) {
        night = settings;
        nighttime = isColdNight();
        if (nighttime && night.weaknessEnabled()) {
            base = new MobAttributes(base.maxHealth() * night.healthMultiplier(), base.armor() * night.armorMultiplier(),
                    base.movementSpeed() * night.speedMultiplier(), base.knockbackResistance(), base.followRangeBlocks());
        }
        base.apply(this, difficulty);
    }

    protected boolean canCamp() { return getTarget() == null && !isInWater() && !isPassenger() && !isOnFire(); }
    protected final boolean camping() { return nighttime && night.campfireEnabled() && canCamp(); }
    final void seatedAt(long time) { entityData.set(SEATED_AT, time); }
    public final boolean isSeated() { return entityData.get(SEATED_AT) >= 0; }

    protected final long seatTime() { return entityData.get(SEATED_AT); }
    protected boolean eatsSeated() { return false; }

    protected AbstractFang(EntityType<? extends AbstractFang> type, Level level) {
        super(type, level);
        if (!level.isClientSide) {
            goalSelector.addGoal(1, loafGoal);
            goalSelector.addGoal(2, campGoal);
        }
    }

    protected abstract Alert alertSettings();

    public final boolean isInDeepWater() {
        if (!isInWater()) return false;
        BlockPos feet = blockPosition();
        // A floating fang can have less than one block of water above its feet.
        return level().isWaterAt(feet)
                && (level().isWaterAt(feet.below()) || level().isWaterAt(feet.above()));
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        return !(target instanceof AbstractFang) && super.canAttack(target);
    }

    @Override
    public void setTarget(@Nullable LivingEntity target) {
        if (target instanceof AbstractFang || target == getTarget()) return;
        assignTarget(target);
        if (level().isClientSide || target == null || getTarget() != target || !canAttack(target)) return;
        Alert alert = alertSettings();
        double radius = alert.radiusBlocks();
        if (!alert.enabled() || radius == 0) return;

        for (AbstractFang ally : level().getEntitiesOfClass(AbstractFang.class, getBoundingBox().inflate(radius),
                other -> other != this && other.isAlive() && other.distanceToSqr(this) <= radius * radius)) {
            if (ally.getTarget() != target && ally.canAttack(target) && ally.inRange(target)) {
                // Bypass the broadcasting override so assistance never cascades.
                ally.assignTarget(target);
            }
        }
    }

    protected final void assignTarget(@Nullable LivingEntity target) {
        LivingEntity previous = getTarget();
        super.setTarget(target);
        if (getTarget() == previous) return;
        // A running retaliation goal can drop a disconnected player before the world saves.
        if (getTarget() == null && previous instanceof Player player && player.isRemoved()
                && !player.isDeadOrDying() && player.getRemovalReason() != RemovalReason.CHANGED_DIMENSION) {
            pendingPlayer = player.getUUID();
        } else {
            pendingPlayer = null;
            unseenTicks = 0;
        }
    }

    private boolean inRange(LivingEntity target) {
        double range = getAttributeValue(Attributes.FOLLOW_RANGE);
        return distanceToSqr(target) <= range * range;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        // Players can join after the chunk loads. Resume without sending a new squad alert.
        if (pendingPlayer != null && ((ServerLevel) level()).getEntity(pendingPlayer) instanceof Player player) {
            pendingPlayer = null;
            if (canAttack(player) && inRange(player)) super.setTarget(player);
        }
        // Assisted targets can be acquired without a running vanilla target goal.
        LivingEntity target = getTarget();
        if (target == null) return;
        if (!canAttack(target) || !inRange(target) || target.level() != level()) {
            setTarget(null);
        } else if (getSensing().hasLineOfSight(target)) {
            unseenTicks = 0;
        } else if (++unseenTicks > 60) {
            setTarget(null);
        }
    }
}
