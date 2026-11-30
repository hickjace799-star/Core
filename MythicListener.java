package dev.boogiex.core;

import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.*;

/**
 * All mythic behaviour. Only uses: right-click/use, attack, bow/crossbow release, mining.
 * Nothing depends on F-key / scroll wheel, so it plays the same on Java keyboard, Java controller,
 * and Bedrock (touch/controller) through Geyser.
 */
final class MythicListener implements Listener {
    private final Core plugin;
    private final Mythics my;
    private final Map<String, Long> cd = new HashMap<>();
    private boolean busy = false; // stops our own extra damage from re-triggering on-hit effects

    MythicListener(Core plugin, Mythics my) {
        this.plugin = plugin;
        this.my = my;
    }

    void start() {
        // passive effects (armor / held / offhand)
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (Player p : Bukkit.getOnlinePlayers()) {
                for (Mythics.Slot s : Mythics.Slot.values()) {
                    String id = my.idOf(slotItem(p, s));
                    if (id == null) continue;
                    Mythics.Def d = my.get(id);
                    if (d.slot != s || d.fx.isEmpty()) continue;
                    if (d.admin && !Mythics.isAdmin(p)) continue;
                    for (Mythics.Fx f : d.fx) {
                        p.addPotionEffect(new PotionEffect(f.type(), f.dur(), f.amp(), false, false, true));
                    }
                }
            }
        }, 20L, 10L);

        // elytra mythics: forward boost while gliding
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (!p.isGliding()) continue;
                String id = my.idOf(p.getInventory().getChestplate());
                double k = "stormwings".equals(id) ? 0.10 : "dragon_wings".equals(id) ? 0.22 : 0;
                if (k == 0) continue;
                p.setVelocity(p.getVelocity().add(p.getLocation().getDirection().multiply(k)));
            }
        }, 20L, 3L);
    }

    private ItemStack slotItem(Player p, Mythics.Slot s) {
        PlayerInventory i = p.getInventory();
        return switch (s) {
            case HEAD -> i.getHelmet();
            case CHEST -> i.getChestplate();
            case LEGS -> i.getLeggings();
            case FEET -> i.getBoots();
            case MAIN -> i.getItemInMainHand();
            case OFF -> i.getItemInOffHand();
        };
    }

    private boolean cooling(Player p, String key, long ms) {
        long now = System.currentTimeMillis();
        String k = p.getUniqueId() + key;
        Long last = cd.get(k);
        if (last != null && now - last < ms) return true;
        cd.put(k, now);
        return false;
    }

    private void later(Runnable r) {
        Bukkit.getScheduler().runTask(plugin, r);
    }

    // ===================== ON-HIT (melee) =====================
    @EventHandler(ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        if (busy) return;
        if (!(e.getDamager() instanceof Player p)) return;
        if (!(e.getEntity() instanceof LivingEntity t)) return;
        String id = my.idOf(p.getInventory().getItemInMainHand());
        if (id == null) return;
        if (id.startsWith("admin_") && !Mythics.isAdmin(p)) return;
        World w = t.getWorld();
        Location tl = t.getLocation();

        busy = true;
        try {
            switch (id) {
                case "static_blade", "tempest_trident" -> w.strikeLightning(tl);
                case "frost_fang" -> {
                    Util.effect(t, "slowness", 2, 80);
                    Util.effect(t, "mining_fatigue", 1, 80);
                    w.spawnParticle(Particle.SNOWFLAKE, tl.clone().add(0, 1, 0), 20, 0.3, 0.5, 0.3, 0.02);
                }
                case "vampiric_axe" -> {
                    Util.heal(p, 3);
                    w.spawnParticle(Particle.HEART, p.getEyeLocation(), 4, 0.3, 0.3, 0.3);
                }
                case "shadow_reaper" -> {
                    Util.effect(t, "wither", 1, 100);
                    Util.effect(t, "blindness", 0, 60);
                }
                case "skybreaker" -> later(() -> t.setVelocity(t.getVelocity().add(new Vector(0, 1.1, 0))));
                case "viper_fang" -> Util.effect(t, "poison", 1, 100);
                case "soul_drinker" -> Util.effect(p, "absorption", 1, 200);
                case "gravity_axe" -> {
                    for (Entity en : t.getNearbyEntities(6, 6, 6)) {
                        if (!(en instanceof LivingEntity le) || en.equals(p)) continue;
                        Vector dir = tl.toVector().subtract(le.getLocation().toVector()).setY(0);
                        if (dir.lengthSquared() < 0.01) continue;
                        Vector v = dir.normalize().multiply(1.0).setY(0.3);
                        later(() -> le.setVelocity(v));
                    }
                }
                case "void_dagger" -> {
                    Vector back = tl.getDirection().setY(0);
                    if (back.lengthSquared() > 0.01) {
                        Location l = tl.clone().subtract(back.normalize().multiply(1.5));
                        l.setDirection(tl.toVector().subtract(l.toVector()));
                        p.teleport(l);
                    }
                }
                case "executioner_axe" -> later(() -> {
                    if (t.isDead() || t.getHealth() >= Util.maxHealth(t) * 0.3) return;
                    busy = true;
                    try { t.damage(12, p); } finally { busy = false; }
                });
                case "chaos_blade" -> {
                    String[][] pool = {{"slowness", "1"}, {"weakness", "1"}, {"blindness", "0"}, {"nausea", "0"},
                            {"poison", "1"}, {"levitation", "0"}, {"mining_fatigue", "1"}, {"hunger", "1"}};
                    String[] r = pool[new Random().nextInt(pool.length)];
                    Util.effect(t, r[0], Integer.parseInt(r[1]), 100);
                }
                case "stun_maul" -> {
                    Util.effect(t, "slowness", 6, 30);
                    Util.effect(t, "weakness", 1, 60);
                }
                case "quake_mace" -> {
                    for (Entity en : t.getNearbyEntities(4, 4, 4)) {
                        if (!(en instanceof LivingEntity le) || en.equals(p)) continue;
                        if (!en.equals(t)) le.damage(4, p);
                        Vector dir = le.getLocation().toVector().subtract(tl.toVector()).setY(0);
                        Vector v = dir.lengthSquared() < 0.01 ? new Vector(0, 0.7, 0) : dir.normalize().multiply(1.2).setY(0.7);
                        later(() -> le.setVelocity(v));
                    }
                    w.spawnParticle(Particle.EXPLOSION_EMITTER, tl, 1);
                    w.playSound(tl, Sound.ENTITY_GENERIC_EXPLODE, 1f, 1f);
                }
                case "admin_sword" -> t.setHealth(0);
                case "admin_axe" -> {
                    for (Entity en : t.getNearbyEntities(10, 10, 10)) {
                        if (en instanceof Enemy m && !en.equals(p)) m.setHealth(0);
                    }
                }
                default -> {}
            }
        } finally {
            busy = false;
        }
    }

    // ===================== BOWS / CROSSBOWS =====================
    @EventHandler
    public void onShoot(EntityShootBowEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        String id = my.idOf(e.getBow());
        if (id == null) return;
        if (id.startsWith("admin_") && !Mythics.isAdmin(p)) return;

        if (id.equals("warden_crossbow") || id.equals("storm_crossbow")) {
            e.setCancelled(true); // no arrow flies; we fire a beam / bolt instead
            if (cooling(p, "beam", 500)) return;
            if (id.equals("warden_crossbow")) fireBeam(p); else fireStorm(p);
            return;
        }
        if (id.equals("rift_bow") || id.equals("blast_bow") || id.equals("thunder_bow")
                || id.equals("snare_bow") || id.equals("admin_bow")) {
            e.getProjectile().getPersistentDataContainer().set(my.key, PersistentDataType.STRING, id);
        }
    }

    @EventHandler
    public void onProjectileHit(ProjectileHitEvent e) {
        Projectile proj = e.getEntity();
        String id = proj.getPersistentDataContainer().get(my.key, PersistentDataType.STRING);
        if (id == null) return;
        if (!(proj.getShooter() instanceof Player p)) return;
        Entity hit = e.getHitEntity();
        Location loc = proj.getLocation();
        World w = proj.getWorld();

        switch (id) {
            case "rift_bow" -> {
                Location dest = hit != null ? hit.getLocation() : loc.clone();
                BlockFace f = e.getHitBlockFace();
                if (hit == null && f != null) {
                    if (f == BlockFace.DOWN) dest.add(0, -2, 0);
                    else dest.add(f.getDirection().multiply(0.6));
                }
                dest.setYaw(p.getLocation().getYaw());
                dest.setPitch(p.getLocation().getPitch());
                p.teleport(dest);
                w.playSound(dest, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 1f);
                proj.remove();
            }
            case "blast_bow" -> {
                w.createExplosion(loc, 3f, false, false, p);
                proj.remove();
            }
            case "thunder_bow" -> {
                w.strikeLightning(loc);
                proj.remove();
            }
            case "snare_bow" -> {
                if (hit instanceof LivingEntity le) {
                    Util.effect(le, "slowness", 5, 80);
                    Util.effect(le, "weakness", 1, 80);
                }
            }
            case "admin_bow" -> {
                if (hit instanceof LivingEntity le && Mythics.isAdmin(p)) le.setHealth(0);
            }
            default -> {}
        }
    }

    private void fireBeam(Player p) {
        World w = p.getWorld();
        Location eye = p.getEyeLocation();
        Vector dir = eye.getDirection();
        double range = 40, max = range;
        RayTraceResult br = w.rayTraceBlocks(eye, dir, range, FluidCollisionMode.NEVER, true);
        if (br != null) max = br.getHitPosition().distance(eye.toVector());
        w.playSound(eye, Sound.ENTITY_WARDEN_SONIC_BOOM, 1f, 1f);

        Set<UUID> hit = new HashSet<>();
        busy = true;
        try {
            for (double d = 1.5; d <= max; d += 1.0) {
                Location pt = eye.clone().add(dir.clone().multiply(d));
                if (((int) d) % 2 == 0) w.spawnParticle(Particle.SONIC_BOOM, pt, 1);
                for (LivingEntity le : w.getNearbyLivingEntities(pt, 1.2)) {
                    if (le.equals(p) || !hit.add(le.getUniqueId())) continue;
                    le.damage(10, p); // 5 hearts, same as a Warden sonic boom
                    le.setVelocity(le.getVelocity().add(dir.clone().multiply(1.5).setY(0.3)));
                }
            }
        } finally {
            busy = false;
        }
    }

    private void fireStorm(Player p) {
        World w = p.getWorld();
        Location eye = p.getEyeLocation();
        RayTraceResult r = w.rayTrace(eye, eye.getDirection(), 40, FluidCollisionMode.NEVER, true, 0.3,
                en -> !en.equals(p) && en instanceof LivingEntity);
        Location spot = r != null ? r.getHitPosition().toLocation(w) : eye.clone().add(eye.getDirection().multiply(30));
        w.strikeLightning(spot);
    }

    // ===================== VEIN PICK / TIMBER AXE / ADMIN PICK =====================
    @EventHandler(ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        Player p = e.getPlayer();
        ItemStack tool = p.getInventory().getItemInMainHand();
        String id = my.idOf(tool);
        if (id == null || !(id.equals("vein_pick") || id.equals("timber_axe") || id.equals("admin_pick"))) return;
        boolean adm = id.equals("admin_pick");
        if (adm && !Mythics.isAdmin(p)) return;

        Block start = e.getBlock();
        Material type = start.getType();
        String n = type.name();
        boolean ore = n.endsWith("_ORE") || n.equals("ANCIENT_DEBRIS");
        boolean log = n.endsWith("_LOG") || n.endsWith("_WOOD") || n.endsWith("_STEM") || n.endsWith("_HYPHAE");
        boolean ok = adm ? (ore || log) : id.equals("vein_pick") ? ore : log;
        if (!ok) return;

        int limit = adm ? 200 : id.equals("vein_pick") ? 48 : 96;
        Set<Block> seen = new HashSet<>();
        ArrayDeque<Block> q = new ArrayDeque<>();
        seen.add(start);
        q.add(start);
        int count = 0;
        outer:
        while (!q.isEmpty()) {
            Block c = q.poll();
            for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dy == 0 && dz == 0) continue;
                Block b = c.getRelative(dx, dy, dz);
                if (!seen.add(b) || b.getType() != type) continue;
                b.breakNaturally(tool);
                q.add(b);
                if (++count >= limit) break outer;
            }
        }
    }

    // ===================== RIGHT-CLICK ITEMS =====================
    @EventHandler
    public void onUse(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        Action a = e.getAction();
        if (a != Action.RIGHT_CLICK_AIR && a != Action.RIGHT_CLICK_BLOCK) return;
        Player p = e.getPlayer();
        String id = my.idOf(e.getItem());
        if (id == null) return;

        switch (id) {
            case "blaze_wand" -> {
                if (cooling(p, id, 600)) return;
                p.launchProjectile(SmallFireball.class, p.getLocation().getDirection().multiply(1.6));
            }
            case "gale_staff" -> {
                if (cooling(p, id, 1000)) return;
                Vector d = p.getLocation().getDirection();
                Vector flat = d.clone().setY(0);
                Vector v = flat.lengthSquared() < 0.01 ? new Vector(0, 0, 0) : flat.normalize().multiply(2.2);
                v.setY(Math.max(0.4, d.getY() * 1.2));
                p.setVelocity(v);
                p.setFallDistance(0);
                p.getWorld().playSound(p.getLocation(), Sound.ENTITY_BREEZE_SHOOT, 1f, 1f);
            }
            case "life_staff" -> {
                if (cooling(p, id, 5000)) return;
                List<Player> targets = new ArrayList<>();
                targets.add(p);
                for (Entity en : p.getNearbyEntities(8, 8, 8)) if (en instanceof Player q) targets.add(q);
                for (Player q : targets) {
                    Util.heal(q, 6);
                    q.getWorld().spawnParticle(Particle.HEART, q.getEyeLocation(), 5, 0.3, 0.3, 0.3);
                }
            }
            default -> {}
        }
    }
}
