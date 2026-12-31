package com.micah.aerwiar;

import com.micah.aerwiar.config.MobConfigs;
import com.micah.aerwiar.entity.ModEntities;
import com.micah.aerwiar.entity.thwap.BurrowBlock;
import com.micah.aerwiar.entity.thwap.ThwapBundleItem;
import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.food.Foods;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

// The value here should match an entry in the META-INF/neoforge.mods.toml file
@Mod(Aerwiar.MODID)
public class Aerwiar {
    // Define mod id in a common place for everything to reference
    public static final String MODID = "aerwiar";
    // Directly reference a slf4j logger
    public static final Logger LOGGER = LogUtils.getLogger();
    // Create a Deferred Register to hold Blocks which will all be registered under the "aerwiar" namespace
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MODID);
    // Create a Deferred Register to hold Items which will all be registered under the "aerwiar" namespace
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);
    public static final DeferredBlock<TotatoVineBlock> TOTATO_VINE = BLOCKS.register("totato_vine",
            () -> new TotatoVineBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BARS).randomTicks()));
    public static final DeferredItem<TotatoItem> TOTATO = ITEMS.register("totato", TotatoItem::new);
    public static final DeferredBlock<MaggotloafBlock> MAGGOTLOAF_BLOCK =
            BLOCKS.register("maggotloaf", MaggotloafBlock::new);
    public static final DeferredItem<BlockItem> MAGGOTLOAF =
            ITEMS.register("maggotloaf", () -> new MaggotloafItem(MAGGOTLOAF_BLOCK.get()));
    public static final DeferredItem<Item> BURLAP_SACK =
            ITEMS.registerSimpleItem("burlap_sack", new Item.Properties().stacksTo(1));
    // Keep the original filled item ID so previously captured Thwaps can be released.
    public static final DeferredItem<ThwapBundleItem> THWAP_BUNDLE =
            ITEMS.register("thwap_bundle", ThwapBundleItem::new);
    // Create a Deferred Register to hold CreativeModeTabs which will all be registered under the "aerwiar" namespace
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    public static final DeferredBlock<BurrowBlock> THWAP_BURROW_GRASS =
            BLOCKS.register("thwap_burrow_grass", BurrowBlock::new);
    public static final DeferredBlock<CarpetBlock> THWAP_HOLE =
            BLOCKS.register("thwap_hole", () -> new CarpetBlock(
                    BlockBehaviour.Properties.of().noCollission().noOcclusion().noLootTable().sound(SoundType.GRASS)));

    // Creates a new Block with the id "aerwiar:example_block", combining the namespace and path
    public static final DeferredBlock<Block> EXAMPLE_BLOCK = BLOCKS.registerSimpleBlock("example_block", BlockBehaviour.Properties.of().mapColor(MapColor.STONE));
    // Creates a new BlockItem with the id "aerwiar:example_block", combining the namespace and path
    public static final DeferredItem<BlockItem> EXAMPLE_BLOCK_ITEM = ITEMS.registerSimpleBlockItem("example_block", EXAMPLE_BLOCK);

    public static final DeferredItem<Item> ARMADILLER_MEAT = ITEMS.registerSimpleItem("armadiller_meat",
            new Item.Properties().food(new net.minecraft.world.food.FoodProperties.Builder()
                    .nutrition(10).saturationModifier(0.8F).build()));

    public static final DeferredItem<Item> PONKFIN = ITEMS.registerSimpleItem("ponkfin",
            new Item.Properties().food(Foods.PUFFERFISH));

    // Creates a new food item with the id "aerwiar:example_id", nutrition 1 and saturation 2
    public static final DeferredItem<Item> EXAMPLE_ITEM = ITEMS.registerSimpleItem("example_item", new Item.Properties().food(new FoodProperties.Builder()
            .alwaysEdible().nutrition(1).saturationModifier(2f).build()));

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> AERWIAR_TAB = CREATIVE_MODE_TABS.register("aerwiar_tab", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.aerwiar"))
            .withTabsBefore(CreativeModeTabs.COMBAT)
            .icon(() -> ModEntities.TOOTHY_COW_EGG.get().getDefaultInstance())
            .displayItems((parameters, output) -> {
                output.accept(ModEntities.TOOTHY_COW_EGG.get());
                output.accept(ModEntities.GARGON_ROCKROACH_EGG.get());
                output.accept(ModEntities.PONKFIN_EGG.get());
                output.accept(ModEntities.ARMADILLER_EGG.get());
                output.accept(ModEntities.WAXTER_EGG.get());
                output.accept(PONKFIN.get());
                output.accept(ARMADILLER_MEAT.get());
                output.accept(ModEntities.CHORKNEY_EGG.get());
                output.accept(ModEntities.GARDEN_THWAP_EGG.get());
                output.accept(BURLAP_SACK.get());
                output.accept(MAGGOTLOAF.get());
                output.accept(TOTATO.get());
                output.accept(ModEntities.FANG_EGG.get());
                output.accept(ModEntities.FANG_SQUADRON_LEADER_EGG.get());
            }).build());

    // The constructor for the mod class is the first code that is run when your mod is loaded.
    // FML will recognize some parameter types like IEventBus or ModContainer and pass them in automatically.
    public Aerwiar(IEventBus modEventBus, ModContainer modContainer) {
        // Register the Deferred Register to the mod event bus so blocks get registered
        BLOCKS.register(modEventBus);
        // Register the Deferred Register to the mod event bus so items get registered
        ITEMS.register(modEventBus);
        ModEntities.register(modEventBus);
        // Register the Deferred Register to the mod event bus so tabs get registered
        CREATIVE_MODE_TABS.register(modEventBus);

        modEventBus.addListener(this::addCreative);
        MobConfigs.init(modEventBus, modContainer);
    }

    // Add the example block item to the building blocks tab
    private void addCreative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
            event.accept(ModEntities.TOOTHY_COW_EGG);
            event.accept(ModEntities.GARGON_ROCKROACH_EGG);
            event.accept(ModEntities.PONKFIN_EGG);
            event.accept(ModEntities.ARMADILLER_EGG);
            event.accept(ModEntities.WAXTER_EGG);
            event.accept(ModEntities.CHORKNEY_EGG);
            event.accept(ModEntities.GARDEN_THWAP_EGG);
            event.accept(ModEntities.FANG_EGG);
            event.accept(ModEntities.FANG_SQUADRON_LEADER_EGG);
        }
        if (event.getTabKey() == CreativeModeTabs.FOOD_AND_DRINKS) event.accept(PONKFIN);
        if (event.getTabKey() == CreativeModeTabs.FOOD_AND_DRINKS) event.accept(TOTATO);
        if (event.getTabKey() == CreativeModeTabs.FOOD_AND_DRINKS) event.accept(ARMADILLER_MEAT);
        if (event.getTabKey() == CreativeModeTabs.BUILDING_BLOCKS) {
            event.accept(EXAMPLE_BLOCK_ITEM);
        }
    }
}
