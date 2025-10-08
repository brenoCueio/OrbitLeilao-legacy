package com.vetorial.orbitleilao.auction;

import org.bukkit.inventory.ItemStack;

import java.util.UUID;

/**
 * Data transfer object describing how an auction concluded so the manager can process payouts.
 */
public class AuctionResult {
    private final UUID seller;
    private final String sellerName;
    private final ItemStack item;
    private final UUID winner;
    private final String winnerName;
    private final double winningBid;
    private final boolean cancelled;
    private final boolean announce;

    public AuctionResult(UUID seller, String sellerName, ItemStack item, UUID winner, String winnerName, double winningBid, boolean cancelled, boolean announce) {
        this.seller = seller;
        this.sellerName = sellerName;
        this.item = item;
        this.winner = winner;
        this.winnerName = winnerName;
        this.winningBid = winningBid;
        this.cancelled = cancelled;
        this.announce = announce;
    }

    public UUID getSeller() {
        return seller;
    }

    public String getSellerName() {
        return sellerName;
    }

    public ItemStack getItem() {
        return item;
    }

    public UUID getWinner() {
        return winner;
    }

    public String getWinnerName() {
        return winnerName;
    }

    public double getWinningBid() {
        return winningBid;
    }

    public boolean isCancelled() {
        return cancelled;
    }

    public boolean shouldAnnounce() {
        return announce;
    }
}
