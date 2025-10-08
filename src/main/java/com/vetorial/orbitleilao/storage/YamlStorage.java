package com.vetorial.orbitleilao.storage;

import com.vetorial.orbitleilao.OrbitLeilao;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Simple YAML backed persistence layer storing mailbox inventories per player UUID.
 */
public class YamlStorage {

    private final OrbitLeilao plugin;
    private final Map<UUID, List<ItemStack>> cache = new HashMap<>();
    private File file;
    private FileConfiguration config;

    public YamlStorage(OrbitLeilao plugin) {
        this.plugin = plugin;
    }

    public void init() {
        try {
            if (!plugin.getDataFolder().exists() && !plugin.getDataFolder().mkdirs()) {
                plugin.getLogger().warning("Could not create plugin data folder.");
            }
            file = new File(plugin.getDataFolder(), "mailbox.yml");
            if (!file.exists()) {
                file.createNewFile();
            }
            config = YamlConfiguration.loadConfiguration(file);
            cache.clear();
            for (String key : config.getKeys(false)) {
                try {
                    UUID uuid = UUID.fromString(key);
                    List<ItemStack> list = new ArrayList<>();
                    for (Object obj : config.getList(key, new ArrayList<>())) {
                        if (obj instanceof ItemStack) {
                            list.add(((ItemStack) obj).clone());
                        }
                    }
                    cache.put(uuid, list);
                } catch (IllegalArgumentException ignored) {
                    plugin.getLogger().warning("Invalid UUID in mailbox.yml: " + key);
                }
            }
        } catch (IOException ex) {
            plugin.getLogger().severe("Could not load mailbox storage: " + ex.getMessage());
        }
    }

    public synchronized void addItem(UUID player, ItemStack item) {
        List<ItemStack> list = cache.computeIfAbsent(player, key -> new ArrayList<>());
        int max = plugin.getConfig().getInt("mailbox.max-items-per-player", 54);
        if (max > 0 && list.size() >= max) {
            plugin.getLogger().warning("Mailbox for " + player + " is full, dropping item to world on next login.");
        }
        list.add(item.clone());
        save(player, list);
    }

    public synchronized List<ItemStack> takeAll(UUID player) {
        List<ItemStack> list = cache.remove(player);
        if (list == null || list.isEmpty()) {
            return new ArrayList<>();
        }
        config.set(player.toString(), null);
        saveFile();
        List<ItemStack> copy = new ArrayList<>();
        for (ItemStack stack : list) {
            copy.add(stack.clone());
        }
        return copy;
    }

    public synchronized void saveAll() {
        for (Map.Entry<UUID, List<ItemStack>> entry : cache.entrySet()) {
            save(entry.getKey(), entry.getValue());
        }
        saveFile();
    }

    private void save(UUID player, List<ItemStack> items) {
        List<ItemStack> clone = new ArrayList<>();
        for (ItemStack item : items) {
            clone.add(item.clone());
        }
        config.set(player.toString(), clone);
        saveFile();
    }

    private void saveFile() {
        try {
            config.save(file);
        } catch (IOException ex) {
            plugin.getLogger().severe("Could not save mailbox storage: " + ex.getMessage());
        }
    }
}
