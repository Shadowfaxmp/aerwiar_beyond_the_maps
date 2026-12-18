package com.micah.aerwiar.entity.fang;

import com.micah.aerwiar.entity.ModEntities;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

public final class FangSpear extends FangProjectile {
    public FangSpear(EntityType<? extends FangSpear> type, Level level) {
        super(type, level);
    }

    public FangSpear(AbstractFang owner, double damage) {
        super(ModEntities.FANG_SPEAR.get(), owner, new ItemStack(Items.TRIDENT), damage);
    }

    @Override protected ItemStack getDefaultPickupItem() { return new ItemStack(Items.TRIDENT); }
    @Override protected SoundEvent getDefaultHitGroundSoundEvent() { return SoundEvents.TRIDENT_HIT_GROUND; }

    @Override protected DamageSource impactDamage() { return damageSources().trident(this, getOwner()); }
    @Override protected SoundEvent impactSound() { return SoundEvents.TRIDENT_HIT; }
}
