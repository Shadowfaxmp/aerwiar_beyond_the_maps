package com.micah.aerwiar.entity.fang;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;

public abstract class FangProjectile extends AbstractArrow {
    protected FangProjectile(EntityType<? extends FangProjectile> type, Level level) {
        super(type, level);
    }

    protected FangProjectile(EntityType<? extends FangProjectile> type, AbstractFang owner, ItemStack item, double damage) {
        super(type, owner, owner.level(), item, null);
        setBaseDamage(damage);
    }

    protected abstract DamageSource impactDamage();
    protected abstract SoundEvent impactSound();

    @Override
    protected boolean canHitEntity(Entity entity) {
        return !(entity instanceof AbstractFang) && super.canHitEntity(entity);
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        if (level().isClientSide) return;
        hit.getEntity().hurt(impactDamage(), (float)getBaseDamage());
        playSound(impactSound());
        discard();
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && tickCount > 100) discard();
    }
}
