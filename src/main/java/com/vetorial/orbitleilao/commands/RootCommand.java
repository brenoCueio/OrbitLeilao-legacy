package com.vetorial.orbitleilao.commands;

import com.vetorial.orbitleilao.Messages;
import com.vetorial.orbitleilao.OrbitLeilao;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Implements /orbitleilao administrative utilities such as reload and mailbox withdrawal.
 */
public class RootCommand implements CommandExecutor, TabCompleter {

    private final OrbitLeilao plugin;

    public RootCommand(OrbitLeilao plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            sender.sendMessage(Messages.colorize("&dOrbitLeilao v" + plugin.getDescription().getVersion()));
            sender.sendMessage(Messages.colorize("&7Use /orbitleilao sacar ou /orbitleilao reload"));
            return true;
        }
        if (args[0].equalsIgnoreCase("reload")) {
            if (!sender.hasPermission("orbitleilao.admin.reload")) {
                sender.sendMessage(Messages.colorize("&cVocê não tem permissão."));
                return true;
            }
            plugin.reload();
            sender.sendMessage(Messages.colorize("&aConfigurações recarregadas."));
            return true;
        }
        if (args[0].equalsIgnoreCase("sacar")) {
            if (!(sender instanceof Player)) {
                sender.sendMessage(Messages.colorize("&cApenas jogadores podem sacar itens."));
                return true;
            }
            Player player = (Player) sender;
            plugin.getAuctionManager().openMailbox(player);
            return true;
        }
        sender.sendMessage(Messages.colorize("&cUso: /orbitleilao <sacar|reload>"));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            List<String> options = new ArrayList<>(Arrays.asList("reload", "sacar"));
            options.removeIf(option -> !option.startsWith(args[0].toLowerCase()));
            return options;
        }
        return Collections.emptyList();
    }
}
