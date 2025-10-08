package com.vetorial.orbitleilao;

import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;

import java.io.File;
import java.util.HashMap;
import java.util.Map;

/**
 * Helper responsible for loading and formatting configurable message strings.
 * Centralises placeholder replacement and colour translation for consistent output.
 */
public class Messages {
    private final OrbitLeilao plugin;
    private FileConfiguration config;

    public Messages(OrbitLeilao plugin) {
        this.plugin = plugin;
    }

    public void load() {
        File file = new File(plugin.getDataFolder(), "messages.yml");
        if (!file.exists()) {
            plugin.saveResource("messages.yml", false);
        }
        config = plugin.getYamlConfiguration(file);
    }

    public String getRaw(String key) {
        return config.getString(key, "");
    }

    public String get(String key) {
        return colorize(getRaw(key));
    }

    public void send(CommandSender sender, String key, Map<String, String> placeholders) {
        String message = get(key);
        if (message.isEmpty()) {
            return;
        }
        if (placeholders != null) {
            for (Map.Entry<String, String> entry : placeholders.entrySet()) {
                message = message.replace("{" + entry.getKey() + "}", entry.getValue());
            }
        }
        sender.sendMessage(message);
    }

    public void broadcast(String key, Map<String, String> placeholders) {
        String prefix = plugin.getConfig().getString("auction.broadcast-prefix", "");
        if (prefix != null && !prefix.isEmpty()) {
            prefix = colorize(prefix) + " ";
        } else {
            prefix = "";
        }
        String message = get(key);
        if (message.isEmpty()) {
            return;
        }
        if (placeholders != null) {
            for (Map.Entry<String, String> entry : placeholders.entrySet()) {
                message = message.replace("{" + entry.getKey() + "}", entry.getValue());
            }
        }
        final String formatted = prefix + message;
        plugin.getServer().getOnlinePlayers().forEach(player -> player.sendMessage(formatted));
        plugin.getLogger().info(ChatColor.stripColor(formatted));
    }

    public Map<String, String> placeholders(Object... entries) {
        Map<String, String> map = new HashMap<>();
        for (int i = 0; i < entries.length - 1; i += 2) {
            Object key = entries[i];
            Object value = entries[i + 1];
            if (key != null && value != null) {
                map.put(String.valueOf(key), String.valueOf(value));
            }
        }
        return map;
    }

    public static String colorize(String message) {
        return ChatColor.translateAlternateColorCodes('&', message);
    }
}
