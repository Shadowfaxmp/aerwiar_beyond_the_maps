package com.micah.aerwiar.entity.fang;

import com.micah.aerwiar.entity.ModEntities;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;

public final class FangSpear extends AbstractArrow {
    public FangSpear(EntityType<? extends FangSpear> type, Level level) {
        super(type, level);
    }

    FangSpear(FangSquadronLeader owner, double damage) {
        super(ModEntities.FANG_SPEAR.get(), owner, owner.level(), new ItemStack(Items.TRIDENT), null);
        setBaseDamage(damage);
    }

    @Override protected ItemStack getDefaultPickupItem() { return new ItemStack(Items.TRIDENT); }
    @Override protected SoundEvent getDefaultHitGroundSoundEvent() { return SoundEvents.TRIDENT_HIT_GROUND; }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        if (level().isClientSide) return;
        hit.getEntity().hurt(damageSources().trident(this, getOwner()), (float)getBaseDamage());
        playSound(SoundEvents.TRIDENT_HIT);
        discard();
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && tickCount > 100) discard();
    }
}
