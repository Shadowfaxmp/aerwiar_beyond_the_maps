package com.micah.aerwiar.config;

import com.micah.aerwiar.entity.fang.infantry.FangInfantryConfig;
import com.micah.aerwiar.entity.fang.squadronleader.FangConfig;
import com.micah.aerwiar.Aerwiar;
import com.micah.aerwiar.entity.rockroach.RockroachConfig;
import com.micah.aerwiar.entity.chorkney.ChorkneyConfig;
import com.micah.aerwiar.entity.ponkfin.PonkfinConfig;
import com.micah.aerwiar.entity.armadiller.ArmadillerConfig;
import com.micah.aerwiar.entity.waxter.WaxterConfig;
import com.micah.aerwiar.entity.thwap.ThwapConfig;
import com.micah.aerwiar.entity.toothycow.ToothyCowConfig;
import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

public final class MobConfigs {
    private static final Map<String, MobConfigFile<?>> FILES = new LinkedHashMap<>();
    public static final MobConfigFile<ToothyCowConfig> TOOTHY_COW =
            register("toothy_cow", ToothyCowConfig.class);
    public static final MobConfigFile<ChorkneyConfig> CHORKNEY =
            register("chorkney", ChorkneyConfig.class);
    public static final MobConfigFile<PonkfinConfig> PONKFIN = register("ponkfin", PonkfinConfig.class);
    public static final MobConfigFile<ArmadillerConfig> ARMADILLER = register("skreean_armadiller", ArmadillerConfig.class);
    public static final MobConfigFile<WaxterConfig> WAXTER = register("waxter", WaxterConfig.class);
    public static final MobConfigFile<ThwapConfig> GARDEN_THWAP =
            register("garden_thwap", ThwapConfig.class);
    public static final MobConfigFile<RockroachConfig> GARGON_ROCKROACH =
            register("gargon_rockroach", RockroachConfig.class);

    public static final MobConfigFile<FangInfantryConfig> FANG = register("fang", FangInfantryConfig.class);
    public static final MobConfigFile<FangConfig> FANG_SQUADRON_LEADER =
            register("fang_squadron_leader", FangConfig.class);

    private static <T extends MobSettings> MobConfigFile<T> register(String id, Class<T> type) {
        var file = new MobConfigFile<>(id, type);
        if (FILES.putIfAbsent(id, file) != null) throw new IllegalStateException("Duplicate mob config " + id);
        return file;
    }

    @Nullable
    static MobSettings.SpawnGroup spawnGroup(String id, Holder<Biome> biome) {
        var file = FILES.get(id);
        return file == null ? null : file.get().spawnGroup(biome);
    }

    public static void init(IEventBus bus, ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, DifficultyConfig.SPEC);
        ConfiguredSpawns.register(bus);
        bus.addListener(MobConfigs::onLoad);
        bus.addListener(MobConfigs::onReload);
        NeoForge.EVENT_BUS.addListener(MobConfigs::commands);
    }

    // SERVER configs load before NeoForge applies biome modifiers, even on an integrated server.
    private static void onLoad(ModConfigEvent.Loading event) {
        if (event.getConfig().getSpec() != DifficultyConfig.SPEC || ServerLifecycleHooks.getCurrentServer() == null) return;
        DifficultyConfig.refresh();
        loadAll(Aerwiar.LOGGER::error);
    }

    private static void onReload(ModConfigEvent.Reloading event) {
        if (event.getConfig().getSpec() == DifficultyConfig.SPEC && ServerLifecycleHooks.getCurrentServer() != null) {
            DifficultyConfig.refresh();
        }
    }

    private static int loadAll(Consumer<String> report) {
        Path directory = FMLPaths.CONFIGDIR.get().resolve(Aerwiar.MODID).resolve("mobs");
        int loaded = 0;
        for (var entry : FILES.entrySet()) {
            Path file = directory.resolve(entry.getKey() + ".json");
            try {
                entry.getValue().reload(file);
                loaded++;
            } catch (IOException | RuntimeException e) {
                report.accept("Cannot load " + file + " (" + e.getMessage() + "). Keeping previous settings or defaults.");
            }
        }
        return loaded;
    }

    private static void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal(Aerwiar.MODID).requires(source -> source.hasPermission(2))
                .then(Commands.literal("reload").executes(context -> {
                    var source = context.getSource();
                    int loaded = loadAll(message -> {
                        Aerwiar.LOGGER.error(message);
                        source.sendFailure(Component.literal(message));
                    });
                    source.sendSuccess(() -> Component.literal("Loaded " + loaded + "/" + FILES.size()
                            + " mob configs. Reopen the world for biome spawn list changes."), true);
                    return loaded;
                })));
    }

    private MobConfigs() {}
}
