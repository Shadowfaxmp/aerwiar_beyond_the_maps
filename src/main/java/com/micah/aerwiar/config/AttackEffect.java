package com.micah.aerwiar.config;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;

import static com.micah.aerwiar.config.MobSettings.range;

public record AttackEffect(boolean enabled, String id, int durationTicks, int amplifier, float chance) {
    public void validate(String path) {
        ResourceLocation key = ResourceLocation.tryParse(id);
        if (key == null || !BuiltInRegistries.MOB_EFFECT.containsKey(key)) {
            throw new IllegalArgumentException(path + ".id is not a registered effect: " + id);
        }
        range(path + ".duration_ticks", durationTicks, 1, 1_000_000);
        range(path + ".amplifier", amplifier, 0, 255);
        range(path + ".chance", chance, 0, 1);
    }

    public void apply(LivingEntity attacker, LivingEntity target) {
        if (!enabled) return;
        int ticks = DifficultyConfig.current().effectTicks(durationTicks);
        if (ticks > 0 && attacker.getRandom().nextFloat() < chance) {
            var effect = BuiltInRegistries.MOB_EFFECT.getHolder(ResourceLocation.parse(id)).orElseThrow();
            target.addEffect(new MobEffectInstance(effect, ticks, amplifier), attacker);
        }
    }
}
