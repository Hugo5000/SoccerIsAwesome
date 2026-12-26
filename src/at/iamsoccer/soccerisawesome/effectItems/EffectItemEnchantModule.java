package at.iamsoccer.soccerisawesome.effectItems;

import at.iamsoccer.soccerisawesome.AbstractModule;
import at.iamsoccer.soccerisawesome.SoccerIsAwesomePlugin;
import com.mojang.brigadier.LiteralMessage;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import io.papermc.paper.command.brigadier.argument.resolvers.PlayerProfileListResolver;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.data.EnchantmentRegistryEntry;
import io.papermc.paper.registry.event.RegistryComposeEvent;
import io.papermc.paper.registry.keys.EnchantmentKeys;
import io.papermc.paper.registry.keys.tags.ItemTypeTagKeys;
import io.papermc.paper.registry.set.RegistrySet;
import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.persistence.PersistentDataType;

import java.util.Collections;

public class EffectItemEnchantModule extends AbstractModule {
    public static final SimpleCommandExceptionType ITEM_REQUIRED = new SimpleCommandExceptionType(new LiteralMessage("You need to hold an item!"));
    public static final SimpleCommandExceptionType ENCHANT_REQUIRED = new SimpleCommandExceptionType(new LiteralMessage("The item you are holding does not have an effect enchantment!"));
    public static final SimpleCommandExceptionType LIMITED_REQUIRED = new SimpleCommandExceptionType(new LiteralMessage("The item you are holding is not limited!"));
    public static final SimpleCommandExceptionType UNKNOWN_PLAYER = new SimpleCommandExceptionType(new LiteralMessage("Couldn't find the player you tried to limit it to!"));
    public static final NamespacedKey LIMITED_TO = new NamespacedKey("shia", "effect_enchant_limited_to");

    public EffectItemEnchantModule(SoccerIsAwesomePlugin plugin) {
        super(plugin, "EffectItemEnchant", new EffectItemListener(plugin));
    }

    public static void registerEnchantment(RegistryComposeEvent<Enchantment, EnchantmentRegistryEntry.Builder> event) {
        Registry.MOB_EFFECT.forEach(effect -> {
            event.registry().register(
                EnchantmentKeys.create(effect.key()), //Key.key("shia", effect.key().namespace() + "_" + effect.key().value())),
                b -> b.description(Component.translatable(effect.translationKey()))
                    .supportedItems(RegistrySet.keySet(RegistryKey.ITEM))
                    .anvilCost(0)
                    .maxLevel(2)
                    .weight(1)
                    .minimumCost(EnchantmentRegistryEntry.EnchantmentCost.of(1, 1))
                    .maximumCost(EnchantmentRegistryEntry.EnchantmentCost.of(3, 1))
                    .activeSlots(EquipmentSlotGroup.HEAD, EquipmentSlotGroup.CHEST, EquipmentSlotGroup.LEGS, EquipmentSlotGroup.FEET)
            );
        });
    }

    @Override
    public void lifecycleHandler(SoccerIsAwesomePlugin.ICommandRegistration register) {
        register.register(Commands.literal("effectEnchantLimitTo")
            .requires(css -> css.getSender() instanceof Player player && player.hasPermission("shia.effectenchantlimiter"))
            .then(Commands.argument("player", ArgumentTypes.playerProfiles())
                .executes(ctx -> {
                    var player = (Player) ctx.getSource().getSender();
                    var resolver = ctx.getArgument("player", PlayerProfileListResolver.class);
                    var optProfile = resolver.resolve(ctx.getSource()).stream().findFirst();
                    if (optProfile.isEmpty()) throw UNKNOWN_PLAYER.create();
                    var profile = optProfile.get();
                    // this might be able to be removed since the argument already auto completes it?
                    if (!profile.completeFromCache(true, false)) throw UNKNOWN_PLAYER.create();
                    var item = player.getInventory().getItemInMainHand();
                    var effectRegistry = RegistryAccess.registryAccess().getRegistry(RegistryKey.MOB_EFFECT);
                    if(item.isEmpty()) throw ITEM_REQUIRED.create();
                    if (item.getEnchantments().keySet().stream().noneMatch(enchant -> effectRegistry.get(enchant.key()) != null))
                        throw ENCHANT_REQUIRED.create();
                    item.editPersistentDataContainer(pdc -> {
                        pdc.set(LIMITED_TO, PersistentDataType.LONG_ARRAY, new long[]{profile.getId().getMostSignificantBits(), profile.getId().getLeastSignificantBits()});
                    });
                    player.sendMessage("Limited Item to %s (%s)".formatted(profile.getName(), profile.getId()));
                    return 1;
                })
            )
            .executes(ctx -> {
                var player = (Player) ctx.getSource().getSender();
                var item = player.getInventory().getItemInMainHand();
                if(item.isEmpty()) throw ITEM_REQUIRED.create();
                if(!item.getPersistentDataContainer().has(LIMITED_TO)) throw LIMITED_REQUIRED.create();
                item.editPersistentDataContainer(pdc -> {
                    pdc.remove(LIMITED_TO);
                });
                player.sendMessage("Removed limit from item");
                return 1;
            }).build(), "Limits an item with a Effect Enchantment to a specific player", Collections.emptyList()
        );
    }
}
