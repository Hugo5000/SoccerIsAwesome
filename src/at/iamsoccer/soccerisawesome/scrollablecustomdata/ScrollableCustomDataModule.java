package at.iamsoccer.soccerisawesome.scrollablecustomdata;

import at.iamsoccer.soccerisawesome.AbstractModule;
import at.iamsoccer.soccerisawesome.SoccerIsAwesomePlugin;
import co.aikar.commands.PaperCommandManager;
import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListener;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientSelectBundleItem;
import com.mojang.brigadier.LiteralMessage;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.BundleContents;
import io.papermc.paper.datacomponent.item.CustomModelData;
import io.papermc.paper.datacomponent.item.TooltipDisplay;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Objects;
import java.util.UUID;

public class ScrollableCustomDataModule extends AbstractModule implements Listener {

    public static final SimpleCommandExceptionType ITEM_REQUIRED = new SimpleCommandExceptionType(new LiteralMessage("You need to have an item in your hand to do this!"));
    public static final SimpleCommandExceptionType POISONOUS_POTATO_REQUIRED = new SimpleCommandExceptionType(new LiteralMessage("The item needs to be a poisonous potato!"));

    public static final NamespacedKey MAX_SCROLL_DIMENSIONS = new NamespacedKey("shia", "max_scroll_dimensions");

    public ScrollableCustomDataModule(SoccerIsAwesomePlugin plugin) {
        super(plugin, "ScrollableCustomData");
    }

    private final Object2IntMap<UUID> previousSlots = new Object2IntOpenHashMap<>();

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerLeave(PlayerQuitEvent event) {
        previousSlots.removeInt(event.getPlayer().getUniqueId());
    }

    @Override
    public boolean enable(PaperCommandManager commandManager) {
        if (!super.enable(commandManager)) return false;
        if (!Bukkit.getPluginManager().isPluginEnabled("packetevents")) {
            severe("packetevents is not enabled!");
            return false;
        }
        PacketEvents.getAPI().getEventManager().registerListener(new PacketListener() {
            @Override
            public void onPacketReceive(PacketReceiveEvent event) {
                if (event.getPacketType() != PacketType.Play.Client.SELECT_BUNDLE_ITEM) return;
                var packet = new WrapperPlayClientSelectBundleItem(event);
                var player = event.<Player>getPlayer();
                if (player.getGameMode() == GameMode.CREATIVE) {
                    // this doesn't work in creative since the slot is always 0
                    return;
                }
                if (packet.getSelectedItemIndex() == -1) {
                    previousSlots.removeInt(player.getUniqueId());
                    return;
                } else if (packet.getSelectedItemIndex() == previousSlots.getInt(player.getUniqueId())) {
                    previousSlots.removeInt(player.getUniqueId());
                }
                var item = player.getOpenInventory().getItem(packet.getSlotId());
                if (item == null || item.isEmpty() || !item.getPersistentDataContainer().has(MAX_SCROLL_DIMENSIONS, PersistentDataType.INTEGER_ARRAY)) return;
                final boolean isForward;
                if (!previousSlots.containsKey(player.getUniqueId())) {
                    isForward = packet.getSelectedItemIndex() == 0;
                } else {
                    var previous = previousSlots.get(player.getUniqueId());
                    var current = packet.getSelectedItemIndex();
                    if (previous == 0) {
                        isForward = current == 1;
                    } else if (previous == 2) {
                        isForward = current == 0;
                    } else {
                        isForward = current == 2;
                    }
                }
                previousSlots.put(player.getUniqueId(), packet.getSelectedItemIndex());
                var maxima = item.getPersistentDataContainer().get(MAX_SCROLL_DIMENSIONS, PersistentDataType.INTEGER_ARRAY);
                var data = item.getData(DataComponentTypes.CUSTOM_MODEL_DATA);
                var oldFloats = new ArrayList<>(data.floats());
                var newFloats = new ArrayList<Float>(maxima.length);
                boolean carry = true;
                for (int i = 0; i < maxima.length; i++) {
                    var f = oldFloats.isEmpty() ? 0f : oldFloats.removeFirst();
                    if (carry) {
                        carry = false;
                        if (isForward) {
                            if (++f >= maxima[i]) {
                                carry = true;
                                f = 0f;
                            }
                        } else {
                            if (--f < 0) {
                                carry = true;
                                f = maxima[i] - 1;
                            }
                        }
                    }
                    newFloats.add(f);
                }
                item.setData(DataComponentTypes.CUSTOM_MODEL_DATA, CustomModelData.customModelData()
                    .addColors(data.colors())
                    .addFlags(data.flags())
                    .addStrings(data.strings())
                    .addFloats(newFloats)
                    .build());
            }
        }, PacketListenerPriority.MONITOR);
        return true;
    }

