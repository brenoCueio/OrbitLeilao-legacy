package com.vetorial.orbitleilao.commands;

import com.vetorial.orbitleilao.OrbitLeilao;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * Handles the /leiloar command allowing players to start auctions with optional BIN values.
 */
public class LeiloarCommand implements CommandExecutor {

    private final OrbitLeilao plugin;

    public LeiloarCommand(OrbitLeilao plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage("Somente jogadores podem usar este comando.");
            return true;
        }
        Player player = (Player) sender;
        if (args.length == 0) {
            sender.sendMessage(command.getUsage());
            return true;
        }
        double price;
        try {
            price = Double.parseDouble(args[0].replace(",", "."));
        } catch (NumberFormatException ex) {
            sender.sendMessage("§cValor inválido.");
            return true;
        }
        Double bin = null;
        if (args.length >= 2) {
            try {
                bin = Double.parseDouble(args[1].replace(",", "."));
            } catch (NumberFormatException ex) {
                sender.sendMessage("§cBIN inválido.");
                return true;
            }
        }
        if (price <= 0) {
            sender.sendMessage("§cO preço deve ser maior que zero.");
            return true;
        }
        if (bin != null && bin <= 0) {
            sender.sendMessage("§cO BIN deve ser maior que zero.");
            return true;
        }
        plugin.getAuctionManager().createAuction(player, price, bin);
        return true;
    }
}
