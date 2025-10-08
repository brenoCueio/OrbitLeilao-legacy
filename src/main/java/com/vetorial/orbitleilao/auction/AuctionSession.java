package com.vetorial.orbitleilao.auction;

import com.vetorial.orbitleilao.Messages;
import com.vetorial.orbitleilao.OrbitLeilao;
import net.milkbowl.vault.economy.Economy;
import net.milkbowl.vault.economy.EconomyResponse;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Represents a running auction instance, tracking timing, bidders and Vault transactions.
 */
public class AuctionSession {

    private final AuctionManager manager;
    private final OrbitLeilao plugin;
    private final Economy economy;
    private final AuctionRequest request;
    private final ItemStack item;
    private final UUID seller;
    private final String sellerName;
    private final Double binPrice;

    private UUID highestBidder;
    private String highestBidderName;
    private double currentBid;
    private double reservedAmount;
    private long secondsLeft;
    private boolean ended;
    private BukkitRunnable task;

    public AuctionSession(AuctionManager manager, AuctionRequest request) {
        this.manager = manager;
        this.plugin = manager.getPlugin();
        this.economy = plugin.getEconomy();
        this.request = request;
        this.item = request.getItem();
        this.seller = request.getSeller();
        this.sellerName = request.getSellerName();
        this.binPrice = request.getBinPrice();
        this.currentBid = request.getStartingPrice();
    }

    public void start() {
        secondsLeft = manager.getBaseSeconds();
        ended = false;
        task = new BukkitRunnable() {
            @Override
            public void run() {
                if (secondsLeft <= 0) {
                    finish(false);
                    cancel();
                    return;
                }
                secondsLeft--;
            }
        };
        task.runTaskTimer(plugin, 20L, 20L);
        manager.broadcastStart(this);
    }

    public boolean placeBid(Player player, double amount) {
        if (ended) {
            return false;
        }
        double minimum;
        if (highestBidder == null) {
            minimum = request.getStartingPrice();
        } else {
            minimum = currentBid + manager.getMinimumIncrement(currentBid);
        }
        if (amount < minimum) {
            player.sendMessage(Messages.colorize(plugin.getConfig().getString("messages.bid-too-low", "&cLance mínimo: {amount}")
                    .replace("{amount}", plugin.formatCurrency(minimum))));
            return false;
        }
        boolean sameBidder = highestBidder != null && highestBidder.equals(player.getUniqueId());
        double toWithdraw = amount;
        if (sameBidder) {
            double difference = amount - currentBid;
            if (difference <= 0) {
                player.sendMessage(Messages.colorize(plugin.getConfig().getString("messages.bid-too-low", "&cLance mínimo: {amount}")
                        .replace("{amount}", plugin.formatCurrency(minimum))));
                return false;
            }
            toWithdraw = difference;
        }
        EconomyResponse response = economy.withdrawPlayer(player, toWithdraw);
        if (!response.transactionSuccess()) {
            player.sendMessage(Messages.colorize(plugin.getConfig().getString("messages.not-enough-money", "&cVocê não tem dinheiro suficiente.")));
            return false;
        }
        if (highestBidder != null && !sameBidder) {
            manager.refund(highestBidder, reservedAmount);
        }
        highestBidder = player.getUniqueId();
        highestBidderName = player.getName();
        reservedAmount = sameBidder ? reservedAmount + toWithdraw : amount;
        currentBid = amount;
        adjustTimerForBid();
        manager.broadcastBid(this, player);
        return true;
    }

    public boolean buyNow(Player player) {
        if (ended || binPrice == null) {
            return false;
        }
        double required = binPrice;
        if (highestBidder != null && highestBidder.equals(player.getUniqueId())) {
            required = binPrice - reservedAmount;
        }
        if (required > 0) {
            EconomyResponse response = economy.withdrawPlayer(player, required);
            if (!response.transactionSuccess()) {
                player.sendMessage(Messages.colorize(plugin.getConfig().getString("messages.not-enough-money", "&cVocê não tem dinheiro suficiente.")));
                return false;
            }
        }
        if (highestBidder != null && !highestBidder.equals(player.getUniqueId())) {
            manager.refund(highestBidder, reservedAmount);
        }
        highestBidder = player.getUniqueId();
        highestBidderName = player.getName();
        reservedAmount = binPrice;
        currentBid = binPrice;
        manager.broadcastBinPurchase(this, player);
        finish(false);
        return true;
    }

