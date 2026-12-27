package pi6.f1xal.ru;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.block.BlockState;
import org.bukkit.block.ShulkerBox;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCreativeEvent;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.AnvilInventory;
import org.bukkit.inventory.CraftingInventory;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class PiCreative extends JavaPlugin implements Listener {

    private Set<Material> globalMaterials = new HashSet<>();
    private BukkitTask task;
    private boolean containerCheck = true;
    private int containerDepth = 3;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        reload();
        getServer().getPluginManager().registerEvents(this, this);
        startTask();
    }

    @Override
    public void onDisable() {
        if (task != null) {
            task.cancel();
        }
        getServer().getScheduler().cancelTasks(this);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("picreative.admin")) {
            sender.sendMessage(ChatColor.RED + "Нет доступа.");
            return true;
        }

        if (args.length == 0) {
            reload();
            startTask();
            sender.sendMessage(ChatColor.GREEN + "PiCreative перезагружен.");
            return true;
        }

        if (args[0].equalsIgnoreCase("reload")) {
            reload();
            startTask();
            sender.sendMessage(ChatColor.GREEN + "PiCreative перезагружен.");
            return true;
        }

        if (args[0].equalsIgnoreCase("addglobal")) {
            if (args.length < 2) {
                sender.sendMessage(ChatColor.RED + "Использование: /picreative addglobal <material|hand>");
                return true;
            }

            Material material = parseMaterial(sender, args[1]);
            if (material == null) {
                sender.sendMessage(ChatColor.RED + "Предмет не найден.");
                return true;
            }

            if (addGlobalMaterial(material)) {
                sender.sendMessage(ChatColor.GREEN + "Предмет " + material.getKey() + " добавлен в глобальный список.");
            } else {
                sender.sendMessage(ChatColor.RED + "Предмет уже есть в глобальном списке.");
            }
            return true;
        }

        if (args[0].equalsIgnoreCase("addplayer") || args[0].equalsIgnoreCase("addlocal")) {
            if (args.length < 3) {
                sender.sendMessage(ChatColor.RED + "Использование: /picreative addplayer <player> <material|hand>");
                return true;
            }

            Material material = parseTargetMaterial(args[1], args[2]);
            if (material == null) {
                sender.sendMessage(ChatColor.RED + "Предмет не найден.");
                return true;
            }

            if (addPlayerMaterial(args[1], material)) {
                sender.sendMessage(ChatColor.GREEN + "Предмет " + material.getKey() + " добавлен игроку " + args[1] + ".");
            } else {
                sender.sendMessage(ChatColor.RED + "Предмет уже есть в списке игрока " + args[1] + ".");
            }
            return true;
        }

        sender.sendMessage(ChatColor.RED + "Использование: /picreative [reload|addglobal|addplayer|addlocal]");
        return true;
    }

    private void reload() {
        reloadConfig();
        globalMaterials = loadMaterials("global-forbidden-materials");
        containerCheck = getConfig().getBoolean("settings.container-check", true);
        containerDepth = getConfig().getInt("settings.container-depth", 3);
    }

    private void startTask() {
        if (task != null) {
            task.cancel();
        }
        long delay = getConfig().getLong("settings.check-delay-ticks", 100L);
        if (delay < 1L) {
            delay = 100L;
        }
        task = getServer().getScheduler().runTaskTimer(this, this::scanAll, delay, delay);
    }

    private void scanAll() {
        FileConfiguration config = getConfig();
        boolean high = config.getBoolean("settings.forbid-high-enchantments", true);
        int maxLevel = config.getInt("settings.max-enchantment-level", 254);
        boolean removeCursor = config.getBoolean("settings.remove-cursor", true);
        String message = config.getString("settings.message", "&c%item% запрещён и удалён.");
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!player.hasPermission("picreative.limited")) {
                continue;
            }
            Set<Material> forbidden = getForbiddenMaterials(player);
            if (forbidden.isEmpty() && !high) {
                continue;
            }
            Map<Material, Integer> removed = new HashMap<>();
            PlayerInventory inventory = player.getInventory();
            ItemStack[] contents = inventory.getContents();
            for (int slot = 0; slot < contents.length; slot++) {
                ItemStack item = contents[slot];
                if (isForbidden(item, forbidden, high, maxLevel)) {
                    inventory.setItem(slot, null);
                    removed.merge(item.getType(), item.getAmount(), Integer::sum);
                }
            }
            Inventory enderChest = player.getEnderChest();
            ItemStack[] enderContents = enderChest.getContents();
            for (int slot = 0; slot < enderContents.length; slot++) {
                ItemStack item = enderContents[slot];
                if (isForbidden(item, forbidden, high, maxLevel)) {
                    enderChest.setItem(slot, null);
                    removed.merge(item.getType(), item.getAmount(), Integer::sum);
                }
            }
            if (removeCursor) {
                ItemStack cursor = player.getItemOnCursor();
                if (isForbidden(cursor, forbidden, high, maxLevel)) {
                    player.setItemOnCursor(null);
                    removed.merge(cursor.getType(), cursor.getAmount(), Integer::sum);
                }
            }
            if (!removed.isEmpty()) {
                sendMessages(player, removed, message);
                player.updateInventory();
            }
        }
    }

    private void sendMessages(Player player, Map<Material, Integer> removed, String message) {
        for (Map.Entry<Material, Integer> entry : removed.entrySet()) {
            String line = message.replace("%item%", entry.getKey().getKey().toString()).replace("%amount%", String.valueOf(entry.getValue()));
            player.sendMessage(ChatColor.translateAlternateColorCodes('&', line));
        }
    }

    private Set<Material> getForbiddenMaterials(Player player) {
        Set<Material> materials = new HashSet<>(globalMaterials);
        String uuid = player.getUniqueId().toString();
        addMaterials(materials, "player-forbidden." + uuid);
        addMaterials(materials, "player-forbidden." + uuid + ".materials");
        addMaterials(materials, "player-forbidden." + uuid.toUpperCase(Locale.ROOT));
        addMaterials(materials, "player-forbidden." + uuid.toUpperCase(Locale.ROOT) + ".materials");
        String name = player.getName();
        addMaterials(materials, "player-forbidden." + name);
        addMaterials(materials, "player-forbidden." + name + ".materials");
        String lowerName = name.toLowerCase(Locale.ROOT);
        addMaterials(materials, "player-forbidden." + lowerName);
        addMaterials(materials, "player-forbidden." + lowerName + ".materials");
        String upperName = name.toUpperCase(Locale.ROOT);
        addMaterials(materials, "player-forbidden." + upperName);
        addMaterials(materials, "player-forbidden." + upperName + ".materials");
        return materials;
    }

    private Set<Material> loadMaterials(String path) {
        Set<Material> materials = new HashSet<>();
        addMaterials(materials, path);
        return materials;
    }

    private void addMaterials(Set<Material> materials, String path) {
        for (String value : getConfig().getStringList(path)) {
            Material material = Material.matchMaterial(value.trim());
            if (material != null && material != Material.AIR) {
                materials.add(material);
            }
        }
    }

    private boolean isForbidden(ItemStack item, Set<Material> materials, boolean high, int maxLevel) {
        return isForbidden(item, materials, high, maxLevel, 0);
    }

    private boolean isForbidden(ItemStack item, Set<Material> materials, boolean high, int maxLevel, int depth) {
        if (item == null || item.getType() == Material.AIR || item.getAmount() <= 0) {
            return false;
        }
        if (materials.contains(item.getType())) {
            return true;
        }
        if (high) {
            ItemMeta meta = item.getItemMeta();
            if (meta != null) {
                for (int level : meta.getEnchants().values()) {
                    if (level > maxLevel) {
                        return true;
                    }
                }
                if (meta instanceof EnchantmentStorageMeta storage) {
                    for (int level : storage.getStoredEnchants().values()) {
                        if (level > maxLevel) {
                            return true;
                        }
                    }
                }
            }
        }
        if (containerCheck && depth < containerDepth && isShulkerBox(item.getType())) {
            return shulkerContainsForbidden(item, materials, high, maxLevel, depth);
        }
        return false;
    }

    private boolean isShulkerBox(Material material) {
        return material.name().endsWith("SHULKER_BOX");
    }

    private boolean shulkerContainsForbidden(ItemStack item, Set<Material> materials, boolean high, int maxLevel, int depth) {
        ItemMeta meta = item.getItemMeta();
        if (!(meta instanceof BlockStateMeta blockMeta)) {
            return false;
        }
        BlockState state = blockMeta.getBlockState();
        if (!(state instanceof ShulkerBox shulkerBox)) {
            return false;
        }
        Inventory inventory = shulkerBox.getInventory();
        if (inventory == null) {
            return false;
        }
        for (ItemStack inner : inventory.getContents()) {
            if (isForbidden(inner, materials, high, maxLevel, depth + 1)) {
                return true;
            }
        }
        return false;
    }

    private Material parseMaterial(CommandSender sender, String arg) {
        if (arg.equalsIgnoreCase("hand")) {
            if (sender instanceof Player player) {
                ItemStack hand = player.getInventory().getItemInMainHand();
                if (hand != null && hand.getType() != Material.AIR) {
                    return hand.getType();
                }
            }
            return null;
        }
        Material material = Material.matchMaterial(arg);
        if (material == null || material == Material.AIR) {
            return null;
        }
        return material;
    }

    private Material parseTargetMaterial(String targetName, String arg) {
        if (arg.equalsIgnoreCase("hand")) {
            Player target = findOnlinePlayerIgnoreCase(targetName);
            if (target != null) {
                ItemStack hand = target.getInventory().getItemInMainHand();
                if (hand != null && hand.getType() != Material.AIR) {
                    return hand.getType();
                }
            }
            return null;
        }
        Material material = Material.matchMaterial(arg);
        if (material == null || material == Material.AIR) {
            return null;
        }
        return material;
    }

    private Player findOnlinePlayerIgnoreCase(String name) {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.getName().equalsIgnoreCase(name)) {
                return player;
            }
        }
        return null;
    }

    private boolean addGlobalMaterial(Material material) {
        reloadConfig();
        String path = "global-forbidden-materials";
        List<String> list = getConfig().getStringList(path);
        String key = material.getKey().toString();
        for (String existing : list) {
            Material existingMaterial = Material.matchMaterial(existing.trim());
            if (existingMaterial == material) {
                return false;
            }
        }
        list.add(key);
        getConfig().set(path, list);
        saveConfig();
        reload();
        return true;
    }

    private boolean addPlayerMaterial(String targetName, Material material) {
        reloadConfig();
        Player online = findOnlinePlayerIgnoreCase(targetName);
        String basePath;
        if (online != null) {
            basePath = "player-forbidden." + online.getUniqueId() + ".materials";
        } else {
            basePath = "player-forbidden." + targetName.toLowerCase(Locale.ROOT) + ".materials";
        }
        List<String> list = getConfig().getStringList(basePath);
        String key = material.getKey().toString();
        for (String existing : list) {
            Material existingMaterial = Material.matchMaterial(existing.trim());
            if (existingMaterial == material) {
                return false;
            }
        }
        list.add(key);
        getConfig().set(basePath, list);
        saveConfig();
        reload();
        return true;
    }

    @EventHandler(ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (!player.hasPermission("picreative.limited")) {
            return;
        }
        FileConfiguration config = getConfig();
        boolean high = config.getBoolean("settings.forbid-high-enchantments", true);
        int maxLevel = config.getInt("settings.max-enchantment-level", 254);
        Set<Material> forbidden = getForbiddenMaterials(player);
        if (isForbidden(event.getCurrentItem(), forbidden, high, maxLevel)) {
            event.setCancelled(true);
            event.setCurrentItem(null);
        }
        if (isForbidden(event.getCursor(), forbidden, high, maxLevel)) {
            event.setCancelled(true);
            event.setCursor(null);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onInventoryCreative(InventoryCreativeEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (!player.hasPermission("picreative.limited")) {
            return;
        }
        FileConfiguration config = getConfig();
        boolean high = config.getBoolean("settings.forbid-high-enchantments", true);
        int maxLevel = config.getInt("settings.max-enchantment-level", 254);
        Set<Material> forbidden = getForbiddenMaterials(player);
        if (isForbidden(event.getCurrentItem(), forbidden, high, maxLevel) || isForbidden(event.getCursor(), forbidden, high, maxLevel)) {
            event.setCancelled(true);
            event.setCursor(null);
            event.setCurrentItem(null);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        Player player = event.getPlayer();
        if (!player.hasPermission("picreative.limited")) {
            return;
        }
        FileConfiguration config = getConfig();
        boolean high = config.getBoolean("settings.forbid-high-enchantments", true);
        int maxLevel = config.getInt("settings.max-enchantment-level", 254);
        Set<Material> forbidden = getForbiddenMaterials(player);
        if (isForbidden(event.getItemInHand(), forbidden, high, maxLevel)) {
            event.setCancelled(true);
            event.getItemInHand().setAmount(0);
            player.updateInventory();
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        if (!player.hasPermission("picreative.limited")) {
            return;
        }
        ItemStack item = event.getItem();
        if (item == null) {
            return;
        }
        FileConfiguration config = getConfig();
        boolean high = config.getBoolean("settings.forbid-high-enchantments", true);
        int maxLevel = config.getInt("settings.max-enchantment-level", 254);
        Set<Material> forbidden = getForbiddenMaterials(player);
        if (isForbidden(item, forbidden, high, maxLevel)) {
            event.setCancelled(true);
            EquipmentSlot hand = event.getHand();
            if (hand != null) {
                player.getInventory().setItem(hand, null);
                player.updateInventory();
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        Player player = event.getPlayer();
        if (!player.hasPermission("picreative.limited")) {
            return;
        }
        FileConfiguration config = getConfig();
        boolean high = config.getBoolean("settings.forbid-high-enchantments", true);
        int maxLevel = config.getInt("settings.max-enchantment-level", 254);
        Set<Material> forbidden = getForbiddenMaterials(player);
        if (isForbidden(event.getItemDrop().getItemStack(), forbidden, high, maxLevel)) {
            event.getItemDrop().remove();
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        if (!player.hasPermission("picreative.limited")) {
            return;
        }
        FileConfiguration config = getConfig();
        boolean high = config.getBoolean("settings.forbid-high-enchantments", true);
        int maxLevel = config.getInt("settings.max-enchantment-level", 254);
        Set<Material> forbidden = getForbiddenMaterials(player);
        if (isForbidden(event.getItem().getItemStack(), forbidden, high, maxLevel)) {
            event.getItem().remove();
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onCraftItem(CraftItemEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (!player.hasPermission("picreative.limited")) {
            return;
        }
        FileConfiguration config = getConfig();
        boolean high = config.getBoolean("settings.forbid-high-enchantments", true);
        int maxLevel = config.getInt("settings.max-enchantment-level", 254);
        Set<Material> forbidden = getForbiddenMaterials(player);

        if (event.getInventory() instanceof CraftingInventory crafting) {
            boolean changed = false;
            ItemStack[] matrix = crafting.getMatrix();
            for (int slot = 0; slot < matrix.length; slot++) {
                if (isForbidden(matrix[slot], forbidden, high, maxLevel)) {
                    matrix[slot] = null;
                    changed = true;
                }
            }
            if (changed) {
                crafting.setMatrix(matrix);
                event.setCancelled(true);
                player.updateInventory();
                return;
            }
        }

        if (isForbidden(event.getCurrentItem(), forbidden, high, maxLevel)) {
            event.setCancelled(true);
            event.setCurrentItem(null);
            player.updateInventory();
            return;
        }

        if (isForbidden(event.getRecipe().getResult(), forbidden, high, maxLevel)) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onPrepareItemCraft(PrepareItemCraftEvent event) {
        if (!(event.getView().getPlayer() instanceof Player player)) {
            return;
        }
        if (!player.hasPermission("picreative.limited")) {
            return;
        }
        FileConfiguration config = getConfig();
        boolean high = config.getBoolean("settings.forbid-high-enchantments", true);
        int maxLevel = config.getInt("settings.max-enchantment-level", 254);
        Set<Material> forbidden = getForbiddenMaterials(player);
        CraftingInventory inventory = event.getInventory();

        if (isForbidden(inventory.getResult(), forbidden, high, maxLevel)) {
            inventory.setResult(null);
            return;
        }

        for (ItemStack item : inventory.getMatrix()) {
            if (isForbidden(item, forbidden, high, maxLevel)) {
                inventory.setResult(null);
                return;
            }
        }
    }

    @EventHandler
    public void onPrepareAnvil(PrepareAnvilEvent event) {
        if (!(event.getView().getPlayer() instanceof Player player)) {
            return;
        }
        if (!player.hasPermission("picreative.limited")) {
            return;
        }
        FileConfiguration config = getConfig();
        boolean high = config.getBoolean("settings.forbid-high-enchantments", true);
        int maxLevel = config.getInt("settings.max-enchantment-level", 254);
        Set<Material> forbidden = getForbiddenMaterials(player);
        AnvilInventory inventory = event.getInventory();

        boolean changed = false;
        if (isForbidden(inventory.getItem(0), forbidden, high, maxLevel)) {
            inventory.setItem(0, null);
            changed = true;
        }
        if (isForbidden(inventory.getItem(1), forbidden, high, maxLevel)) {
            inventory.setItem(1, null);
            changed = true;
        }

        if (changed) {
            event.setResult(null);
            player.updateInventory();
            return;
        }

        if (isForbidden(event.getResult(), forbidden, high, maxLevel)) {
            event.setResult(null);
        }
    }
}