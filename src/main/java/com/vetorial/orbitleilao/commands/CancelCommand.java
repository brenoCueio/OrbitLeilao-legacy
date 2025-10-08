package com.vetorial.orbitleilao.commands;

import com.vetorial.orbitleilao.OrbitLeilao;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;

/**
 * Administrative command wrapper for cancelling the active auction.
 */
public class CancelCommand implements CommandExecutor {

    private final OrbitLeilao plugin;

    public CancelCommand(OrbitLeilao plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        plugin.getAuctionManager().cancelCurrent(sender, true);
        return true;
    }
}