    private void adjustTimerForBid() {
        boolean inSnipeWindow = manager.isAntiSnipeEnabled() && secondsLeft <= manager.getAntiSnipeThreshold();
        if ("reset".equalsIgnoreCase(manager.getExtendMode())) {
            secondsLeft = manager.getBaseSeconds();
        } else {
            secondsLeft += manager.getExtendSeconds();
        }
        if (inSnipeWindow) {
            secondsLeft += manager.getAntiSnipeExtra();
        }
    }

    private void finish(boolean cancelled) {
        if (ended) {
            return;
        }
        ended = true;
        if (task != null) {
            task.cancel();
        }
        if (cancelled) {
            if (highestBidder != null) {
                manager.refund(highestBidder, reservedAmount);
            }
            manager.handleAuctionEnd(this, new AuctionResult(seller, sellerName, item.clone(), null, null, 0, true, true));
            return;
        }
        if (secondsLeft <= 0 && highestBidder == null) {
            manager.handleAuctionEnd(this, new AuctionResult(seller, sellerName, item.clone(), null, null, 0, false, true));
            return;
        }
        if (highestBidder == null) {
            manager.handleAuctionEnd(this, new AuctionResult(seller, sellerName, item.clone(), null, null, 0, false, true));
        } else {
            manager.handleAuctionEnd(this, new AuctionResult(seller, sellerName, item.clone(), highestBidder, highestBidderName, currentBid, false, true));
        }
    }

    public void cancel(boolean announce) {
        if (ended) {
            return;
        }
        ended = true;
        if (task != null) {
            task.cancel();
        }
        if (highestBidder != null) {
            manager.refund(highestBidder, reservedAmount);
        }
        manager.handleAuctionEnd(this, new AuctionResult(seller, sellerName, item.clone(), null, null, 0, true, announce));
    }

    public ItemStack getDisplayItem() {
        return item.clone();
    }

    public ItemStack createInfoItem(Player viewer) {
        ItemStack info = new ItemStack(Material.BOOK_AND_QUILL);
        ItemMeta meta = info.getItemMeta();
        meta.setDisplayName(Messages.colorize("&dInformações do Leilão"));
        List<String> lore = new ArrayList<>();
        lore.add(Messages.colorize("&7Vendedor: &f" + sellerName));
        lore.add(Messages.colorize("&7Lance Atual: &f" + plugin.formatCurrency(currentBid)));
        if (highestBidderName != null) {
            lore.add(Messages.colorize("&7Maior Lance: &f" + highestBidderName));
        } else {
            lore.add(Messages.colorize("&7Maior Lance: &fNenhum"));
        }
        lore.add(Messages.colorize("&7Início: &f" + plugin.formatCurrency(request.getStartingPrice())));
        if (binPrice != null) {
            lore.add(Messages.colorize("&7BIN: &f" + plugin.formatCurrency(binPrice)));
        }
        meta.setLore(lore);
        info.setItemMeta(meta);
        return info;
    }

    public ItemStack createTimeItem() {
        ItemStack time = new ItemStack(Material.WATCH);
        ItemMeta meta = time.getItemMeta();
        meta.setDisplayName(Messages.colorize("&dTempo Restante"));
        List<String> lore = new ArrayList<>();
        long minutes = secondsLeft / 60;
        long seconds = secondsLeft % 60;
        lore.add(Messages.colorize(String.format(Locale.US, "&f%02d:%02d", minutes, seconds)));
        meta.setLore(lore);
        time.setItemMeta(meta);
        return time;
    }

    public ItemStack getItem() {
        return item.clone();
    }

    public UUID getSeller() {
        return seller;
    }

    public String getSellerName() {
        return sellerName;
    }

    public Double getBinPrice() {
        return binPrice;
    }

    public boolean hasBinPrice() {
        return binPrice != null;
    }

    public boolean isBinAvailable() {
        return binPrice != null && !ended;
    }

    public double getCurrentBid() {
        return currentBid;
    }

    public String getHighestBidderName() {
        return highestBidderName;
    }

    public long getTimeLeftSeconds() {
        return Math.max(0, secondsLeft);
    }
}
