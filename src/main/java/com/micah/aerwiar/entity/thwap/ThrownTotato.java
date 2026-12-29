package com.micah.aerwiar.entity.thwap;

import com.micah.aerwiar.Aerwiar;
import com.micah.aerwiar.entity.ModEntities;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

public final class ThrownTotato extends ThrowableItemProjectile {
    private float damage;

    public ThrownTotato(EntityType<? extends ThrownTotato> type, Level level) {
        super(type, level);
    }

    ThrownTotato(GardenThwap owner, Player player, float damage, float speed) {
        super(ModEntities.THROWN_TOTATO.get(), owner, owner.level());
        this.damage = damage;
        var aim = player.getBoundingBox().getCenter().subtract(position());
        double flightTicks = aim.length() / speed;
        shoot(aim.x, aim.y + 0.5 * getDefaultGravity() * flightTicks * flightTicks, aim.z, speed, 0);
    }

    @Override protected Item getDefaultItem() {
        return Aerwiar.TOTATO.get();
    }

    @Override protected boolean canHitEntity(Entity entity) {
        return !(entity instanceof GardenThwap) && super.canHitEntity(entity);
    }

    @Override protected void onHitEntity(EntityHitResult hit) {
        if (!level().isClientSide && hit.getEntity() instanceof Player player && !player.isCreative() && !player.isSpectator()) {
            player.hurt(damageSources().thrown(this, getOwner()), damage);
        }
    }

    @Override protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (level() instanceof ServerLevel server) {
            server.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, getItem()), getX(), getY(), getZ(),
                    10, 0.1, 0.1, 0.1, 0.06);
            playSound(SoundEvents.SLIME_SQUISH_SMALL);
            discard();
        }
    }
}
