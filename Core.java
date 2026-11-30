package dev.boogiex.core;

import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

public final class Core extends JavaPlugin {
    Mythics mythics;
    Ranks ranks;
    Gems gems;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        mythics = new Mythics(this);
        ranks = new Ranks(this);
        gems = new Gems(this);

        MythicListener ml = new MythicListener(this, mythics);
        Bukkit.getPluginManager().registerEvents(ml, this);
        Bukkit.getPluginManager().registerEvents(ranks, this);
        Bukkit.getPluginManager().registerEvents(gems, this);
        ml.start();
        ranks.start();
        gems.start();

        Bukkit.getPluginManager().registerEvents(new LootSpawner(this), this);

        Commands cmds = new Commands(this);
        for (String name : new String[]{"mythic", "gem", "power", "core"}) {
            var c = getCommand(name);
            if (c != null) {
                c.setExecutor(cmds);
                c.setTabCompleter(cmds);
            }
        }
        getLogger().info("Core enabled: " + mythics.ids().size() + " mythics loaded.");
    }

    void reload() {
        reloadConfig();
        ranks.load();
    }
}
