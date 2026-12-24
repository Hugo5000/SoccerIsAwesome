package at.iamsoccer.soccerisawesome.effectItems;

import at.iamsoccer.soccerisawesome.AbstractModule;
import at.iamsoccer.soccerisawesome.SoccerIsAwesomePlugin;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.TypedKey;
import io.papermc.paper.registry.data.EnchantmentRegistryEntry;
import io.papermc.paper.registry.event.RegistryComposeEvent;
import io.papermc.paper.registry.keys.EnchantmentKeys;
import io.papermc.paper.registry.keys.tags.ItemTypeTagKeys;
import io.papermc.paper.registry.set.RegistrySet;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Registry;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemType;

public class EffectItemEnchantModule extends AbstractModule {
    public EffectItemEnchantModule(SoccerIsAwesomePlugin plugin) {
        super(plugin, "EffectItemEnchant", new EffectItemListener(plugin));
    }

    public static void registerEnchantment(RegistryComposeEvent<Enchantment, EnchantmentRegistryEntry.Builder> event) {
        Registry.MOB_EFFECT.forEach(effect -> {
            event.registry().register(
                EnchantmentKeys.create(effect.key()), //Key.key("shia", effect.key().namespace() + "_" + effect.key().value())),
                b -> b.description(Component.translatable(effect.translationKey()))
                    .supportedItems(event.getOrCreateTag(ItemTypeTagKeys.ENCHANTABLE_EQUIPPABLE))
                    .anvilCost(0)
                    .maxLevel(2)
                    .weight(1)
                    .minimumCost(EnchantmentRegistryEntry.EnchantmentCost.of(1, 1))
                    .maximumCost(EnchantmentRegistryEntry.EnchantmentCost.of(3, 1))
                    .activeSlots(EquipmentSlotGroup.HEAD, EquipmentSlotGroup.CHEST, EquipmentSlotGroup.LEGS, EquipmentSlotGroup.FEET)
            );
        });
    }
}
