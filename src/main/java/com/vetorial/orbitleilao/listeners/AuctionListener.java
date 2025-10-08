package com.vetorial.orbitleilao.listeners;

import com.vetorial.orbitleilao.Messages;
import com.vetorial.orbitleilao.OrbitLeilao;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;

/**
 * Prevents players from manipulating the auction GUI inventories.
 */
public class AuctionListener implements Listener {

    private final OrbitLeilao plugin;

    public AuctionListener(OrbitLeilao plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        Inventory inventory = event.getInventory();
        if (inventory == null || event.getView() == null) {
            return;
        }
        String title = Messages.colorize(plugin.getConfig().getString("auction.gui.title", "&dLeilão em Andamento"));
        String queueTitle = Messages.colorize(plugin.getConfig().getString("auction.queue.title", "&dFila de Leilões"));
        String viewTitle = event.getView().getTitle();
        if (viewTitle.equals(title) || viewTitle.equals(queueTitle)) {
            event.setCancelled(true);
        }
    }
}
