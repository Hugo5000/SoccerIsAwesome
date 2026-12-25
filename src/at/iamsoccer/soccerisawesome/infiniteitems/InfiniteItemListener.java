package at.iamsoccer.soccerisawesome.infiniteitems;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.UseRemainder;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.Nullable;

public class InfiniteItemListener implements Listener {
    private final JavaPlugin plugin;

    public InfiniteItemListener(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(ignoreCancelled = true)
    public void onEatItem(PlayerItemConsumeEvent event) {
        if (!event.getItem().containsEnchantment(InfiniteItemEnchantModule.enchantment())) return;
        Bukkit.getScheduler().runTaskLater(plugin, () -> setRemainder(event.getPlayer(), event.getHand()), 2);
    }

    @EventHandler(ignoreCancelled = true)
    public void onEatItem(InventoryClickEvent event) {
        @Nullable var item = event.getCurrentItem();
        if (item == null || !item.containsEnchantment(InfiniteItemEnchantModule.enchantment())) return;
        setRemainder(item);
    }

    @EventHandler(ignoreCancelled = false)
    public void onItemUse(PlayerInteractEvent event) {
        if (event.getAction() == Action.PHYSICAL) return;
        var item = event.getPlayer().getInventory().getItem(event.getHand());
        if (item == null || !item.containsEnchantment(InfiniteItemEnchantModule.enchantment()) || item.hasData(DataComponentTypes.CONSUMABLE)) return;
        if (!item.hasData(DataComponentTypes.USE_REMAINDER)) setRemainder(item);
        Bukkit.getScheduler().runTask(plugin, () -> setRemainder(event.getPlayer(), event.getHand()));
    }

    private void setRemainder(Player player, EquipmentSlot hand) {
        var item = player.getInventory().getItem(hand);
        if (item == null || !item.containsEnchantment(InfiniteItemEnchantModule.enchantment())) return;
        setRemainder(item);
    }

    @EventHandler(ignoreCancelled = true)
    public void onEatItem(PlayerItemHeldEvent event) {
        @Nullable var item = event.getPlayer().getInventory().getItem(event.getNewSlot());
        if (item == null || !item.containsEnchantment(InfiniteItemEnchantModule.enchantment())) return;
        setRemainder(item);
    }

    private static ItemStack setRemainder(ItemStack item) {
        var nonUseItem = item.clone();
        nonUseItem.setAmount(1);
        nonUseItem.setData(DataComponentTypes.MAX_STACK_SIZE, 1);
        nonUseItem.unsetData(DataComponentTypes.USE_REMAINDER);
        for (int i = 0; i < 4; i++) {
            nonUseItem.setData(DataComponentTypes.USE_REMAINDER, UseRemainder.useRemainder(nonUseItem.clone()));
        }
        item.setData(DataComponentTypes.USE_REMAINDER, UseRemainder.useRemainder(nonUseItem));
        return item.clone();
    }
}
