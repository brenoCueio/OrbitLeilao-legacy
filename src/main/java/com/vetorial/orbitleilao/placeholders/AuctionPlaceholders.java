package com.vetorial.orbitleilao.placeholders;

import com.vetorial.orbitleilao.OrbitLeilao;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.entity.Player;

/**
 * PlaceholderAPI expansion exposing current auction state to scoreboards and chat formats.
 */
public class AuctionPlaceholders extends PlaceholderExpansion {

    private final OrbitLeilao plugin;

    public AuctionPlaceholders(OrbitLeilao plugin) {
        this.plugin = plugin;
    }

    @Override
    public String getIdentifier() {
        return "orbitleilao";
    }

    @Override
    public String getAuthor() {
        return String.join(", ", plugin.getDescription().getAuthors());
    }

    @Override
    public String getVersion() {
        return plugin.getDescription().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public boolean canRegister() {
        return true;
    }

    @Override
    public String onPlaceholderRequest(Player player, String identifier) {
        switch (identifier.toLowerCase()) {
            case "seller":
                return plugin.getAuctionManager().getSellerName();
            case "highest_bidder":
                return plugin.getAuctionManager().getHighestBidderName();
            case "current_bid":
                return plugin.getAuctionManager().getCurrentBidFormatted();
            case "time_left":
                return plugin.getAuctionManager().getTimeLeftFormatted();
            default:
                return "";
        }
    }
}
