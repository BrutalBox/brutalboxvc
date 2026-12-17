package pl.craftranks.skrzynie;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.*;

public final class CraftSkrzyniePlugin extends JavaPlugin implements Listener, CommandExecutor {

    private final MiniMessage mm = MiniMessage.miniMessage();
    private final NamespacedKey keyCrateId = new NamespacedKey(this, "crate_key_id");
    private final Map<String, String> placedCrates = new HashMap<>();
    private File locationsFile;
    private FileConfiguration locationsConfig;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        loadLocations();
        getServer().getPluginManager().registerEvents(this, this);
        Objects.requireNonNull(getCommand("skrzynia")).setExecutor(this);
        getLogger().info("CraftSkrzynie (Minecraft 26.4) uruchomiony!");
    }

    private void loadLocations() {
        locationsFile = new File(getDataFolder(), "locations.yml");
        if (!locationsFile.exists()) {
            try {
                getDataFolder().mkdirs();
                locationsFile.createNewFile();
            } catch (IOException ignored) {}
        }
        locationsConfig = YamlConfiguration.loadConfiguration(locationsFile);
        placedCrates.clear();
        ConfigurationSection sec = locationsConfig.getConfigurationSection("placed");
        if (sec != null) {
            for (String locKey : sec.getKeys(false)) {
                placedCrates.put(locKey, sec.getString(locKey));
            }
        }
    }

    private void saveLocations() {
        locationsConfig.set("placed", null);
        for (Map.Entry<String, String> entry : placedCrates.entrySet()) {
            locationsConfig.set("placed." + entry.getKey(), entry.getValue());
        }
        try {
            locationsConfig.save(locationsFile);
        } catch (IOException e) {
            getLogger().warning("Nie udało się zapisać locations.yml: " + e.getMessage());
        }
    }

    private String toLocKey(Location loc) {
        return Objects.requireNonNull(loc.getWorld()).getName() + ":" + loc.getBlockX() + ":" + loc.getBlockY() + ":" + loc.getBlockZ();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            sender.sendMessage(mm.deserialize("<gold><bold>CraftSkrzynie 26.4 — Pomoc:"));
            sender.sendMessage(mm.deserialize("<gray>/skrzynia ustaw <id> <white>- ustawia skrzynię na bloku, na który patrzysz"));
            sender.sendMessage(mm.deserialize("<gray>/skrzynia usun <white>- usuwa skrzynię z bloku, na który patrzysz"));
            sender.sendMessage(mm.deserialize("<gray>/skrzynia klucz <gracz> <id> [ilość] <white>- daje klucz graczowi"));
            sender.sendMessage(mm.deserialize("<gray>/skrzynia podglad <id> <white>- otwiera podgląd dropu"));
            sender.sendMessage(mm.deserialize("<gray>/skrzynia reload <white>- przeładowuje config.yml"));
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        if (sub.equals("podglad") && args.length >= 2 && sender instanceof Player player) {
            if (!player.hasPermission("craftskrzynie.preview")) {
                player.sendMessage(mm.deserialize("<red>Brak uprawnień!"));
                return true;
            }
            openPreviewGui(player, args[1]);
            return true;
        }

        if (!sender.hasPermission("craftskrzynie.admin")) {
            sender.sendMessage(mm.deserialize(getConfig().getString("settings.no-permission", "<red>Brak uprawnień!")));
            return true;
        }

        if (sub.equals("reload")) {
            reloadConfig();
            sender.sendMessage(mm.deserialize("<green>Przeładowano konfigurację skrzyń!"));
            return true;
        }

        if (sub.equals("ustaw") && args.length >= 2 && sender instanceof Player player) {
            String crateId = args[1];
            if (!getConfig().contains("crates." + crateId)) {
                player.sendMessage(mm.deserialize("<red>Nie ma skrzyni o ID: " + crateId));
                return true;
            }
            Block target = player.getTargetBlockExact(5);
            if (target == null || target.getType().isAir()) {
                player.sendMessage(mm.deserialize("<red>Spójrz na blok skrzyni (max 5 kratek)!"));
                return true;
            }
            placedCrates.put(toLocKey(target.getLocation()), crateId);
            saveLocations();
            player.sendMessage(mm.deserialize("<green>Ustawiono skrzynię <gold>" + crateId + "</gold> na tym bloku!"));
            return true;
        }

        if (sub.equals("usun") && sender instanceof Player player) {
            Block target = player.getTargetBlockExact(5);
            if (target != null && placedCrates.remove(toLocKey(target.getLocation())) != null) {
                saveLocations();
                player.sendMessage(mm.deserialize("<yellow>Usunięto skrzynię z tego bloku."));
            } else {
                player.sendMessage(mm.deserialize("<red>Ten blok nie jest zarejestrowaną skrzynią."));
            }
            return true;
        }

        if (sub.equals("klucz") && args.length >= 3) {
            Player target = Bukkit.getPlayerExact(args[1]);
            String crateId = args[2];
            int amount = args.length >= 4 ? Math.max(1, Integer.parseInt(args[3])) : 1;
            if (target == null) {
                sender.sendMessage(mm.deserialize("<red>Gracz jest offline."));
                return true;
            }
            ItemStack key = buildKeyItem(crateId, amount);
            if (key == null) {
                sender.sendMessage(mm.deserialize("<red>Nie znaleziono skrzyni: " + crateId));
                return true;
            }
            target.getInventory().addItem(key);
            sender.sendMessage(mm.deserialize("<green>Wysłano " + amount + "x klucz do <gold>" + crateId + "</gold> dla " + target.getName()));
            target.sendMessage(mm.deserialize("<gold>Otrzymałeś klucz do skrzyni <white>" + crateId + "</white>!"));
            return true;
        }

        return true;
    }

    private ItemStack buildKeyItem(String crateId, int amount) {
        ConfigurationSection sec = getConfig().getConfigurationSection("crates." + crateId);
        if (sec == null) return null;

        Material mat = Material.matchMaterial(sec.getString("key.material", "TRIPWIRE_HOOK"));
        if (mat == null) mat = Material.TRIPWIRE_HOOK;

        ItemStack item = new ItemStack(mat, amount);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(mm.deserialize(sec.getString("key.name", "<gold>Klucz " + crateId)));
        List<Component> lore = new ArrayList<>();
        for (String line : sec.getStringList("key.lore")) {
            lore.add(mm.deserialize(line));
        }
        meta.lore(lore);
        meta.getPersistentDataContainer().set(keyCrateId, PersistentDataType.STRING, crateId);
        item.setItemMeta(meta);
        return item;
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        Block block = event.getClickedBlock();
        if (block == null) return;
        String crateId = placedCrates.get(toLocKey(block.getLocation()));
        if (crateId == null) return;

        event.setCancelled(true);
        Player player = event.getPlayer();

        if (event.getAction() == Action.LEFT_CLICK_BLOCK) {
            if (player.hasPermission("craftskrzynie.preview")) {
                openPreviewGui(player, crateId);
            }
            return;
        }

        if (event.getAction() == Action.RIGHT_CLICK_BLOCK) {
            if (!player.hasPermission("craftskrzynie.use")) {
                player.sendMessage(mm.deserialize("<red>Nie możesz otwierać skrzyń!"));
                return;
            }
            ItemStack hand = player.getInventory().getItemInMainHand();
            String heldId = hand.hasItemMeta()
                    ? hand.getItemMeta().getPersistentDataContainer().get(keyCrateId, PersistentDataType.STRING)
                    : null;

            if (!crateId.equals(heldId)) {
                player.sendMessage(mm.deserialize("<red>Potrzebujesz odpowiedniego klucza do tej skrzyni! <gray>(LPM = podgląd dropu)"));
                return;
            }

            hand.setAmount(hand.getAmount() - 1);
            giveRandomReward(player, crateId);
        }
    }

    @EventHandler
    public void onBlockBreak(BlockBreakEvent event) {
        if (placedCrates.containsKey(toLocKey(event.getBlock().getLocation())) && !event.getPlayer().hasPermission("craftskrzynie.admin")) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (event.getView().getTitle().startsWith("Podgląd:")) {
            event.setCancelled(true);
        }
    }

    private void openPreviewGui(Player player, String crateId) {
        ConfigurationSection rewardsSec = getConfig().getConfigurationSection("crates." + crateId + ".rewards");
        if (rewardsSec == null) return;

        String title = getConfig().getString("crates." + crateId + ".display-name", crateId);
        Inventory inv = Bukkit.createInventory(null, 27, Component.text("Podgląd: " + title));

        double totalWeight = 0;
        for (String key : rewardsSec.getKeys(false)) {
            totalWeight += rewardsSec.getDouble(key + ".weight", 1);
        }

        int slot = 0;
        for (String key : rewardsSec.getKeys(false)) {
            if (slot >= 27) break;
            ConfigurationSection r = rewardsSec.getConfigurationSection(key);
            if (r == null) continue;
            ItemStack icon = buildRewardItem(r);
            double chance = (r.getDouble("weight", 1) / Math.max(1, totalWeight)) * 100.0;
            ItemMeta meta = icon.getItemMeta();
            List<Component> lore = meta.hasLore() ? new ArrayList<>(Objects.requireNonNull(meta.lore())) : new ArrayList<>();
            lore.add(mm.deserialize(String.format("<gray>Szansa: <gold>%.1f%%", chance)));
            meta.lore(lore);
            icon.setItemMeta(meta);
            inv.setItem(slot++, icon);
        }
        player.openInventory(inv);
    }

    private void giveRandomReward(Player player, String crateId) {
        ConfigurationSection rewardsSec = getConfig().getConfigurationSection("crates." + crateId + ".rewards");
        if (rewardsSec == null) return;

        List<ConfigurationSection> list = new ArrayList<>();
        double totalWeight = 0;
        for (String key : rewardsSec.getKeys(false)) {
            ConfigurationSection r = rewardsSec.getConfigurationSection(key);
            if (r != null) {
                list.add(r);
                totalWeight += Math.max(1, r.getDouble("weight", 1));
            }
        }
        if (list.isEmpty()) return;

        double roll = Math.random() * totalWeight;
        ConfigurationSection chosen = list.get(list.size() - 1);
        for (ConfigurationSection r : list) {
            roll -= Math.max(1, r.getDouble("weight", 1));
            if (roll <= 0) {
                chosen = r;
                break;
            }
        }

        String rewardName = chosen.getString("name", "Nagroda");
        String type = chosen.getString("type", "item");
        String cmd = chosen.getString("command", "");

        if (type.equalsIgnoreCase("command") && !cmd.isEmpty()) {
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd.replace("%player%", player.getName()));
        } else {
            ItemStack item = buildRewardItem(chosen);
            HashMap<Integer, ItemStack> overflow = player.getInventory().addItem(item);
            overflow.values().forEach(left -> player.getWorld().dropItemNaturally(player.getLocation(), left));
        }

        String soundName = getConfig().getString("crates." + crateId + ".sound", "ENTITY_PLAYER_LEVELUP");
        try {
            player.playSound(player.getLocation(), Sound.valueOf(soundName), 1.0f, 1.0f);
        } catch (IllegalArgumentException ignored) {}

        player.sendMessage(mm.deserialize("<green>Wylosowałeś: <gold><bold>" + rewardName));
        if (chosen.getBoolean("broadcast", false)) {
            Bukkit.broadcast(mm.deserialize("<gold>[Skrzynie] <white>" + player.getName() + " <gray>wylosował <gold>" + rewardName + "<gray>!"));
        }
    }

    private ItemStack buildRewardItem(ConfigurationSection r) {
        Material mat = Material.matchMaterial(r.getString("material", "DIAMOND"));
        if (mat == null) mat = Material.DIAMOND;
        int amount = Math.max(1, r.getInt("amount", 1));
        ItemStack item = new ItemStack(mat, amount);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(mm.deserialize("<gold>" + r.getString("name", "Nagroda")));
        for (String enchStr : r.getStringList("enchantments")) {
            String[] parts = enchStr.split(":");
            if (parts.length == 2) {
                Enchantment ench = Enchantment.getByName(parts[0].toUpperCase(Locale.ROOT));
                if (ench != null) {
                    meta.addEnchant(ench, Integer.parseInt(parts[1]), true);
                }
            }
        }
        item.setItemMeta(meta);
        return item;
    }
}