    @Override
    public void shiaCommand(LiteralArgumentBuilder<CommandSourceStack> shiaCommand) {
        shiaCommand.then(
            Commands.literal("scrollableCustomData")
                .requires(css -> css.getSender() instanceof Player player && player.hasPermission("shia.scrollablecustomdata"))
                .then(Commands.argument("max-x-scroll", IntegerArgumentType.integer(1))
                    .then(Commands.argument("max-y-scroll", IntegerArgumentType.integer(1))
                        .executes(ctx -> {
                            var player = (Player) ctx.getSource().getSender();
                            var maxX = IntegerArgumentType.getInteger(ctx, "max-x-scroll");
                            var maxY = IntegerArgumentType.getInteger(ctx, "max-y-scroll");
                            var mainHand = player.getInventory().getItemInMainHand();
                            if (mainHand.isEmpty()) throw ITEM_REQUIRED.create();
                            if (mainHand.getType() != Material.POISONOUS_POTATO) throw POISONOUS_POTATO_REQUIRED.create();
                            mainHand.setData(DataComponentTypes.CUSTOM_MODEL_DATA, CustomModelData.customModelData()
                                .addFloat(0).addFloat(0)
                                .build());
                            mainHand.editPersistentDataContainer(pdc -> {
                                pdc.set(MAX_SCROLL_DIMENSIONS, PersistentDataType.INTEGER_ARRAY, new int[]{maxX, maxY});
                            });
                            var placeholder = ItemStack.of(Material.DIRT);
                            placeholder.setData(DataComponentTypes.MAX_STACK_SIZE, 3);
                            mainHand.setData(DataComponentTypes.BUNDLE_CONTENTS, BundleContents.bundleContents()
                                .add(placeholder.clone())
                                .add(placeholder.clone())
                                .add(placeholder.clone())
                                .build());
                            var previousTooltipDisplay = mainHand.getData(DataComponentTypes.TOOLTIP_DISPLAY);
                            mainHand.setData(DataComponentTypes.TOOLTIP_DISPLAY, TooltipDisplay.tooltipDisplay()
                                .hideTooltip(previousTooltipDisplay.hideTooltip())
                                .hiddenComponents(previousTooltipDisplay.hiddenComponents())
                                .addHiddenComponents(DataComponentTypes.BUNDLE_CONTENTS)
                                .build());
                            return 1;
                        })
                    )
                )
        );
    }

    @EventHandler(ignoreCancelled = true)
    public void onPrepareCrafting(PrepareItemCraftEvent event) {
        if (Arrays.stream(event.getInventory().getMatrix()).filter(Objects::nonNull).map(ItemStack::getType).anyMatch(Material.POISONOUS_POTATO::equals)) {
            event.getInventory().setResult(ItemStack.empty());
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBundleInteract(InventoryClickEvent event) {
        switch (event.getAction()) {
            case PICKUP_ALL_INTO_BUNDLE,
                 PICKUP_FROM_BUNDLE,
                 PICKUP_SOME_INTO_BUNDLE,
                 PLACE_ALL_INTO_BUNDLE,
                 PLACE_FROM_BUNDLE,
                 PLACE_SOME_INTO_BUNDLE -> {
                if (isScrollableItem(event.getCursor()) || isScrollableItem(event.getCurrentItem())) {
                    event.setCancelled(true);
                }
            }
        }
    }

    private boolean isScrollableItem(@Nullable ItemStack item) {
        return item != null && !item.isEmpty() && item.getPersistentDataContainer().has(MAX_SCROLL_DIMENSIONS);
    }
}
