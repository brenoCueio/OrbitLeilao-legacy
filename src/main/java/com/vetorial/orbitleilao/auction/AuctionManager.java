package com.vetorial.orbitleilao.auction;

import com.vetorial.orbitleilao.Messages;
import com.vetorial.orbitleilao.OrbitLeilao;
import com.vetorial.orbitleilao.storage.YamlStorage;
import net.milkbowl.vault.economy.Economy;
import net.milkbowl.vault.economy.EconomyResponse;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * Central service responsible for the entire auction life cycle.
 * <p>
 * The manager keeps track of the auction queue, applies configuration driven
 * rules (fees, increments, cooldowns) and bridges the domain logic with
 * Bukkit, Vault and the mailbox storage.
 */
public class AuctionManager {

    private final OrbitLeilao plugin;
    private final Economy economy;
    private final Messages messages;
    private final YamlStorage storage;

    private final Deque<AuctionRequest> queue = new ArrayDeque<>();
    private final Map<UUID, Long> cooldowns = new HashMap<>();

    private AuctionSession current;

    // configuration
    private int baseSeconds;
    private int extendSeconds;
    private String extendMode;
    private double startFeePercent;
    private double sellTaxPercent;
    private String incrementMode;
    private double incrementFixed;
    private double incrementPercent;
    private boolean allowSelfBid;
    private boolean binEnabled;
    private int cooldownSeconds;
    private boolean antiSnipeEnabled;
    private int antiSnipeThreshold;
    private int antiSnipeExtra;

    private int guiSize;
    private int guiSlotItem;
    private int guiSlotInfo;
    private int guiSlotTime;
    private Material fillerMaterial;
    private Sound soundOpen;
    private Sound soundBid;
    private Sound soundEnd;

    public AuctionManager(OrbitLeilao plugin, YamlStorage storage) {
        this.plugin = plugin;
        this.economy = plugin.getEconomy();
        this.messages = plugin.getMessages();
        this.storage = storage;
        reload();
    }

    public void reload() {
        baseSeconds = plugin.getConfig().getInt("auction.base-seconds", 60);
        extendSeconds = plugin.getConfig().getInt("auction.bid-extend-seconds", 30);
        extendMode = plugin.getConfig().getString("auction.extend-mode", "reset");
        startFeePercent = plugin.getConfig().getDouble("auction.start-fee-percent", 0.0D);
        sellTaxPercent = plugin.getConfig().getDouble("auction.sell-tax-percent", 0.0D);
        ConfigurationSection increment = plugin.getConfig().getConfigurationSection("auction.increment");
        if (increment != null) {
            incrementMode = increment.getString("mode", "fixed");
            incrementFixed = increment.getDouble("fixed", 1.0D);
            incrementPercent = increment.getDouble("percent", 5.0D);
        } else {
            incrementMode = "fixed";
            incrementFixed = 1.0D;
            incrementPercent = 5.0D;
        }
        allowSelfBid = plugin.getConfig().getBoolean("auction.allow-self-bid", false);
        binEnabled = plugin.getConfig().getBoolean("auction.bin-enabled", true);
        cooldownSeconds = plugin.getConfig().getInt("auction.cooldown-seconds", 30);
        ConfigurationSection anti = plugin.getConfig().getConfigurationSection("auction.anti-snipe");
        if (anti != null) {
            antiSnipeEnabled = anti.getBoolean("enabled", false);
            antiSnipeThreshold = anti.getInt("threshold", 10);
            antiSnipeExtra = anti.getInt("extra", 10);
        } else {
            antiSnipeEnabled = false;
            antiSnipeThreshold = 10;
            antiSnipeExtra = 10;
        }

        ConfigurationSection gui = plugin.getConfig().getConfigurationSection("auction.gui");
        if (gui != null) {
            guiSize = gui.getInt("size", 27);
            guiSlotItem = gui.getInt("slots.item", 13);
            guiSlotInfo = gui.getInt("slots.info", 11);
            guiSlotTime = gui.getInt("slots.time", 15);
            fillerMaterial = parseMaterial(gui.getString("filler-item", "STAINED_GLASS_PANE"));
        } else {
            guiSize = 27;
            guiSlotItem = 13;
            guiSlotInfo = 11;
            guiSlotTime = 15;
            fillerMaterial = Material.STAINED_GLASS_PANE;
        }
        soundOpen = parseSound(plugin.getConfig().getString("auction.sounds.open", "CLICK"));
        soundBid = parseSound(plugin.getConfig().getString("auction.sounds.bid", "ORB_PICKUP"));
        soundEnd = parseSound(plugin.getConfig().getString("auction.sounds.end", "LEVEL_UP"));
    }

