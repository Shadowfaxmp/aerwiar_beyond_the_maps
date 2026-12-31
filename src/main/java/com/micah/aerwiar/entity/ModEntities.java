package com.micah.aerwiar.entity;

import com.micah.aerwiar.entity.fang.infantry.Fang;
import com.micah.aerwiar.entity.fang.squadronleader.FangSquadronLeader;
import com.micah.aerwiar.entity.fang.infantry.FangArrow;
import com.micah.aerwiar.entity.fang.FangSpear;
import com.micah.aerwiar.Aerwiar;
import com.micah.aerwiar.entity.rockroach.GargonRockroach;
import com.micah.aerwiar.entity.chorkney.Chorkney;
import com.micah.aerwiar.entity.ponkfin.Ponkfin;
import com.micah.aerwiar.entity.armadiller.Armadiller;
import com.micah.aerwiar.entity.waxter.Waxter;
import com.micah.aerwiar.entity.thwap.GardenThwap;
import com.micah.aerwiar.entity.thwap.ThrownTotato;
import com.micah.aerwiar.entity.toothycow.ToothyCow;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModEntities {
    private static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, Aerwiar.MODID);
    public static final DeferredHolder<EntityType<?>, EntityType<ToothyCow>> TOOTHY_COW =
            TYPES.register("toothy_cow", id -> EntityType.Builder.of(ToothyCow::new, MobCategory.CREATURE)
                    // 14 px shoulders, 25.5 px skull, eyes just under the brows. Horns extend above the body.
                    .sized(0.95F, 1.6F).eyeHeight(1.35F).clientTrackingRange(10).updateInterval(2)
                    .build(id.toString()));
    public static final DeferredItem<DeferredSpawnEggItem> TOOTHY_COW_EGG =
            Aerwiar.ITEMS.register("toothy_cow_spawn_egg",
                    () -> new DeferredSpawnEggItem(TOOTHY_COW, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));

    public static final DeferredHolder<EntityType<?>, EntityType<Ponkfin>> PONKFIN =
            TYPES.register("ponkfin", id -> EntityType.Builder.of(Ponkfin::new, MobCategory.WATER_AMBIENT)
                    .sized(0.9F, 0.35F).eyeHeight(0.2F).clientTrackingRange(8).build(id.toString()));
    public static final DeferredItem<DeferredSpawnEggItem> PONKFIN_EGG =
            Aerwiar.ITEMS.register("ponkfin_spawn_egg",
                    () -> new DeferredSpawnEggItem(PONKFIN, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));

    public static final DeferredHolder<EntityType<?>, EntityType<Armadiller>> ARMADILLER =
            TYPES.register("skreean_armadiller", id -> EntityType.Builder.of(Armadiller::new, MobCategory.CREATURE)
                    .sized(0.45F, 0.5F).eyeHeight(0.32F).clientTrackingRange(8).build(id.toString()));
    public static final DeferredItem<DeferredSpawnEggItem> ARMADILLER_EGG =
            Aerwiar.ITEMS.register("skreean_armadiller_spawn_egg",
                    () -> new DeferredSpawnEggItem(ARMADILLER, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));

    public static final DeferredHolder<EntityType<?>, EntityType<Waxter>> WAXTER =
            TYPES.register("waxter", id -> EntityType.Builder.of(Waxter::new, MobCategory.CREATURE)
                    .sized(0.45F, 0.65F).eyeHeight(0.38F).clientTrackingRange(8).build(id.toString()));
    public static final DeferredItem<DeferredSpawnEggItem> WAXTER_EGG =
            Aerwiar.ITEMS.register("waxter_spawn_egg",
                    () -> new DeferredSpawnEggItem(WAXTER, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));

    public static final DeferredHolder<EntityType<?>, EntityType<Chorkney>> CHORKNEY =
            TYPES.register("chorkney", id -> EntityType.Builder.of(Chorkney::new, MobCategory.CREATURE)
                    .sized(1.4F, 2.75F).eyeHeight(2.55F)
                    .passengerAttachments(new Vec3(0, 33.1 / 16, -4.0 / 16))
                    .clientTrackingRange(10).updateInterval(2)
                    .build(id.toString()));
    public static final DeferredItem<DeferredSpawnEggItem> CHORKNEY_EGG =
            Aerwiar.ITEMS.register("chorkney_spawn_egg",
                    () -> new DeferredSpawnEggItem(CHORKNEY, 0x294B60, 0xD5DFE5, new Item.Properties()));

    public static final DeferredHolder<EntityType<?>, EntityType<ThrownTotato>> THROWN_TOTATO =
            TYPES.register("thrown_totato", id -> EntityType.Builder.<ThrownTotato>of(ThrownTotato::new, MobCategory.MISC)
                    .sized(0.25F, 0.25F).clientTrackingRange(4).updateInterval(2).noSave().build(id.toString()));

    public static final DeferredHolder<EntityType<?>, EntityType<GardenThwap>> GARDEN_THWAP =
            TYPES.register("garden_thwap", id -> EntityType.Builder.of(GardenThwap::new, MobCategory.CREATURE)
                    .sized(0.52F, 0.8F).eyeHeight(0.62F).clientTrackingRange(10).updateInterval(2)
                    .build(id.toString()));
    public static final DeferredItem<DeferredSpawnEggItem> GARDEN_THWAP_EGG =
            Aerwiar.ITEMS.register("garden_thwap_spawn_egg",
                    () -> new DeferredSpawnEggItem(GARDEN_THWAP, 0x94623B, 0xEBC892, new Item.Properties()));

    public static final DeferredHolder<EntityType<?>, EntityType<GargonRockroach>> GARGON_ROCKROACH =
            TYPES.register("gargon_rockroach", id -> EntityType.Builder.of(GargonRockroach::new, MobCategory.MONSTER)
                    .sized(1.45F, 1.5F).eyeHeight(0.85F).clientTrackingRange(10).updateInterval(2)
                    .build(id.toString()));
    public static final DeferredItem<DeferredSpawnEggItem> GARGON_ROCKROACH_EGG =
            Aerwiar.ITEMS.register("gargon_rockroach_spawn_egg",
                    () -> new DeferredSpawnEggItem(GARGON_ROCKROACH, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));

    public static final DeferredHolder<EntityType<?>, EntityType<Fang>> FANG =
            TYPES.register("fang", id -> EntityType.Builder.of(Fang::new, MobCategory.MONSTER)
                    // Leave clearance for the open door panel and the block above the doorway.
                    .sized(0.6F, 1.95F).eyeHeight(1.75F).clientTrackingRange(10).updateInterval(2)
                    .build(id.toString()));
    public static final DeferredItem<DeferredSpawnEggItem> FANG_EGG =
            Aerwiar.ITEMS.register("fang_spawn_egg",
                    () -> new DeferredSpawnEggItem(FANG, 0x596335, 0x997044, new Item.Properties()));

    public static final DeferredHolder<EntityType<?>, EntityType<FangSquadronLeader>> FANG_SQUADRON_LEADER =
            TYPES.register("fang_squadron_leader", id -> EntityType.Builder.of(FangSquadronLeader::new, MobCategory.MONSTER)
                    .sized(1.2F, 2.85F).eyeHeight(2.55F).clientTrackingRange(10).updateInterval(2)
                    .build(id.toString()));
    public static final DeferredItem<DeferredSpawnEggItem> FANG_SQUADRON_LEADER_EGG =
            Aerwiar.ITEMS.register("fang_squadron_leader_spawn_egg",
                    () -> new DeferredSpawnEggItem(FANG_SQUADRON_LEADER, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));

    public static final DeferredHolder<EntityType<?>, EntityType<FangSpear>> FANG_SPEAR =
            TYPES.register("fang_spear", id -> EntityType.Builder.<FangSpear>of(FangSpear::new, MobCategory.MISC)
                    .sized(0.4F, 0.4F).clientTrackingRange(10).updateInterval(1).build(id.toString()));

    public static final DeferredHolder<EntityType<?>, EntityType<FangArrow>> FANG_ARROW =
            TYPES.register("fang_arrow", id -> EntityType.Builder.<FangArrow>of(FangArrow::new, MobCategory.MISC)
                    .sized(0.4F, 0.4F).clientTrackingRange(10).updateInterval(1).build(id.toString()));

    public static void register(IEventBus bus) {
        TYPES.register(bus);
        bus.addListener(ModEntities::attributes);
        bus.addListener(ModEntities::placements);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(FANG.get(), Fang.createAttributes().build());
        event.put(FANG_SQUADRON_LEADER.get(), FangSquadronLeader.createAttributes().build());
        event.put(TOOTHY_COW.get(), ToothyCow.createAttributes().build());
        event.put(GARGON_ROCKROACH.get(), GargonRockroach.createAttributes().build());
        event.put(PONKFIN.get(), Ponkfin.createAttributes().build());
        event.put(ARMADILLER.get(), Armadiller.createAttributes().build());
        event.put(WAXTER.get(), Waxter.createAttributes().build());
        event.put(CHORKNEY.get(), Chorkney.createAttributes().build());
        event.put(GARDEN_THWAP.get(), GardenThwap.createAttributes().build());
    }

    private static void placements(RegisterSpawnPlacementsEvent event) {
        event.register(TOOTHY_COW.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                ToothyCow::canSpawn, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(PONKFIN.get(), SpawnPlacementTypes.IN_WATER, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Ponkfin::canSpawn, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(ARMADILLER.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Armadiller::canSpawn, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(WAXTER.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Waxter::canSpawn, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(CHORKNEY.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Chorkney::canSpawn, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(GARDEN_THWAP.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                GardenThwap::canSpawn, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(GARGON_ROCKROACH.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                GargonRockroach::canSpawn, RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }

    private ModEntities() {}
}
