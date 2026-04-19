package com.gmail.picono435.foodcooldown;

import com.mojang.logging.LogUtils;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Mod(FoodCooldown.MODID)
public class FoodCooldown {

    public static final String MODID = "foodcooldown";
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Map<String, Integer> cooldowns = new HashMap<>();

    public FoodCooldown(IEventBus modEventBus) {
        loadConfig();
        NeoForge.EVENT_BUS.register(this);
        LOGGER.info("[FoodCooldown] Mod initialized with {} cooldown entries.", cooldowns.size());
    }

    private void loadConfig() {
        Path configFile = FMLPaths.CONFIGDIR.get().resolve("foodcooldown.conf");

        if (!Files.exists(configFile)) {
            createDefaultConfig(configFile);
        }

        try {
            List<String> lines = Files.readAllLines(configFile);
            boolean inCooldowns = false;
            for (String raw : lines) {
                String line = raw.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;
                if (line.toLowerCase().replace(" ", "").startsWith("cooldowns{")) {
                    inCooldowns = true;
                    continue;
                }
                if (line.equals("}")) { inCooldowns = false; continue; }
                if (!inCooldowns) continue;

                int eq = line.lastIndexOf('=');
                if (eq < 0) continue;
                String key = line.substring(0, eq).trim().replace("\"", "");
                String val = line.substring(eq + 1).trim();
                try {
                    cooldowns.put(key, Integer.parseInt(val));
                } catch (NumberFormatException e) {
                    LOGGER.warn("[FoodCooldown] Invalid value for '{}': {}", key, val);
                }
            }
        } catch (IOException e) {
            LOGGER.error("[FoodCooldown] Failed to read config: {}", e.getMessage());
        }
    }

    private void createDefaultConfig(Path path) {
        String content = """
                cooldowns {
                    # Format: "modid:item_name"=seconds
                    # Example:
                    "minecraft:golden_apple"=30
                }
                """;
        try {
            Files.createDirectories(path.getParent());
            Files.writeString(path, content);
            LOGGER.info("[FoodCooldown] Created default config at: {}", path);
        } catch (IOException e) {
            LOGGER.error("[FoodCooldown] Failed to create config: {}", e.getMessage());
        }
    }

    @SubscribeEvent
    public void onEatItem(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (!event.getItem().has(DataComponents.FOOD)) return;

        String itemKey = BuiltInRegistries.ITEM.getKey(event.getItem().getItem()).toString();
        int cooldown = cooldowns.getOrDefault(itemKey, 0);

        if (cooldown > 0) {
            player.getCooldowns().addCooldown(event.getItem().getItem(), cooldown * 20);
        }
    }
}