    public void shutdown() {
        if (!queue.isEmpty()) {
            for (AuctionRequest request : queue) {
                storage.addItem(request.getSeller(), request.getItem());
            }
            queue.clear();
        }
        if (current != null) {
            current.cancel(false);
            current = null;
        }
    }

    /**
     * Attempts to create a new auction from the item the player is currently holding.
     * Handles cooldowns, BIN validation, economic fees and queueing when another auction is running.
     *
     * @param player   the seller starting the auction
     * @param price    the starting bid price
     * @param binPrice optional buy-it-now price (null when absent)
     * @return {@code true} when the auction was accepted (either started or queued)
     */
    public boolean createAuction(Player player, double price, Double binPrice) {
        if (cooldownSeconds > 0) {
            long now = System.currentTimeMillis();
            long next = cooldowns.getOrDefault(player.getUniqueId(), 0L);
            if (next > now) {
                long remaining = TimeUnit.MILLISECONDS.toSeconds(next - now);
                player.sendMessage(Messages.colorize(plugin.getConfig().getString("messages.cooldown", "&cAguarde {seconds}s para iniciar outro leilão.")
                        .replace("{seconds}", String.valueOf(remaining))));
                return false;
            }
        }
        ItemStack inHand = player.getItemInHand();
        if (inHand == null || inHand.getType() == Material.AIR) {
            player.sendMessage(Messages.colorize(plugin.getConfig().getString("messages.no-item", "&cSegure um item na mão.")));
            return false;
        }
        if (!binEnabled && binPrice != null) {
            player.sendMessage(Messages.colorize(plugin.getConfig().getString("messages.bin-disabled", "&cBIN está desabilitado.")));
            return false;
        }
        if (binPrice != null && binPrice < price) {
            player.sendMessage(Messages.colorize(plugin.getConfig().getString("messages.bin-less-than-price", "&cO BIN deve ser maior que o lance inicial.")));
            return false;
        }
        double fee = price * startFeePercent / 100.0D;
        if (fee > 0) {
            EconomyResponse response = economy.withdrawPlayer(player, fee);
            if (!response.transactionSuccess()) {
                player.sendMessage(Messages.colorize(plugin.getConfig().getString("messages.not-enough-money", "&cVocê não tem dinheiro suficiente.")));
                return false;
            }
            messages.send(player, "fee-charged", messages.placeholders("amount", plugin.formatCurrency(fee)));
        }
        ItemStack clone = inHand.clone();
        player.setItemInHand(null);
        player.updateInventory();
        AuctionRequest request = new AuctionRequest(player.getUniqueId(), player.getName(), clone, price, binPrice);
        if (current == null) {
            startAuction(request);
        } else {
            queue.offer(request);
            player.sendMessage(Messages.colorize(plugin.getConfig().getString("messages.auction-queued", "&eSeu leilão foi adicionado à fila.")));
        }
        if (cooldownSeconds > 0) {
            cooldowns.put(player.getUniqueId(), System.currentTimeMillis() + cooldownSeconds * 1000L);
        }
        return true;
    }

    /**
     * Places a bid in the current auction, validating ownership, minimum increment and vault balance.
     */
    public boolean placeBid(Player player, double amount) {
        if (current == null) {
            player.sendMessage(Messages.colorize(plugin.getConfig().getString("messages.no-auction", "&cNão há leilões ativos.")));
            return false;
        }
        if (current.getSeller().equals(player.getUniqueId()) && !allowSelfBid) {
            player.sendMessage(Messages.colorize(plugin.getConfig().getString("messages.cannot-bid-own", "&cVocê não pode dar lance no seu próprio leilão.")));
            return false;
        }
        return current.placeBid(player, amount);
    }

