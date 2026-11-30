package dev.boogiex.core;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.ShulkerBox;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

final class Commands implements CommandExecutor, TabCompleter {
    private final Core plugin;

    Commands(Core plugin) { this.plugin = plugin; }

    private static void msg(CommandSender s, String text) { s.sendMessage(Util.c(text)); }

    private boolean admin(CommandSender s) {
        if (s.isOp() || s.hasPermission("core.admin")) return true;
        msg(s, "&cYou don't have permission.");
        return false;
    }

    private ItemStack shulker(List<ItemStack> items, int n) {
        ItemStack box = new ItemStack(Material.SHULKER_BOX);
        BlockStateMeta bm = (BlockStateMeta) box.getItemMeta();
        ShulkerBox sb = (ShulkerBox) bm.getBlockState();
        for (ItemStack it : items) sb.getInventory().addItem(it);
        bm.setBlockState(sb);
        bm.displayName(Util.c("&5&lMythics #" + n));
        box.setItemMeta(bm);
        return box;
    }

    private void give(Player target, ItemStack it) {
        var left = target.getInventory().addItem(it);
        for (ItemStack l : left.values()) target.getWorld().dropItem(target.getLocation(), l);
    }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        switch (cmd.getName().toLowerCase()) {
            case "mythic" -> mythic(s, a);
            case "gem" -> gem(s, a);
            case "power" -> power(s, a);
            case "core" -> {
                if (a.length > 0 && a[0].equalsIgnoreCase("reload")) {
                    if (!admin(s)) return true;
                    plugin.reload();
                    msg(s, "&aReloaded config.");
                } else {
                    msg(s, "&6Core &7- controls (same on Java keyboard, Java controller, Bedrock):");
                    msg(s, "&7Use Item (right-click / LT) &f= mythic wands, staffs, gem ability");
                    msg(s, "&7/gem  /power  &f= your gem + rank");
                }
            }
            default -> {}
        }
        return true;
    }

    private void mythic(CommandSender s, String[] a) {
        if (!admin(s)) return;
        if (a.length == 0) { msg(s, "&e/mythic <give <id> [player] | giveall [player] | giveadmin [player] | list>"); return; }
        switch (a[0].toLowerCase()) {
            case "list" -> msg(s, "&6Mythics: &f" + String.join(", ", plugin.mythics.ids()));
            case "give" -> {
                if (a.length < 2) { msg(s, "&c/mythic give <id> [player]"); return; }
                ItemStack it = plugin.mythics.make(a[1].toLowerCase());
                if (it == null) { msg(s, "&cUnknown mythic id. Use /mythic list"); return; }
                Player t = a.length > 2 ? Bukkit.getPlayerExact(a[2]) : (s instanceof Player p ? p : null);
                if (t == null) { msg(s, "&cPlayer not found."); return; }
                give(t, it);
            }
            case "giveall" -> {
                Player t = a.length > 1 ? Bukkit.getPlayerExact(a[1]) : (s instanceof Player p ? p : null);
                if (t == null) { msg(s, "&cPlayer not found."); return; }
                List<ItemStack> items = new ArrayList<>();
                for (Mythics.Def d : plugin.mythics.all()) if (!d.admin) items.add(plugin.mythics.make(d.id));
                int boxes = 0;
                for (int i = 0; i < items.size(); i += 27) {
                    give(t, shulker(items.subList(i, Math.min(i + 27, items.size())), ++boxes));
                }
                msg(s, "&aGave " + boxes + " shulker box(es) with " + items.size() + " mythics (a shulker only holds 27).");
            }
            case "giveadmin" -> {
                Player t = a.length > 1 ? Bukkit.getPlayerExact(a[1]) : (s instanceof Player p ? p : null);
                if (t == null) { msg(s, "&cPlayer not found."); return; }
                for (Mythics.Def d : plugin.mythics.all()) if (d.admin) give(t, plugin.mythics.make(d.id));
            }
            default -> msg(s, "&cUnknown subcommand.");
        }
    }

    private void gem(CommandSender s, String[] a) {
        if (a.length > 0 && (a[0].equalsIgnoreCase("set") || a[0].equalsIgnoreCase("energy"))) {
            if (!admin(s)) return;
            if (a.length < 3) { msg(s, "&c/gem set <player> <type>  |  /gem energy <player> <0-5>"); return; }
            Player t = Bukkit.getPlayerExact(a[1]);
            if (t == null) { msg(s, "&cPlayer not found."); return; }
            if (a[0].equalsIgnoreCase("set")) {
                try {
                    Gems.Type ty = Gems.Type.valueOf(a[2].toUpperCase());
                    plugin.gems.setGem(t, ty);
                    msg(s, "&aSet " + t.getName() + "'s gem to " + ty.label);
                } catch (IllegalArgumentException ex) {
                    msg(s, "&cTypes: " + Arrays.stream(Gems.Type.values()).map(x -> x.name().toLowerCase()).collect(Collectors.joining(", ")));
                }
            } else {
                try {
                    plugin.gems.setEnergy(t, Integer.parseInt(a[2]));
                    msg(s, "&aSet energy to " + plugin.gems.energy(t));
                } catch (NumberFormatException ex) {
                    msg(s, "&cNumber 0-5 please.");
                }
            }
            return;
        }
        if (!(s instanceof Player p)) { msg(s, "&cPlayers only."); return; }
        Gems.Type t = plugin.gems.gemOf(p);
        if (t == null) { msg(p, "&7You don't have a gem."); return; }
        if (!plugin.gems.hasGemItem(p)) plugin.gems.giveItem(p);
        int en = plugin.gems.energy(p);
        msg(p, t.color + "&l" + t.label + " Gem &7- energy &f" + en + "&7/5, ability tier &f" + Gems.tier(Math.max(en, 1)));
        msg(p, "&7Kills +1 energy, deaths -1. At 0 energy your gem goes dormant.");
    }

    private void power(CommandSender s, String[] a) {
        if (a.length > 0 && (a[0].equalsIgnoreCase("set") || a[0].equalsIgnoreCase("add"))) {
            if (!admin(s)) return;
            if (a.length < 3) { msg(s, "&c/power <set|add> <player> <n>"); return; }
            Player t = Bukkit.getPlayerExact(a[1]);
            if (t == null) { msg(s, "&cPlayer not found."); return; }
            try {
                int n = Integer.parseInt(a[2]);
                plugin.ranks.setPower(t, a[0].equalsIgnoreCase("set") ? n : plugin.ranks.getPower(t) + n);
                msg(s, "&a" + t.getName() + " now has " + plugin.ranks.getPower(t) + " power.");
            } catch (NumberFormatException ex) {
                msg(s, "&cNumber please.");
            }
            return;
        }
        Player t = a.length > 0 ? Bukkit.getPlayerExact(a[0]) : (s instanceof Player p ? p : null);
        if (t == null) { msg(s, "&cPlayer not found."); return; }
        int pw = plugin.ranks.getPower(t);
        Ranks.Rank r = plugin.ranks.rankOf(pw);
        Ranks.Rank nx = plugin.ranks.nextRank(pw);
        msg(s, "&6" + t.getName() + " &7- " + r.color() + r.name() + " &7(" + pw + " power)"
                + (nx == null ? " &a- max rank!" : " &7- next: " + nx.color() + nx.name() + " &7at " + nx.power()));
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String label, String[] a) {
        List<String> out = new ArrayList<>();
        String name = cmd.getName().toLowerCase();
        List<String> players = Bukkit.getOnlinePlayers().stream().map(Player::getName).collect(Collectors.toList());
        switch (name) {
            case "mythic" -> {
                if (a.length == 1) out.addAll(List.of("give", "giveall", "giveadmin", "list"));
                else if (a.length == 2 && a[0].equalsIgnoreCase("give")) out.addAll(plugin.mythics.ids());
                else if (a.length == 3 && a[0].equalsIgnoreCase("give")) out.addAll(players);
                else if (a.length == 2 && (a[0].equalsIgnoreCase("giveall") || a[0].equalsIgnoreCase("giveadmin"))) out.addAll(players);
            }
            case "gem" -> {
                if (a.length == 1) out.addAll(List.of("set", "energy"));
                else if (a.length == 2) out.addAll(players);
                else if (a.length == 3 && a[0].equalsIgnoreCase("set"))
                    for (Gems.Type t : Gems.Type.values()) out.add(t.name().toLowerCase());
            }
            case "power" -> {
                if (a.length == 1) { out.addAll(List.of("set", "add")); out.addAll(players); }
                else if (a.length == 2) out.addAll(players);
            }
            case "core" -> { if (a.length == 1) out.addAll(List.of("reload", "controls")); }
            default -> {}
        }
        String last = a.length == 0 ? "" : a[a.length - 1].toLowerCase();
        return out.stream().filter(x -> x.toLowerCase().startsWith(last)).collect(Collectors.toList());
    }
}
