package dev.boogiex.core;

import io.papermc.paper.chat.ChatRenderer;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.persistence.PersistentDataType;

import java.util.*;

/** Strength-SMP style power + ranks. Kill players to gain power, rank up for passive buffs, chat and tab prefix. */
final class Ranks implements Listener {
    record Rank(String name, String color, int power, List<String> effects) {}

    private final Core plugin;
    private final NamespacedKey powerKey;
    private final List<Rank> ranks = new ArrayList<>();
    private final Map<String, Long> farm = new HashMap<>();

    Ranks(Core plugin) {
        this.plugin = plugin;
        this.powerKey = new NamespacedKey(plugin, "power");
        load();
    }

    void load() {
        ranks.clear();
        for (Map<?, ?> m : plugin.getConfig().getMapList("ranks")) {
            String name = String.valueOf(m.get("name"));
            String color = m.get("color") == null ? "&7" : String.valueOf(m.get("color"));
            int pw = m.get("power") instanceof Number n ? n.intValue() : 0;
            List<String> fx = new ArrayList<>();
            if (m.get("effects") instanceof List<?> l) for (Object o : l) fx.add(String.valueOf(o));
            ranks.add(new Rank(name, color, pw, fx));
        }
        if (ranks.isEmpty()) ranks.add(new Rank("Rookie", "&7", 0, List.of()));
        ranks.sort(Comparator.comparingInt(Rank::power));
    }

    void start() {
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (Player p : Bukkit.getOnlinePlayers()) {
                for (String s : rankOf(getPower(p)).effects()) {
                    String[] kv = s.split(":");
                    if (kv.length < 2) continue;
                    Util.effect(p, kv[0], Integer.parseInt(kv[1]), 100);
                }
            }
        }, 40L, 40L);
    }

    int getPower(Player p) {
        return p.getPersistentDataContainer().getOrDefault(powerKey, PersistentDataType.INTEGER, 0);
    }

    void setPower(Player p, int v) {
        p.getPersistentDataContainer().set(powerKey, PersistentDataType.INTEGER, Math.max(0, v));
        refresh(p);
    }

    Rank rankOf(int power) {
        Rank cur = ranks.get(0);
        for (Rank r : ranks) if (power >= r.power()) cur = r;
        return cur;
    }

    Rank nextRank(int power) {
        for (Rank r : ranks) if (r.power() > power) return r;
        return null;
    }

    String prefix(Player p) {
        Rank r = rankOf(getPower(p));
        return "&8[" + r.color() + r.name() + "&8] ";
    }

    void refresh(Player p) {
        p.playerListName(Util.raw(prefix(p) + "&f" + p.getName()));
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        refresh(e.getPlayer());
    }

    @EventHandler
    public void onChat(AsyncChatEvent e) {
        String pre = prefix(e.getPlayer());
        e.renderer(ChatRenderer.viewerUnaware((source, name, msg) ->
                Component.text().append(Util.raw(pre)).append(name).append(Component.text(": ")).append(msg).build()));
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        Player victim = e.getEntity();
        Player killer = victim.getKiller();
        boolean pvp = killer != null && !killer.equals(victim);
        int gain = plugin.getConfig().getInt("power.kill-gain", 1);
        int loss = plugin.getConfig().getInt("power.death-loss", 1);
        boolean any = plugin.getConfig().getBoolean("power.loss-on-any-death", false);

        if (pvp) {
            long now = System.currentTimeMillis();
            String key = killer.getUniqueId() + ":" + victim.getUniqueId();
            long window = plugin.getConfig().getLong("power.anti-farm-seconds", 300) * 1000L;
            Long last = farm.get(key);
            if (last == null || now - last >= window) {
                farm.put(key, now);
                setPower(killer, getPower(killer) + gain);
                plugin.gems.addEnergy(killer, 1);
                killer.sendActionBar(Util.c("&a+" + gain + " power &7(" + getPower(killer) + ")"));
            } else {
                killer.sendActionBar(Util.c("&cNo power gained: you killed this player recently"));
            }
            setPower(victim, getPower(victim) - loss);
            plugin.gems.addEnergy(victim, -1);
        } else if (any) {
            setPower(victim, getPower(victim) - loss);
            plugin.gems.addEnergy(victim, -1);
        }
    }
}
