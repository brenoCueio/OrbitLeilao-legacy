package com.vetorial.orbitleilao.auction;

import org.bukkit.inventory.ItemStack;

import java.util.UUID;

/**
 * Immutable snapshot representing a seller waiting for their turn in the auction queue.
 */
public class AuctionRequest {
    private final UUID seller;
    private final String sellerName;
    private final ItemStack item;
    private final double startingPrice;
    private final Double binPrice;

    public AuctionRequest(UUID seller, String sellerName, ItemStack item, double startingPrice, Double binPrice) {
        this.seller = seller;
        this.sellerName = sellerName;
        this.item = item;
        this.startingPrice = startingPrice;
        this.binPrice = binPrice;
    }

    public UUID getSeller() {
        return seller;
    }

    public String getSellerName() {
        return sellerName;
    }

    public ItemStack getItem() {
        return item.clone();
    }

    public double getStartingPrice() {
        return startingPrice;
    }

    public Double getBinPrice() {
        return binPrice;
    }
}