    /**
     * Executes a buy-it-now action when BIN is available for the running auction.
     */
    public boolean buyNow(Player player) {
        if (current == null) {
            player.sendMessage(Messages.colorize(plugin.getConfig().getString("messages.no-auction", "&cNão há leilões ativos.")));
            return false;
        }
        if (current.getSeller().equals(player.getUniqueId()) && !allowSelfBid) {
            player.sendMessage(Messages.colorize(plugin.getConfig().getString("messages.cannot-bid-own", "&cVocê não pode comprar seu próprio leilão.")));
            return false;
        }
        if (!current.isBinAvailable()) {
            player.sendMessage(Messages.colorize(plugin.getConfig().getString("messages.bin-not-available", "&cBIN não disponível.")));
            return false;
        }
        return current.buyNow(player);
    }

    /**
     * Cancels the running auction, returning the item to the seller and refunding bidders.
     *
     * @param staff    the sender requesting the cancellation (player or console)
     * @param announce whether a broadcast message should be sent
     */
    public void cancelCurrent(CommandSender staff, boolean announce) {
        if (current == null) {
            staff.sendMessage(Messages.colorize(plugin.getConfig().getString("messages.no-auction", "&cNão há leilões ativos.")));
            return;
        }
        current.cancel(announce);
        staff.sendMessage(Messages.colorize(plugin.getConfig().getString("messages.auction-cancelled", "&aLeilão cancelado.")));
    }

    private void startAuction(AuctionRequest request) {
        current = new AuctionSession(this, request);
        current.start();
    }

    public void handleAuctionEnd(AuctionSession session, AuctionResult result) {
        if (current != session) {
            return;
        }
        if (result.isCancelled()) {
            storage.addItem(result.getSeller(), result.getItem());
            if (result.shouldAnnounce()) {
                messages.broadcast("auction-cancelled-broadcast", messages.placeholders(
                        "player", result.getSellerName()));
                if (soundEnd != null) {
                    playSound(soundEnd);
                }
            }
        } else if (result.getWinner() != null) {
            double payout = result.getWinningBid();
            double tax = payout * sellTaxPercent / 100.0D;
            double sellerReceives = Math.max(0, payout - tax);
            economy.depositPlayer(Bukkit.getOfflinePlayer(result.getSeller()), sellerReceives);
            storage.addItem(result.getWinner(), result.getItem());
            messages.broadcast("auction-ended-sold", messages.placeholders(
                    "winner", result.getWinnerName(),
                    "price", plugin.formatCurrency(result.getWinningBid()),
                    "player", result.getSellerName(),
                    "cur", ""));
            if (soundEnd != null) {
                playSound(soundEnd);
            }
        } else {
            storage.addItem(result.getSeller(), result.getItem());
            messages.broadcast("auction-ended-unsold", messages.placeholders(
                    "player", result.getSellerName()));
            if (soundEnd != null) {
                playSound(soundEnd);
            }
        }
        current = null;
        if (!queue.isEmpty()) {
            startAuction(queue.poll());
        }
    }

    public Optional<AuctionSession> getCurrent() {
        return Optional.ofNullable(current);
    }

    public Deque<AuctionRequest> getQueue() {
        return queue;
    }

    public int getBaseSeconds() {
        return baseSeconds;
    }

    public int getExtendSeconds() {
        return extendSeconds;
    }

    public String getExtendMode() {
        return extendMode;
    }

    public double getStartFeePercent() {
        return startFeePercent;
    }

    public double getSellTaxPercent() {
        return sellTaxPercent;
    }

    public String getIncrementMode() {
        return incrementMode;
    }

    public double getIncrementFixed() {
        return incrementFixed;
    }

    public double getIncrementPercent() {
        return incrementPercent;
    }

    public boolean isAllowSelfBid() {
        return allowSelfBid;
    }

    public boolean isBinEnabled() {
        return binEnabled;
    }

    public boolean isAntiSnipeEnabled() {
        return antiSnipeEnabled;
    }

