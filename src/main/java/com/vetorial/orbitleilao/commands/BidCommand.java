package com.vetorial.orbitleilao.commands;

import com.vetorial.orbitleilao.OrbitLeilao;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * Handles both standard bids and BIN purchases via the /lance command.
 */
public class BidCommand implements CommandExecutor {

    private final OrbitLeilao plugin;

    public BidCommand(OrbitLeilao plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage("Somente jogadores podem usar este comando.");
            return true;
        }
        if (args.length == 0) {
            sender.sendMessage(command.getUsage());
            return true;
        }
        Player player = (Player) sender;
        if (args[0].equalsIgnoreCase("bin")) {
            plugin.getAuctionManager().buyNow(player);
            return true;
        }
        double amount;
        try {
            amount = Double.parseDouble(args[0].replace(",", "."));
        } catch (NumberFormatException ex) {
            sender.sendMessage("§cValor inválido.");
            return true;
        }
        if (amount <= 0) {
            sender.sendMessage("§cInforme um valor positivo.");
            return true;
        }
        plugin.getAuctionManager().placeBid(player, amount);
        return true;
    }
}
