package com.vetorial.orbitleilao;

import com.vetorial.orbitleilao.auction.AuctionManager;
import com.vetorial.orbitleilao.commands.BidCommand;
import com.vetorial.orbitleilao.commands.CancelCommand;
import com.vetorial.orbitleilao.commands.LeilaoCommand;
import com.vetorial.orbitleilao.commands.LeiloarCommand;
import com.vetorial.orbitleilao.commands.ListGuiCommand;
import com.vetorial.orbitleilao.commands.RootCommand;
import com.vetorial.orbitleilao.listeners.AuctionListener;
import com.vetorial.orbitleilao.placeholders.AuctionPlaceholders;
import com.vetorial.orbitleilao.storage.YamlStorage;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.text.DecimalFormat;

/**
 * Main plugin entry point. Responsible for wiring services, loading configuration files
 * and exposing shared utilities such as the Vault economy handle and formatted currency helpers.
 */
public class OrbitLeilao extends JavaPlugin {

    private static OrbitLeilao instance;

    private Economy economy;
    private AuctionManager auctionManager;
    private Messages messages;
    private YamlStorage storage;
    private AuctionPlaceholders placeholders;
    private String currencySymbol;
    private DecimalFormat currencyFormat;

    public static OrbitLeilao getInstance() {
        return instance;
    }

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();
        this.currencySymbol = getConfig().getString("auction.currency-symbol", "$ ");
        this.currencyFormat = new DecimalFormat(getConfig().getString("auction.currency-format", "#,##0.00"));

        this.messages = new Messages(this);
        this.messages.load();

        this.storage = new YamlStorage(this);
        this.storage.init();

        if (!setupEconomy()) {
            getLogger().severe("Vault economy provider not found. Disabling plugin.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        this.auctionManager = new AuctionManager(this, storage);

        registerCommands();
        getServer().getPluginManager().registerEvents(new AuctionListener(this), this);

        if (Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            this.placeholders = new AuctionPlaceholders(this);
            this.placeholders.register();
        }

        getLogger().info("OrbitLeilao enabled.");
    }

    @Override
    public void onDisable() {
        if (auctionManager != null) {
            auctionManager.shutdown();
        }
        if (placeholders != null) {
            placeholders.unregister();
        }
        if (storage != null) {
            storage.saveAll();
        }
        instance = null;
    }

    public void reload() {
        reloadConfig();
        this.currencySymbol = getConfig().getString("auction.currency-symbol", "$ ");
        this.currencyFormat = new DecimalFormat(getConfig().getString("auction.currency-format", "#,##0.00"));
        messages.load();
        storage.init();
        if (auctionManager != null) {
            auctionManager.reload();
        }
    }

    private boolean setupEconomy() {
        if (getServer().getPluginManager().getPlugin("Vault") == null) {
            return false;
        }
        RegisteredServiceProvider<Economy> provider = getServer().getServicesManager().getRegistration(Economy.class);
        if (provider == null) {
            return false;
        }
        economy = provider.getProvider();
        return economy != null;
    }

    private void registerCommands() {
        PluginCommand leiloar = getCommand("leiloar");
        if (leiloar != null) {
            leiloar.setExecutor(new LeiloarCommand(this));
        }
        PluginCommand lance = getCommand("lance");
        if (lance != null) {
            lance.setExecutor(new BidCommand(this));
        }
        PluginCommand leilao = getCommand("leilao");
        if (leilao != null) {
            leilao.setExecutor(new LeilaoCommand(this));
        }
        PluginCommand leiloes = getCommand("leiloes");
        if (leiloes != null) {
            leiloes.setExecutor(new ListGuiCommand(this));
        }
        PluginCommand cancelar = getCommand("cancelarleilao");
        if (cancelar != null) {
            cancelar.setExecutor(new CancelCommand(this));
        }
        PluginCommand root = getCommand("orbitleilao");
        if (root != null) {
            RootCommand rootCommand = new RootCommand(this);
            root.setExecutor(rootCommand);
            root.setTabCompleter(rootCommand);
        }
    }

    public Economy getEconomy() {
        return economy;
    }

    public AuctionManager getAuctionManager() {
        return auctionManager;
    }

    public Messages getMessages() {
        return messages;
    }

    public YamlStorage getStorage() {
        return storage;
    }

    public AuctionPlaceholders getPlaceholders() {
        return placeholders;
    }

    public String formatCurrency(double amount) {
        return currencySymbol + currencyFormat.format(amount);
    }

    public FileConfiguration getYamlConfiguration(File file) {
        YamlConfiguration configuration = new YamlConfiguration();
        try {
            configuration.load(file);
        } catch (IOException | InvalidConfigurationException e) {
            getLogger().severe("Could not load configuration file " + file.getName());
        }
        return configuration;
    }
}
