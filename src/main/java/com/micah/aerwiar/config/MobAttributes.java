package com.micah.aerwiar.config;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;

import static com.micah.aerwiar.config.MobSettings.range;

public record MobAttributes(double maxHealth, double armor, double movementSpeed, double knockbackResistance,
                            double followRangeBlocks) {
    public void validate() {
        range("attributes.max_health", maxHealth, 1, 1024);
        range("attributes.armor", armor, 0, 30);
        range("attributes.movement_speed", movementSpeed, 0.01, 1);
        range("attributes.knockback_resistance", knockbackResistance, 0, 1);
        range("attributes.follow_range_blocks", followRangeBlocks, 1, 128);
    }

    // Attribute registration runs before a world or its server settings exist.
    public AttributeSupplier.Builder register(AttributeSupplier.Builder builder) {
        return builder.add(Attributes.MAX_HEALTH, maxHealth).add(Attributes.ARMOR, armor)
                .add(Attributes.MOVEMENT_SPEED, movementSpeed).add(Attributes.FOLLOW_RANGE, followRangeBlocks)
                .add(Attributes.KNOCKBACK_RESISTANCE, knockbackResistance);
    }

    /** Apply absolute bases, preserving modifiers and health fraction across reloads and NBT reads. */
    public void apply(LivingEntity mob, Difficulty difficulty) {
        float oldMax = mob.getMaxHealth();
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(Math.clamp(maxHealth * difficulty.health(), 1, 1024));
        mob.getAttribute(Attributes.ARMOR).setBaseValue(armor);
        mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(movementSpeed * difficulty.movementSpeed());
        mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(knockbackResistance);
        mob.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(followRangeBlocks);
        if (mob.getMaxHealth() != oldMax) mob.setHealth(mob.getHealth() / oldMax * mob.getMaxHealth());
    }
}
