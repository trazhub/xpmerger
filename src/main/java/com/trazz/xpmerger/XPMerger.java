package com.trazz.xpmerger;

import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;

public class XPMerger extends JavaPlugin {

    private OrbMergeManager mergeManager;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        mergeManager = new OrbMergeManager(this);
        mergeManager.start();

        getLogger().info("XPMerger enabled.");
    }

    @Override
    public void onDisable() {
        if (mergeManager != null) {
            mergeManager.stop();
        }
        getLogger().info("XPMerger disabled.");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!command.getName().equalsIgnoreCase("xpmerger")) {
            return false;
        }

        if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {
            if (!sender.hasPermission("xpmerger.admin")) {
                sender.sendMessage(ChatColor.RED + "You do not have permission to do that.");
                return true;
            }

            reloadConfig();
            mergeManager.stop();
            mergeManager.start();

            sender.sendMessage(ChatColor.GREEN + "XPMerger config reloaded and merge manager restarted.");
            return true;
        }

        sender.sendMessage(ChatColor.YELLOW + "Usage: /xpmerger reload");
        return true;
    }
}
