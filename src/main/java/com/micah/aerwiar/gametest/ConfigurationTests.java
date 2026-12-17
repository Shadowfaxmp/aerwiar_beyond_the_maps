package com.micah.aerwiar.gametest;

import com.micah.aerwiar.Aerwiar;
import com.micah.aerwiar.config.Difficulty;
import com.micah.aerwiar.config.MobConfigFile;
import com.micah.aerwiar.entity.toothycow.ToothyCowConfig;
import java.io.IOException;
import java.nio.file.Files;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Aerwiar.MODID)
@PrefixGameTestTemplate(false)
public class ConfigurationTests {
    @GameTest(template = "gametest/pasture")
    public void mobSettings(GameTestHelper h) throws IOException {
        // Exercise the real registry-backed validation without editing the running world's settings.
        var directory = Files.createTempDirectory("aerwiar-config");
        var file = directory.resolve("toothy_cow.json");
        var config = new MobConfigFile<>("toothy_cow", ToothyCowConfig.class);
        try {
            config.reload(file);
            h.assertTrue(Files.readString(file).contains("\"max_health\"") && config.get().equals(config.defaults()),
                    "Missing or incorrect default config");
            Files.writeString(file, """
                    {"attributes":{"max_health":40},"attacks":{"bite":{"enabled":false}},"extra":42}
                    """);
            config.reload(file);
            var valid = config.get();
            String upgraded = Files.readString(file);
            h.assertTrue(valid.attributes().maxHealth() == 40 && !valid.attacks().bite().enabled()
                    && upgraded.contains("\"extra\"") && upgraded.contains("\"windup_ticks\""), "Lost values during upgrade");

            for (String invalid : new String[]{"{\"contact_ticks\":14}", "{\"contact_ticks\":1.5}",
                    "{\"enabled\":\"false\"}", "{\"effect\":{\"id\":\"aerwiar:missing_effect\"}}"}) {
                String input = "{\"attacks\":{\"bite\":" + invalid + "}}";
                Files.writeString(file, input);
                try {
                    config.reload(file);
                    h.fail("Accepted invalid config " + input);
                } catch (IllegalArgumentException expected) {
                    h.assertTrue(expected.getMessage().contains("attacks.bite."), "Missing field path");
                }
                h.assertTrue(config.get() == valid && Files.readString(file).equals(input),
                        "Replaced last valid settings or invalid file");
            }

            h.assertTrue(Difficulty.NORMAL.cooldownTicks(36) == 36 && Difficulty.EASY.spawnWeight(2) == 1
                    && Difficulty.HARD.spawnWeight(2) == 3 && Difficulty.HARD.aggressionChance(0.9) == 1
                    && Difficulty.HARD.cooldownTicks(160) == 128 && Difficulty.EASY.effectTicks(60) == 45,
                    "Incorrect preset scaling");
            h.succeed();
        } finally {
            Files.deleteIfExists(file);
            Files.deleteIfExists(directory);
        }
    }
}