    public int getAntiSnipeThreshold() {
        return antiSnipeThreshold;
    }

    public int getAntiSnipeExtra() {
        return antiSnipeExtra;
    }

    public int getGuiSize() {
        return guiSize;
    }

    public int getGuiSlotItem() {
        return guiSlotItem;
    }

    public int getGuiSlotInfo() {
        return guiSlotInfo;
    }

    public int getGuiSlotTime() {
        return guiSlotTime;
    }

    public Material getFillerMaterial() {
        return fillerMaterial;
    }

    public Sound getSoundOpen() {
        return soundOpen;
    }

    public Sound getSoundBid() {
        return soundBid;
    }

    public Sound getSoundEnd() {
        return soundEnd;
    }

    public void playSound(Sound sound) {
        if (sound == null) {
            return;
        }
        Bukkit.getOnlinePlayers().forEach(player -> player.playSound(player.getLocation(), sound, 1.0f, 1.0f));
    }

    private Material parseMaterial(String name) {
        if (name == null) {
            return Material.STAINED_GLASS_PANE;
        }
        Material material = Material.matchMaterial(name.toUpperCase(Locale.ROOT));
        return material != null ? material : Material.STAINED_GLASS_PANE;
    }

    private Sound parseSound(String name) {
        if (name == null) {
            return null;
        }
        try {
            return Sound.valueOf(name.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            plugin.getLogger().warning("Invalid sound name in config: " + name);
            return null;
        }
    }

    /**
     * Builds the GUI showing the running auction for the given viewer.
     */
    public Inventory createAuctionInventory(Player viewer) {
        Inventory inventory = Bukkit.createInventory((InventoryHolder) null, guiSize,
                Messages.colorize(plugin.getConfig().getString("auction.gui.title", "&dLeilão em Andamento")));
        ItemStack filler = new ItemStack(fillerMaterial, 1);
        ItemMeta fillerMeta = filler.getItemMeta();
        if (fillerMeta != null) {
            fillerMeta.setDisplayName(" ");
            filler.setItemMeta(fillerMeta);
        }
        for (int i = 0; i < inventory.getSize(); i++) {
            inventory.setItem(i, filler.clone());
        }
        getCurrent().ifPresent(session -> {
            inventory.setItem(guiSlotItem, session.getDisplayItem());
            inventory.setItem(guiSlotInfo, session.createInfoItem(viewer));
            inventory.setItem(guiSlotTime, session.createTimeItem());
        });
        if (soundOpen != null) {
            viewer.playSound(viewer.getLocation(), soundOpen, 1.0f, 1.0f);
        }
        return inventory;
    }

    /**
     * Builds the GUI displaying the current auction summary and pending queue.
     */
    public Inventory createQueueInventory(Player viewer) {
        Inventory inventory = Bukkit.createInventory((InventoryHolder) null, Math.max(27, queue.size() > 9 ? 54 : 27),
                Messages.colorize(plugin.getConfig().getString("auction.queue.title", "&dFila de Leilões")));
        ItemStack filler = new ItemStack(fillerMaterial, 1);
        ItemMeta fillerMeta = filler.getItemMeta();
        if (fillerMeta != null) {
            fillerMeta.setDisplayName(" ");
            filler.setItemMeta(fillerMeta);
        }
        for (int i = 0; i < inventory.getSize(); i++) {
            inventory.setItem(i, filler.clone());
        }
        int index = 0;
        if (current != null) {
            ItemStack currentInfo = current.createInfoItem(viewer);
            ItemMeta meta = currentInfo.getItemMeta();
            meta.setDisplayName(Messages.colorize("&aLeilão Atual"));
            currentInfo.setItemMeta(meta);
            inventory.setItem(index++, currentInfo);
        }
        for (AuctionRequest request : queue) {
            ItemStack stack = request.getItem().clone();
            ItemMeta meta = stack.getItemMeta();
            if (meta == null) {
                meta = Bukkit.getItemFactory().getItemMeta(stack.getType());
            }
            List<String> lore = new ArrayList<>();
            lore.add(Messages.colorize("&7Vendedor: &f" + request.getSellerName()));
            lore.add(Messages.colorize("&7Preço Inicial: &f" + plugin.formatCurrency(request.getStartingPrice())));
            if (request.getBinPrice() != null) {
                lore.add(Messages.colorize("&7BIN: &f" + plugin.formatCurrency(request.getBinPrice())));
            }
            if (meta != null) {
                meta.setLore(lore);
                stack.setItemMeta(meta);
            }
            inventory.setItem(index++, stack);
            if (index >= inventory.getSize()) {
                break;
            }
        }
        if (soundOpen != null) {
            viewer.playSound(viewer.getLocation(), soundOpen, 1.0f, 1.0f);
        }
        return inventory;
    }

    double getMinimumIncrement(double currentBid) {
        if ("percent".equalsIgnoreCase(incrementMode)) {
            return currentBid * (incrementPercent / 100.0D);
        }
        return incrementFixed;
    }

    void broadcastStart(AuctionSession session) {
        messages.broadcast(session.hasBinPrice() ? "auction-started-bin" : "auction-started",
                messages.placeholders(
                        "player", session.getSellerName(),
                        "price", plugin.formatCurrency(session.getCurrentBid()),
                        "bin", session.hasBinPrice() ? plugin.formatCurrency(session.getBinPrice()) : "",
                        "cur", ""));
    }

    void broadcastBid(AuctionSession session, Player bidder) {
        messages.broadcast("bid-accepted", messages.placeholders(
                "player", bidder.getName(),
                "bid", plugin.formatCurrency(session.getCurrentBid()),
                "cur", ""));
        if (soundBid != null) {
            playSound(soundBid);
        }
    }

    void broadcastBinPurchase(AuctionSession session, Player buyer) {
        messages.broadcast("bin-purchased", messages.placeholders(
                "buyer", buyer.getName(),
                "bin", plugin.formatCurrency(session.getCurrentBid()),
                "cur", ""));
        if (soundEnd != null) {
            playSound(soundEnd);
        }
    }

    public void openMailbox(Player player) {
        List<ItemStack> items = storage.takeAll(player.getUniqueId());
        if (items.isEmpty()) {
            player.sendMessage(Messages.colorize(plugin.getConfig().getString("messages.mailbox-empty", "&eSeu correio está vazio.")));
            return;
        }
        for (ItemStack item : items) {
            Map<Integer, ItemStack> leftover = player.getInventory().addItem(item);
            leftover.values().forEach(remaining -> player.getWorld().dropItemNaturally(player.getLocation(), remaining));
        }
        player.sendMessage(Messages.colorize(plugin.getConfig().getString("messages.mailbox-withdraw", "&aItens retirados do correio.")));
    }

    public String getTimeLeftFormatted() {
        if (current == null) {
            return plugin.getConfig().getString("messages.no-time", "00:00");
        }
        long seconds = current.getTimeLeftSeconds();
        long minutes = seconds / 60;
        long sec = seconds % 60;
        return String.format(Locale.US, "%02d:%02d", minutes, sec);
    }

    public String getCurrentBidFormatted() {
        if (current == null) {
            return plugin.formatCurrency(0);
        }
        return plugin.formatCurrency(current.getCurrentBid());
    }

    public String getSellerName() {
        if (current == null) {
            return "";
        }
        return current.getSellerName();
    }

    public String getHighestBidderName() {
        if (current == null || current.getHighestBidderName() == null) {
            return "";
        }
        return current.getHighestBidderName();
    }

    public ItemStack getCurrentItemStack() {
        if (current == null) {
            return null;
        }
        return current.getItem();
    }

    public void queueReturnItem(UUID player, ItemStack itemStack) {
        storage.addItem(player, itemStack);
    }

    public void refund(UUID player, double amount) {
        if (amount <= 0) {
            return;
        }
        economy.depositPlayer(Bukkit.getOfflinePlayer(player), amount);
    }

    public void startNextFromQueue() {
        if (current == null && !queue.isEmpty()) {
            startAuction(queue.poll());
        }
    }

    public YamlStorage getStorage() {
        return storage;
    }

    public OrbitLeilao getPlugin() {
        return plugin;
    }
}
