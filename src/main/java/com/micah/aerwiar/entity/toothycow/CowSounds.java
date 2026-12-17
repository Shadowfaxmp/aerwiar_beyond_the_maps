package com.micah.aerwiar.entity.toothycow;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

/** Vanilla sound palette. Replace these bindings as recordings become available. */
final class CowSounds {
    static final SoundEvent AMBIENT = SoundEvents.COW_AMBIENT;
    static final SoundEvent WARNING = SoundEvents.RAVAGER_AMBIENT;
    static final SoundEvent WINDUP = SoundEvents.GOAT_PREPARE_RAM;
    static final SoundEvent IMPACT = SoundEvents.GOAT_RAM_IMPACT;
    static final SoundEvent BITE = SoundEvents.FOX_BITE;
    static final SoundEvent HURT = SoundEvents.COW_HURT;
    static final SoundEvent DEATH = SoundEvents.COW_DEATH;
    static final SoundEvent STEP = SoundEvents.COW_STEP;

    private CowSounds() {}
}
