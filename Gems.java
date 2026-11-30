package dev.boogiex.core;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;

import java.util.*;

/** Bliss-SMP style gems: one soulbound gem each, energy 0-5, passive buffs + right-click ability. */
final class Gems implements Listener {
    enum Type {
        STRENGTH("&c", "Strength", Material.RED_DYE),
        SPEED("&b", "Speed", Material.LIGHT_BLUE_DYE),
        LIFE("&d", "Life", Material.PINK_DYE),
        PUFF("&f", "Puff", Material.WHITE_DYE),
        FIRE("&6", "Fire", Material.ORANGE_DYE),
        WEALTH("&a", "Wealth", Material.LIME_DYE);

        final String color, label;
        final Material mat;
        Type(String color, String label, Material mat) { this.color = color; this.label = label; this.mat = mat; }
    }

    private final Core plugin;
    private final NamespacedKey gemKey, energyKey, itemKey;
    private final Map<UUID, Long> cd = new HashMap<>();

    Gems(Core plugin) {
        this.plugin = plugin;
        gemKey = new NamespacedKey(plugin, "gem");
        energyKey = new NamespacedKey(plugin, "energy");
        itemKey = new NamespacedKey(plugin, "gem_item");
    }

    void start() {
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (Player p : Bukkit.getOnlinePlayers()) {
                Type t = gemOf(p);
                int en = energy(p);
                if (t == null || en < 1 || !hasGemItem(p)) continue;
                switch (t) {
                    case STRENGTH -> { if (en >= 3) Util.effect(p, "strength", 0, 100); }
                    case SPEED -> Util.effect(p, "speed", en >= 4 ? 1 : 0, 100);
                    case LIFE -> { if (en >= 3) Util.effect(p, "regeneration", 0, 100); }
                    case PUFF -> Util.effect(p, "slow_falling", 0, 100);
                    case FIRE -> Util.effect(p, "fire_resistance", 0, 100);
                    case WEALTH -> {
                        Util.effect(p, "luck", 0, 100);
                        if (en >= 3) Util.effect(p, "haste", 0, 100);
                    }
                }
            }
        }, 40L, 40L);
    }

    // ---------- data ----------
    Type gemOf(Player p) {
        String s = p.getPersistentDataContainer().get(gemKey, PersistentDataType.STRING);
        if (s == null) return null;
        try { return Type.valueOf(s); } catch (IllegalArgumentException e) { return null; }
    }

    int energy(Player p) {
        return p.getPersistentDataContainer().getOrDefault(energyKey, PersistentDataType.INTEGER, 0);
    }

    void setEnergy(Player p, int v) {
        p.getPersistentDataContainer().set(energyKey, PersistentDataType.INTEGER, Math.max(0, Math.min(5, v)));
    }

    void addEnergy(Player p, int delta) {
        if (gemOf(p) == null) return;
        setEnergy(p, energy(p) + delta);
        p.sendActionBar(Util.c("&dGem energy: &f" + energy(p) + "&7/5"));
    }

    void setGem(Player p, Type t) {
        p.getPersistentDataContainer().set(gemKey, PersistentDataType.STRING, t.name());
        if (!hasGemItem(p)) giveItem(p);
    }

    ItemStack makeItem(Type t) {
        ItemStack it = new ItemStack(t.mat);
        ItemMeta m = it.getItemMeta();
        m.displayName(Util.c(t.color + "&l" + t.label + " Gem"));
        m.lore(List.of(Util.c("&7Right-click to use your ability"),
                Util.c("&7Keep it in your inventory for passives"),
                Util.c("&8Soulbound - kept on death")));
        m.getPersistentDataContainer().set(itemKey, PersistentDataType.STRING, t.name());
        it.setItemMeta(m);
        return it;
    }

    void giveItem(Player p) {
        Type t = gemOf(p);
        if (t == null) return;
        ItemStack left = p.getInventory().addItem(makeItem(t)).values().stream().findFirst().orElse(null);
        if (left != null) p.getWorld().dropItem(p.getLocation(), left);
    }

    Type itemType(ItemStack it) {
        if (it == null || !it.hasItemMeta()) return null;
        String s = it.getItemMeta().getPersistentDataContainer().get(itemKey, PersistentDataType.STRING);
        if (s == null) return null;
        try { return Type.valueOf(s); } catch (IllegalArgumentException e) { return null; }
    }

    boolean isGem(ItemStack it) { return itemType(it) != null; }

    boolean hasGemItem(Player p) {
        for (ItemStack it : p.getInventory().getContents()) if (isGem(it)) return true;
        return false;
    }

    static int tier(int energy) { return energy >= 5 ? 3 : energy >= 3 ? 2 : 1; }

    // ---------- events ----------
    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        if (gemOf(p) == null && plugin.getConfig().getBoolean("gems.auto-assign", true)) {
            Type t = Type.values()[new Random().nextInt(Type.values().length)];
            setEnergy(p, plugin.getConfig().getInt("gems.start-energy", 3));
            setGem(p, t);
            p.sendMessage(Util.c("&dYou got the " + t.color + t.label + " Gem&d! Right-click it for your ability."));
        }
        if (Util.isBedrock(p)) {
            p.sendMessage(Util.c("&7Tip: abilities use the normal &fUse Item&7 button."));
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDeath(PlayerDeathEvent e) {
        Iterator<ItemStack> it = e.getDrops().iterator();
        while (it.hasNext()) {
            ItemStack i = it.next();
            if (isGem(i)) {
                it.remove();
                e.getItemsToKeep().add(i);
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent e) {
        if (isGem(e.getItemDrop().getItemStack())) {
            e.setCancelled(true);
            e.getPlayer().sendActionBar(Util.c("&cGems are soulbound"));
        }
    }

    @EventHandler
    public void onInteractEntity(PlayerInteractEntityEvent e) {
        // dyes would otherwise recolor sheep etc.
        if (isGem(e.getPlayer().getInventory().getItem(e.getHand()))) e.setCancelled(true);
    }

    @EventHandler
    public void onUse(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        Action a = e.getAction();
        if (a != Action.RIGHT_CLICK_AIR && a != Action.RIGHT_CLICK_BLOCK) return;
        Type t = itemType(e.getItem());
        if (t == null) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        int en = energy(p);
        if (en < 1) { p.sendActionBar(Util.c("&cYour gem has no energy. Get kills to recharge it.")); return; }

        long now = System.currentTimeMillis();
        long cdMs = plugin.getConfig().getLong("gems.cooldown-seconds", 30) * 1000L;
        Long last = cd.get(p.getUniqueId());
        if (last != null && now - last < cdMs) {
            p.sendActionBar(Util.c("&cAbility ready in " + ((cdMs - (now - last)) / 1000 + 1) + "s"));
            return;
        }
        cd.put(p.getUniqueId(), now);

        int tr = tier(en);
        switch (t) {
            case STRENGTH -> {
                Util.effect(p, "strength", tr, 300);
                Util.effect(p, "resistance", 0, 300);
            }
            case SPEED -> {
                Util.effect(p, "speed", tr + 1, 240);
                Vector d = p.getLocation().getDirection().setY(0);
                if (d.lengthSquared() > 0.01) p.setVelocity(d.normalize().multiply(1.6).setY(0.2));
            }
            case LIFE -> {
                Util.heal(p, 4 + 2 * tr);
                Util.effect(p, "absorption", tr, 200);
                p.getWorld().spawnParticle(Particle.HEART, p.getEyeLocation(), 8, 0.4, 0.4, 0.4);
            }
            case PUFF -> {
                p.setVelocity(new Vector(0, 1.0 + 0.25 * tr, 0));
                Util.effect(p, "slow_falling", 0, 200);
                p.setFallDistance(0);
            }
            case FIRE -> {
                double r = 4 + tr;
                for (Entity en2 : p.getNearbyEntities(r, r, r)) {
                    if (en2 instanceof LivingEntity le && !le.equals(p)) le.setFireTicks(100);
                }
                p.getWorld().spawnParticle(Particle.FLAME, p.getLocation().add(0, 1, 0), 60, r / 2, 0.5, r / 2, 0.02);
            }
            case WEALTH -> {
                Util.effect(p, "haste", tr, 600);
                Util.effect(p, "luck", 2, 600);
                p.giveExp(30 * tr);
            }
        }
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.3f);
        p.sendActionBar(Util.c(t.color + t.label + " ability! &7(tier " + tr + ")"));
    }
}
