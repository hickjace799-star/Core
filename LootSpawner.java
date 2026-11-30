package dev.boogiex.core;

import org.bukkit.NamespacedKey;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.LootGenerateEvent;

import java.io.File;
import java.io.IOException;
import java.util.*;

/** Mythics only come from vanilla structure chests (dungeons, temples, mineshafts, etc). */
final class LootSpawner implements Listener {
    private final Core plugin;
    private final File file;
    private final Map<String, Integer> counts = new HashMap<>();
    private final Random rng = new Random();

    LootSpawner(Core plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "loot-counts.yml");
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file);
        for (String k : y.getKeys(false)) counts.put(k, y.getInt(k));
    }

    private void save() {
        YamlConfiguration y = new YamlConfiguration();
        counts.forEach(y::set);
        try {
            plugin.getDataFolder().mkdirs();
            y.save(file);
        } catch (IOException ex) {
            plugin.getLogger().warning("Could not save loot-counts.yml: " + ex.getMessage());
        }
    }

    @EventHandler
    public void onLoot(LootGenerateEvent e) {
        if (!plugin.getConfig().getBoolean("mythics.loot.enabled", true)) return;
        NamespacedKey k = e.getLootTable().getKey();
        String path = k.getKey();
        if (!path.startsWith("chests/") || path.contains("spawn_bonus")) return;
        if (rng.nextDouble() >= plugin.getConfig().getDouble("mythics.loot.chance", 0.05)) return;

        int copies = plugin.getConfig().getInt("mythics.loot.copies-per-mythic", 1); // 0 = unlimited
        List<String> pool = new ArrayList<>();
        for (Mythics.Def d : plugin.mythics.all()) {
            if (d.admin) continue;
            if (copies <= 0 || counts.getOrDefault(d.id, 0) < copies) pool.add(d.id);
        }
        if (pool.isEmpty()) return;
        String id = pool.get(rng.nextInt(pool.size()));
        counts.merge(id, 1, Integer::sum);
        save();
        e.getLoot().add(plugin.mythics.make(id));
    }
}
