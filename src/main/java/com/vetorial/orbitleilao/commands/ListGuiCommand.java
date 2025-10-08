package com.vetorial.orbitleilao.commands;

import com.vetorial.orbitleilao.OrbitLeilao;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * Opens the queue overview GUI showing the current and upcoming auctions.
 */
public class ListGuiCommand implements CommandExecutor {

    private final OrbitLeilao plugin;

    public ListGuiCommand(OrbitLeilao plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage("Somente jogadores podem usar este comando.");
            return true;
        }
        Player player = (Player) sender;
        player.openInventory(plugin.getAuctionManager().createQueueInventory(player));
        return true;
    }
}
