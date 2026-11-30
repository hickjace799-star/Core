package dev.boogiex.core;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.UUID;

final class Util {
    private static final LegacyComponentSerializer AMP = LegacyComponentSerializer.legacyAmpersand();

    private Util() {}

    /** &-coded text with italics off (for item names/lore). */
    static Component c(String s) {
        return AMP.deserialize(s).decoration(TextDecoration.ITALIC, false);
    }

    /** &-coded text as-is (chat/tab). */
    static Component raw(String s) {
        return AMP.deserialize(s);
    }

    static void effect(LivingEntity e, String name, int amp, int ticks) {
        PotionEffectType t = PotionEffectType.getByKey(NamespacedKey.minecraft(name));
        if (t == null) return;
        e.addPotionEffect(new PotionEffect(t, ticks, amp, false, false, true));
    }

    static double maxHealth(LivingEntity e) {
        AttributeInstance a = e.getAttribute(Attribute.MAX_HEALTH);
        return a == null ? 20.0 : a.getValue();
    }

    static void heal(LivingEntity e, double amount) {
        e.setHealth(Math.min(maxHealth(e), e.getHealth() + amount));
    }

    /** Works with or without Floodgate installed. Floodgate's default prefix is "." as a fallback. */
    static boolean isBedrock(Player p) {
        try {
            Class<?> c = Class.forName("org.geysermc.floodgate.api.FloodgateApi");
            Object api = c.getMethod("getInstance").invoke(null);
            return (boolean) c.getMethod("isFloodgatePlayer", UUID.class).invoke(api, p.getUniqueId());
        } catch (Throwable t) {
            return p.getName().startsWith(".");
        }
    }
}
