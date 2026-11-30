package dev.boogiex.core;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffectType;

import java.util.*;

/** Registry + item factory for every mythic (ported from BoogieX Mythics v7). */
final class Mythics {
    enum Slot { HEAD, CHEST, LEGS, FEET, MAIN, OFF }

    record Fx(PotionEffectType type, int amp, int dur) {}

    static final class Def {
        final String id, name;
        final Material mat;
        final List<String> lore;
        final Map<String, Integer> ench;
        final Slot slot;          // slot the passive effects need (null = no passives)
        final List<Fx> fx;
        final boolean admin, noMending;

        Def(String id, Material mat, String name, List<String> lore, Map<String, Integer> ench,
            Slot slot, List<Fx> fx, boolean admin, boolean noMending) {
            this.id = id; this.mat = mat; this.name = name; this.lore = lore; this.ench = ench;
            this.slot = slot; this.fx = fx; this.admin = admin; this.noMending = noMending;
        }
    }

    final NamespacedKey key;
    private final Map<String, Def> defs = new LinkedHashMap<>();

    Mythics(Core plugin) {
        this.key = new NamespacedKey(plugin, "mythic");
        register();
    }

    Def get(String id) { return defs.get(id); }
    Collection<Def> all() { return defs.values(); }
    Set<String> ids() { return defs.keySet(); }

    static boolean isAdmin(Player p) {
        return p.isOp() || p.hasPermission("core.admin");
    }

    /** id of the mythic this stack is (hidden PDC tag survives anvil renames), or null. */
    String idOf(ItemStack it) {
        if (it == null || it.getType() == Material.AIR || !it.hasItemMeta()) return null;
        String id = it.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
        if (id == null) return null;
        Def d = defs.get(id);
        return (d != null && d.mat == it.getType()) ? id : null;
    }

    ItemStack make(String id) {
        Def d = defs.get(id);
        if (d == null) return null;
        ItemStack it = new ItemStack(d.mat, 1);
        ItemMeta m = it.getItemMeta();
        m.displayName(Util.c(d.name));
        List<Component> lore = new ArrayList<>();
        for (String l : d.lore) lore.add(Util.c("&7" + l));
        lore.add(Util.c(d.admin ? "&4&lADMIN" : "&5Mythic"));
        m.lore(lore);
        m.setUnbreakable(true);
        m.addItemFlags(ItemFlag.HIDE_UNBREAKABLE);
        addEnch(m, "unbreaking", 3);
        if (!d.noMending) addEnch(m, "mending", 1);
        for (Map.Entry<String, Integer> e : d.ench.entrySet()) addEnch(m, e.getKey(), e.getValue());
        m.getPersistentDataContainer().set(key, PersistentDataType.STRING, id);
        it.setItemMeta(m);
        return it;
    }

    private void addEnch(ItemMeta m, String name, int level) {
        Enchantment en = Registry.ENCHANTMENT.get(NamespacedKey.minecraft(name));
        if (en != null) m.addEnchant(en, level, true);
    }

    // id, material, name, lore lines (~ separated), enchants, passive slot, passive effects
    private void m(String id, String mat, String name, String lore, String ench, String slot, String fx) {
        Map<String, Integer> e = new LinkedHashMap<>();
        if (!ench.isEmpty()) for (String s : ench.split(",")) {
            String[] kv = s.split(":");
            e.put(kv[0], Integer.parseInt(kv[1]));
        }
        List<Fx> list = new ArrayList<>();
        if (!fx.isEmpty()) for (String s : fx.split(",")) {
            String[] kv = s.split(":");
            PotionEffectType t = PotionEffectType.getByKey(NamespacedKey.minecraft(kv[0]));
            if (t == null) continue;
            list.add(new Fx(t, Integer.parseInt(kv[1]), kv[0].equals("night_vision") ? 300 : 40));
        }
        defs.put(id, new Def(id, Material.valueOf(mat), name, Arrays.asList(lore.split("~")), e,
                slot.isEmpty() ? null : Slot.valueOf(slot), list, id.startsWith("admin_"), e.containsKey("infinity")));
    }

