package pl.craftranks.ustawienia;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Method;
import java.util.*;

public final class CraftUstawieniaPlugin extends JavaPlugin implements Listener, CommandExecutor {

    private final MiniMessage mm = MiniMessage.miniMessage();
    private File playersFile;
    private FileConfiguration playersConfig;

    private Object vaultEconomy = null;
    private Method vaultDepositMethod = null;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        loadPlayersConfig();
        hookVaultEconomy();

        getServer().getPluginManager().registerEvents(this, this);
        Objects.requireNonNull(getCommand("ustawienia")).setExecutor(this);
        getLogger().info("CraftUstawienia BoxPvP (Minecraft 26.4) uruchomiony!");
    }

    private void hookVaultEconomy() {
        try {
            Class<?> economyClass = Class.forName("net.milkbowl.vault.economy.Economy");
            RegisteredServiceProvider<?> rsp = getServer().getServicesManager().getRegistration(economyClass);
            if (rsp != null) {
                vaultEconomy = rsp.getProvider();
                vaultDepositMethod = economyClass.getMethod("depositPlayer", OfflinePlayer.class, double.class);
                getLogger().info("Połączono z ekonomią Vault!");
            }
        } catch (Throwable ignored) {
            getLogger().info("Vault nie wykryty — używam trybu komendy fallback z config.yml.");
        }
    }

    private void loadPlayersConfig() {
        playersFile = new File(getDataFolder(), "players.yml");
        if (!playersFile.exists()) {
            try {
                getDataFolder().mkdirs();
                playersFile.createNewFile();
            } catch (IOException ignored) {}
        }
        playersConfig = YamlConfiguration.loadConfiguration(playersFile);
    }

    private void savePlayersConfig() {
        try {
            playersConfig.save(playersFile);
        } catch (IOException e) {
            getLogger().warning("Błąd zapisu players.yml: " + e.getMessage());
        }
    }

    private boolean getSetting(Player player, String key, boolean def) {
        return playersConfig.getBoolean("players." + player.getUniqueId() + "." + key, def);
    }

    private void setSetting(Player player, String key, boolean value) {
        playersConfig.set("players." + player.getUniqueId() + "." + key, value);
        savePlayersConfig();
    }

    private double getPlayerMultiplier(Player player) {
        double best = 1.0;
        ConfigurationSection multSec = getConfig().getConfigurationSection("multipliers");
        if (multSec == null) return best;
        for (String rankKey : multSec.getKeys(false)) {
            double val = multSec.getDouble(rankKey, 1.0);
            if (player.hasPermission("group." + rankKey) || player.hasPermission("craftustawienia.multiplier." + rankKey)) {
                if (val > best) best = val;
            }
        }
        return best;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length > 0 && args[0].equalsIgnoreCase("reload")) {
            if (!sender.hasPermission("craftustawienia.admin")) {
                sender.sendMessage(mm.deserialize(getConfig().getString("plugin.no-permission", "<red>Brak uprawnień!")));
                return true;
            }
            reloadConfig();
            sender.sendMessage(mm.deserialize("<green>Przeładowano konfigurację CraftUstawienia!"));
            return true;
        }

        if (!(sender instanceof Player player)) {
            sender.sendMessage("Ta komenda jest tylko dla graczy. Użyj /ustawienia reload z konsoli.");
            return true;
        }

        if (!player.hasPermission("craftustawienia.use")) {
            player.sendMessage(mm.deserialize(getConfig().getString("plugin.no-permission", "<red>Brak uprawnień!")));
            return true;
        }

        openSettingsGui(player);
        return true;
    }

    private void openSettingsGui(Player player) {
        String title = getConfig().getString("plugin.gui-title", "Ustawienia Gracza · BoxPvP");
        Inventory inv = Bukkit.createInventory(null, 27, Component.text(title));

        ItemStack filler = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta fillerMeta = filler.getItemMeta();
        fillerMeta.displayName(Component.text(" "));
        filler.setItemMeta(fillerMeta);
        for (int i = 0; i < 27; i++) {
            inv.setItem(i, filler);
        }

        boolean autoSell = getSetting(player, "auto-sell", getConfig().getBoolean("defaults.auto-sell", true));
        boolean autoCompress = getSetting(player, "auto-compress", getConfig().getBoolean("defaults.auto-compress", true));
        boolean autoPickup = getSetting(player, "auto-pickup", getConfig().getBoolean("defaults.auto-pickup", true));
        boolean actionBar = getSetting(player, "actionbar", getConfig().getBoolean("defaults.actionbar", true));

        inv.setItem(10, createToggleItem(
                Material.EMERALD,
                "<gold><bold>Auto-Sprzedaż Bloków",
                autoSell,
                "<gray>Wykopane bloki od razu zamieniają się w pieniądze."
        ));

        inv.setItem(12, createToggleItem(
                Material.CRAFTING_TABLE,
                "<aqua><bold>Auto-Przerabianie (9 → 1)",
                autoCompress,
                "<gray>Automatycznie łączy 9 surowców w 1 pełny blok."
        ));

        inv.setItem(14, createToggleItem(
                Material.HOPPER,
                "<yellow><bold>Auto-Podnoszenie do EQ",
                autoPickup,
                "<gray>Wykopany drop trafia prosto do ekwipunku."
        ));

        inv.setItem(16, createToggleItem(
                Material.BELL,
                "<light_purple><bold>Zarobek na ActionBar",
                actionBar,
                "<gray>Pokazuje kwotę zarobku nad paskiem ekwipunku."
        ));

        double mult = getPlayerMultiplier(player);
        ItemStack info = new ItemStack(Material.GOLD_INGOT);
        ItemMeta infoMeta = info.getItemMeta();
        infoMeta.displayName(mm.deserialize("<gold><bold>Twój mnożnik zarobku: <white>" + mult + "x"));
        infoMeta.lore(List.of(
                mm.deserialize("<gray>Wyższe rangi (VIP, MVP, GOD) zarabiają szybciej!"),
                mm.deserialize("<dark_gray>Kliknij opcję wyżej, aby przełączyć.")
        ));
        info.setItemMeta(infoMeta);
        inv.setItem(22, info);

        player.openInventory(inv);
    }

    private ItemStack createToggleItem(Material mat, String name, boolean enabled, String desc) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(mm.deserialize(name));
        meta.lore(List.of(
                mm.deserialize(desc),
                Component.empty(),
                mm.deserialize(enabled ? "<green><bold>STATUS: WŁĄCZONE" : "<red><bold>STATUS: WYŁĄCZONE"),
                mm.deserialize("<gray>Kliknij LPM, aby zmienić")
        ));
        item.setItemMeta(meta);
        return item;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        String title = getConfig().getString("plugin.gui-title", "Ustawienia Gracza · BoxPvP");
        if (!event.getView().getTitle().equals(title)) return;

        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) return;

        int slot = event.getRawSlot();
        String key = switch (slot) {
            case 10 -> "auto-sell";
            case 12 -> "auto-compress";
            case 14 -> "auto-pickup";
            case 16 -> "actionbar";
            default -> null;
        };
        if (key == null) return;

        boolean def = getConfig().getBoolean("defaults." + key, true);
        boolean next = !getSetting(player, key, def);
        setSetting(player, key, next);
        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.8f, next ? 1.25f : 0.85f);
        openSettingsGui(player);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        if (player.getGameMode() != GameMode.SURVIVAL) return;

        Block block = event.getBlock();
        String matName = block.getType().name();

        boolean autoSell = getSetting(player, "auto-sell", getConfig().getBoolean("defaults.auto-sell", true))
                && player.hasPermission("craftustawienia.autosell");
        boolean autoCompress = getSetting(player, "auto-compress", getConfig().getBoolean("defaults.auto-compress", true))
                && player.hasPermission("craftustawienia.autocompress");
        boolean autoPickup = getSetting(player, "auto-pickup", getConfig().getBoolean("defaults.auto-pickup", true))
                && player.hasPermission("craftustawienia.autopickup");
        boolean actionBar = getSetting(player, "actionbar", getConfig().getBoolean("defaults.actionbar", true));

        // 1. Auto-Sprzedaż wykopanego bloku
        ConfigurationSection sellSec = getConfig().getConfigurationSection("sell-blocks." + matName);
        if (autoSell && sellSec != null && sellSec.getBoolean("enabled", true)) {
            double basePrice = sellSec.getDouble("price", 0.0);
            if (basePrice > 0) {
                event.setDropItems(false);
                double mult = getPlayerMultiplier(player);
                double earned = Math.round(basePrice * mult * 100.0) / 100.0;
                depositMoney(player, earned);

                if (actionBar) {
                    String displayBlock = sellSec.getString("name", matName);
                    String fmt = getConfig().getString("plugin.actionbar-format", "<green>+ <gold>{money}$ <gray>({block})")
                            .replace("{money}", String.format(Locale.US, "%.2f", earned))
                            .replace("{block}", displayBlock)
                            .replace("{mult}", String.valueOf(mult));
                    player.sendActionBar(mm.deserialize(fmt));
                }
                return;
            }
        }

        // 2. Auto-Podnoszenie do ekwipunku
        if (autoPickup) {
            Collection<ItemStack> drops = block.getDrops(player.getInventory().getItemInMainHand(), player);
            event.setDropItems(false);
            for (ItemStack drop : drops) {
                HashMap<Integer, ItemStack> overflow = player.getInventory().addItem(drop);
                overflow.values().forEach(left -> player.getWorld().dropItemNaturally(block.getLocation(), left));
            }
        }

        // 3. Auto-Przerabianie surowców 9 -> 1 na bloki
        if (autoCompress) {
            compressInventory(player);
        }
    }

    private void compressInventory(Player player) {
        ConfigurationSection rulesSec = getConfig().getConfigurationSection("compress-rules");
        if (rulesSec == null) return;

        for (String ruleId : rulesSec.getKeys(false)) {
            ConfigurationSection rule = rulesSec.getConfigurationSection(ruleId);
            if (rule == null || !rule.getBoolean("enabled", true)) continue;

            Material src = Material.matchMaterial(rule.getString("source", ""));
            Material tgt = Material.matchMaterial(rule.getString("target", ""));
            int required = Math.max(2, rule.getInt("required", 9));
            int result = Math.max(1, rule.getInt("result", 1));
            if (src == null || tgt == null) continue;

            int count = 0;
            for (ItemStack item : player.getInventory().getContents()) {
                if (item != null && item.getType() == src && !item.hasItemMeta()) {
                    count += item.getAmount();
                }
            }

            if (count >= required) {
                int crafts = count / required;
                int toRemove = crafts * required;
                removeMaterial(player, src, toRemove);
                HashMap<Integer, ItemStack> overflow = player.getInventory().addItem(new ItemStack(tgt, crafts * result));
                overflow.values().forEach(left -> player.getWorld().dropItemNaturally(player.getLocation(), left));
            }
        }
    }

    private void removeMaterial(Player player, Material mat, int amountToRemove) {
        ItemStack[] contents = player.getInventory().getContents();
        int remaining = amountToRemove;
        for (int i = 0; i < contents.length && remaining > 0; i++) {
            ItemStack item = contents[i];
            if (item != null && item.getType() == mat && !item.hasItemMeta()) {
                if (item.getAmount() <= remaining) {
                    remaining -= item.getAmount();
                    player.getInventory().setItem(i, null);
                } else {
                    item.setAmount(item.getAmount() - remaining);
                    remaining = 0;
                }
            }
        }
    }

    private void depositMoney(Player player, double amount) {
        String mode = getConfig().getString("economy.mode", "vault");
        if (mode.equalsIgnoreCase("vault") && vaultEconomy != null && vaultDepositMethod != null) {
            try {
                vaultDepositMethod.invoke(vaultEconomy, player, amount);
                return;
            } catch (Throwable ignored) {}
        }
        String cmd = getConfig().getString("economy.fallback-command", "eco give %player% %amount%")
                .replace("%player%", player.getName())
                .replace("%amount%", String.format(Locale.US, "%.2f", amount));
        Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd);
    }
}
