package com.micah.aerwiar.entity.fang.infantry;

import com.micah.aerwiar.entity.fang.AbstractFang;
import com.micah.aerwiar.entity.fang.FangProjectile;

import com.micah.aerwiar.entity.ModEntities;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

public final class FangArrow extends FangProjectile {
    public FangArrow(EntityType<? extends FangArrow> type, Level level) {
        super(type, level);
    }

    FangArrow(AbstractFang owner, double damage) {
        super(ModEntities.FANG_ARROW.get(), owner, new ItemStack(Items.ARROW), damage);
    }

    @Override protected ItemStack getDefaultPickupItem() { return new ItemStack(Items.ARROW); }
    @Override protected SoundEvent getDefaultHitGroundSoundEvent() { return SoundEvents.ARROW_HIT; }

    @Override protected DamageSource impactDamage() { return damageSources().arrow(this, getOwner()); }
    @Override protected SoundEvent impactSound() { return SoundEvents.ARROW_HIT; }
}