    private void register() {
        final String SW = "sharpness:5,looting:3,knockback:2,sweeping_edge:3";
        final String AX = "sharpness:5,efficiency:5,fortune:3";
        final String HELM = "protection:4,respiration:3,aqua_affinity:1,thorns:3";
        final String LEG = "protection:4,swift_sneak:3,thorns:3";
        final String PLATE = "protection:4,thorns:3";
        final String TRI = "impaling:5,loyalty:3,channeling:1";

        // ---- weapons: on-hit ----
        m("static_blade", "NETHERITE_SWORD", "&6&lStatic Blade", "Strikes your target with lightning", "sharpness:5,fire_aspect:2,looting:3,knockback:2,sweeping_edge:3", "", "");
        m("frost_fang", "DIAMOND_SWORD", "&b&lFrost Fang", "Hits freeze your target (Slowness III + Mining Fatigue)", SW, "", "");
        m("vampiric_axe", "NETHERITE_AXE", "&4&lBlood Reaver", "Every hit heals you 1.5 hearts", AX, "", "");
        m("quake_mace", "MACE", "&e&lQuake Mace", "Hits send a shockwave that damages and launches~everything around your target", "density:5,wind_burst:3,fire_aspect:2", "", "");
        m("shadow_reaper", "GOLDEN_SWORD", "&8&lShadow Reaper", "Hits inflict Wither II and Blindness", SW, "", "");
        m("skybreaker", "IRON_SWORD", "&f&lSkybreaker", "Hits launch your target into the sky", "sharpness:5,knockback:2,fire_aspect:2,looting:3,sweeping_edge:3", "", "");
        m("viper_fang", "STONE_SWORD", "&2&lViper Fang", "Hits inflict Poison II", SW, "", "");
        m("soul_drinker", "NETHERITE_SWORD", "&1&lSoul Drinker", "Hits grant you Absorption II", "sharpness:5,fire_aspect:2,looting:3,sweeping_edge:3", "", "");
        m("gravity_axe", "DIAMOND_AXE", "&5&lGravity Axe", "Hits pull nearby enemies toward your target", AX, "", "");
        m("void_dagger", "IRON_SWORD", "&0&lVoid Dagger", "Hits teleport you behind your target", "sharpness:5,knockback:2,looting:3", "", "");
        m("executioner_axe", "NETHERITE_AXE", "&c&lExecutioner", "Hits finish off targets below 30% health", AX, "", "");
        m("chaos_blade", "NETHERITE_SWORD", "&d&lChaos Blade", "Hits inflict a random bad effect", "sharpness:5,fire_aspect:2,looting:3,sweeping_edge:3", "", "");
        m("stun_maul", "IRON_AXE", "&7&lStun Maul", "Hits stun your target in place", "sharpness:5,efficiency:5", "", "");
        m("tempest_trident", "TRIDENT", "&9&lTempest Trident", "Melee hits call down lightning", TRI, "", "");

        // ---- ranged ----
        m("warden_crossbow", "CROSSBOW", "&3&lWarden Crossbow", "Fires a sonic beam instead of an arrow", "quick_charge:3,piercing:4", "", "");
        m("storm_crossbow", "CROSSBOW", "&b&lStorm Crossbow", "Fires a bolt of lightning where you aim", "quick_charge:3,piercing:4", "", "");
        m("rift_bow", "BOW", "&d&lRift Bow", "Teleports you to wherever your arrow lands", "power:5,punch:2,flame:1,infinity:1", "", "");
        m("blast_bow", "BOW", "&6&lBlast Bow", "Arrows explode on impact", "power:5,punch:2,infinity:1", "", "");
        m("thunder_bow", "BOW", "&e&lThunder Bow", "Arrows call down lightning", "power:5,flame:1,infinity:1", "", "");
        m("snare_bow", "BOW", "&a&lSnare Bow", "Arrows root and weaken targets", "power:5,infinity:1", "", "");

        // ---- armor / passives ----
        m("clad_chestplate", "IRON_CHESTPLATE", "&8&lClad Chestplate", "Resistance III &8| &7Slowness X while worn", PLATE, "CHEST", "resistance:2,slowness:9");
        m("invis_shield", "SHIELD", "&f&lInvis Shield", "Invisible while held in your offhand", "", "OFF", "invisibility:0");
        m("wind_boots", "NETHERITE_BOOTS", "&a&lWindwalkers", "Speed III, Jump Boost III", "protection:4,feather_falling:4,depth_strider:3,soul_speed:3,thorns:3", "FEET", "speed:2,jump_boost:2");
        m("titan_pick", "NETHERITE_PICKAXE", "&6&lTitan Pick", "Haste III while held", "efficiency:5,fortune:3", "MAIN", "haste:2");
        m("seer_crown", "DIAMOND_HELMET", "&9&lSeer's Crown", "Night Vision + Water Breathing while worn", HELM, "HEAD", "night_vision:0,water_breathing:0");
        m("ember_leggings", "DIAMOND_LEGGINGS", "&c&lEmber Leggings", "Fire Resistance + Strength I while worn", "fire_protection:4,swift_sneak:3,thorns:3", "LEGS", "fire_resistance:0,strength:0");
        m("poseidon_trident", "TRIDENT", "&3&lPoseidon's Trident", "Conduit Power + Water Breathing while held", TRI, "MAIN", "conduit_power:0,water_breathing:0");
        m("titan_plate", "NETHERITE_CHESTPLATE", "&6&lTitan's Plate", "+10 hearts and Regeneration while worn", PLATE, "CHEST", "health_boost:4,regeneration:0");
        m("berserker_helm", "IRON_HELMET", "&4&lBerserker's Helm", "Strength II + Haste II while worn", HELM, "HEAD", "strength:1,haste:1");
        m("divine_halo", "GOLDEN_HELMET", "&e&lDivine Halo", "Regeneration II + Saturation while worn", HELM, "HEAD", "regeneration:1,saturation:0");
        m("deepdelver_helm", "NETHERITE_HELMET", "&8&lDeepdelver Helm", "Night Vision, Haste II, Water Breathing", "protection:4,respiration:3,aqua_affinity:1", "HEAD", "night_vision:0,haste:1,water_breathing:0");
        m("phantom_shroud", "LEATHER_CHESTPLATE", "&7&lPhantom Shroud", "Invisibility + Speed I while worn", PLATE, "CHEST", "invisibility:0,speed:0");
        m("dragonscale_plate", "DIAMOND_CHESTPLATE", "&c&lDragonscale Plate", "Fire Resistance, Resistance II, Strength I", PLATE, "CHEST", "fire_resistance:0,resistance:1,strength:0");
        m("spiked_mail", "CHAINMAIL_CHESTPLATE", "&f&lSpiked Mail", "Regeneration I + Resistance I, heavy thorns", PLATE, "CHEST", "regeneration:0,resistance:0");
        m("sprinter_greaves", "NETHERITE_LEGGINGS", "&b&lSprinter Greaves", "Speed IV while worn", LEG, "LEGS", "speed:3");
        m("leaper_leggings", "CHAINMAIL_LEGGINGS", "&a&lLeaper Leggings", "Jump Boost V + Slow Falling while worn", LEG, "LEGS", "jump_boost:4,slow_falling:0");
        m("glacier_boots", "DIAMOND_BOOTS", "&b&lGlacier Boots", "Speed II, walk on water as ice", "frost_walker:2,feather_falling:4,protection:4,thorns:3", "FEET", "speed:1");
        m("lava_striders", "GOLDEN_BOOTS", "&6&lEmberstep Boots", "Fire Resistance + Speed I while worn", "fire_protection:4,feather_falling:4,soul_speed:3,thorns:3", "FEET", "fire_resistance:0,speed:0");
        m("earthmover_shovel", "NETHERITE_SHOVEL", "&6&lEarthmover", "Haste IV + Speed I while held", "efficiency:5,fortune:3", "MAIN", "haste:3,speed:0");
        m("bulwark_shield", "SHIELD", "&9&lBulwark Shield", "Resistance I + Absorption II in your offhand", "", "OFF", "resistance:0,absorption:1");
        m("stormwings", "ELYTRA", "&5&lStormwings", "Gliding gives you a constant forward boost", "", "", "");
        m("dragon_wings", "ELYTRA", "&5&lDragon Wings", "Huge glide boost + Fire Resistance", "", "CHEST", "fire_resistance:0");

        // ---- tools ----
        m("vein_pick", "NETHERITE_PICKAXE", "&3&lVein Pick", "Mining an ore breaks the whole vein", "efficiency:5,fortune:3", "", "");
        m("timber_axe", "NETHERITE_AXE", "&2&lTimber Axe", "Chopping a log fells the whole tree", "efficiency:5,sharpness:5", "", "");

        // ---- right-click items ----
        m("blaze_wand", "BLAZE_ROD", "&6&lBlaze Wand", "Right-click: launch a fireball", "", "", "");
        m("gale_staff", "BREEZE_ROD", "&f&lGale Staff", "Right-click: dash forward", "", "", "");
        m("life_staff", "STICK", "&a&lLife Staff", "Right-click: heal yourself and everyone nearby", "", "", "");

        // ---- ADMIN gear (never scattered; only works for ops / core.admin) ----
        m("admin_helmet", "NETHERITE_HELMET", "&4&lAdmin Helm", "Night Vision, Water Breathing, Saturation, +40 HP", HELM, "HEAD", "night_vision:0,water_breathing:0,saturation:0,health_boost:9");
        m("admin_chestplate", "NETHERITE_CHESTPLATE", "&4&lAdmin Plate", "Resistance V (immune to damage), Regeneration V, Absorption V", PLATE, "CHEST", "resistance:4,regeneration:4,absorption:4");
        m("admin_leggings", "NETHERITE_LEGGINGS", "&4&lAdmin Greaves", "Strength V, Haste V, Fire Resistance", LEG, "LEGS", "strength:4,haste:4,fire_resistance:0");
        m("admin_boots", "NETHERITE_BOOTS", "&4&lAdmin Boots", "Speed V, Jump Boost IV", "protection:4,feather_falling:4,depth_strider:3,soul_speed:3,thorns:3", "FEET", "speed:4,jump_boost:3");
        m("admin_sword", "NETHERITE_SWORD", "&4&lAdmin Blade", "Hits instantly kill", "sharpness:5,fire_aspect:2,looting:3,knockback:2,sweeping_edge:3", "", "");
        m("admin_axe", "NETHERITE_AXE", "&4&lAdmin Purge Axe", "Hits kill every hostile mob within 10 blocks", AX, "", "");
        m("admin_bow", "BOW", "&4&lAdmin Bow", "Arrows instantly kill whatever they hit", "power:5,punch:2,flame:1,infinity:1", "", "");
        m("admin_pick", "NETHERITE_PICKAXE", "&4&lAdmin Pick", "Instant mining, breaks whole veins and trees", "efficiency:5,fortune:3", "MAIN", "haste:49");
    }
}
