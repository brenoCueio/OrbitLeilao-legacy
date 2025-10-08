package com.vetorial.orbitleilao.commands;

import com.vetorial.orbitleilao.OrbitLeilao;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * Opens the live auction GUI for the requesting player.
 */
public class LeilaoCommand implements CommandExecutor {

    private final OrbitLeilao plugin;

    public LeilaoCommand(OrbitLeilao plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage("Somente jogadores podem usar este comando.");
            return true;
        }
        Player player = (Player) sender;
        player.openInventory(plugin.getAuctionManager().createAuctionInventory(player));
        return true;
    }
}
