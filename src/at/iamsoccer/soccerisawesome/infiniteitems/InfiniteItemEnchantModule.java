package at.iamsoccer.soccerisawesome.infiniteitems;

import at.iamsoccer.soccerisawesome.AbstractModule;
import at.iamsoccer.soccerisawesome.SoccerIsAwesomePlugin;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.TypedKey;
import io.papermc.paper.registry.data.EnchantmentRegistryEntry;
import io.papermc.paper.registry.event.RegistryComposeEvent;
import io.papermc.paper.registry.keys.EnchantmentKeys;
import io.papermc.paper.registry.set.RegistrySet;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.bukkit.Registry;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemType;

public class InfiniteItemEnchantModule extends AbstractModule {

    public static final Key ENCHANTMENT_KEY = Key.key("shia:infinite");

    public InfiniteItemEnchantModule(SoccerIsAwesomePlugin plugin) {
        super(plugin, "InfiniteItemEnchant", new InfiniteItemListener(plugin));
    }

    public static void registerEnchantment(RegistryComposeEvent<Enchantment, EnchantmentRegistryEntry.Builder> event) {
        var ALL_ITEMS_TAG = RegistrySet.keySet(
            RegistryKey.ITEM, Registry.ITEM.stream().map(itemType -> TypedKey.create(RegistryKey.ITEM, itemType.key())).<TypedKey<ItemType>>toArray(TypedKey[]::new)
        );
        event.registry().register(
            EnchantmentKeys.create(ENCHANTMENT_KEY),
            b -> b.description(Component.text("Infinite"))
                .supportedItems(ALL_ITEMS_TAG)
                .anvilCost(0)
                .maxLevel(1)
                .weight(1)
                .minimumCost(EnchantmentRegistryEntry.EnchantmentCost.of(1, 1))
                .maximumCost(EnchantmentRegistryEntry.EnchantmentCost.of(3, 1))
                .activeSlots(EquipmentSlotGroup.HAND)
        );
    }

    public static Enchantment enchantment() {
        return RegistryAccess.registryAccess().getRegistry(RegistryKey.ENCHANTMENT).get(ENCHANTMENT_KEY);
    }
}
