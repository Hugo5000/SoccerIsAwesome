package at.iamsoccer.soccerisawesome.resourcepackloader;

import at.hugob.plugin.library.config.MiniMsgLegacyHybridSerializer;
import at.hugob.plugin.library.config.YamlFileConfig;
import at.iamsoccer.soccerisawesome.AbstractModule;
import at.iamsoccer.soccerisawesome.SoccerIsAwesomePlugin;
import co.aikar.commands.PaperCommandManager;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.event.connection.configuration.AsyncPlayerConnectionConfigureEvent;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.resource.ResourcePackInfo;
import net.kyori.adventure.resource.ResourcePackRequest;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

import java.net.URI;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;

public class ResourcePackLoaderModule extends AbstractModule implements Listener {
    private YamlFileConfig config;

    private ResourcePackRequest global = null;
    private final Map<String, ResourcePackRequest> worldPacks = new HashMap<>();
    private final Set<String> required = new HashSet<>();
    private final ConcurrentHashMap<UUID, Boolean> resourcePacksAccepted = new ConcurrentHashMap<>();

    public ResourcePackLoaderModule(SoccerIsAwesomePlugin plugin) {
        super(plugin, "ResourcePackLoader");
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlayerJoin(AsyncPlayerConnectionConfigureEvent event) {
        if (global == null) {
            resourcePacksAccepted.put(event.getConnection().getProfile().getId(), false);
            return;
        }
        try {
            var res = sendResourcePack(event.getConnection().getAudience(), global).get();
            resourcePacksAccepted.put(event.getConnection().getProfile().getId(), res.accepted);
            if (res.timedOut) event.getConnection().disconnect(Component.text("Timed out"));
            if (res.failed) {
                Bukkit.getLogger().severe("Failed to load main resource pack for " + event.getConnection().getAudience());
                return;
            }
            if (res.accepted) return;
            if (global.required()) {
                event.getConnection().disconnect(Component.text("Resourcepack is required to play on this server"));
            }
            return;
        } catch (Exception ignored) {
        }
        event.getConnection().disconnect(Component.text("Resource Pack loading failed"));
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onPlayerJoinWorld(PlayerJoinEvent event) {
        var worldKey = event.getPlayer().getWorld().key().asString();
        var toPack = worldPacks.get(worldKey);
        if (toPack == null) return;
        tryLoadPack(event.getPlayer(), toPack, worldKey, () -> {
        }, () -> {
            event.getPlayer().sendMessage(Component.text("You need to accept the Resourcepack to be in that world!", NamedTextColor.RED));
            event.getPlayer().performCommand("spawn");
        });
    }

    private void tryLoadPack(Player player, ResourcePackRequest toPack, String worldKey, Runnable onSuccess, Runnable onDecline) {
        sendResourcePack(player, toPack).thenAcceptAsync(res -> {
            if (res.timedOut) Bukkit.getScheduler().runTask(plugin, () -> player.kick(Component.text("Timed out")));
            else if (res.failed) {
                severe("Failed to load " + worldKey + " resource pack for " + player.getName());
                player.sendMessage(Component.text("Resourcepack loading failed, please report this to a Staff member!", NamedTextColor.RED));
                Bukkit.getScheduler().runTask(plugin, onDecline::run);
            } else if (required.contains(worldKey) && !res.accepted) {
                info(player.getName() + " tried to join " + worldKey + " but didn't accept the resourcepack");
                var latch = new CountDownLatch(1);
                player.showDialog(Dialog.create(builder ->
                    builder.empty().type(DialogType.confirmation(ActionButton.builder(Component.text("Accept")).action(DialogAction.customClick((response, audience) -> {
                                latch.countDown();
                                sendResourcePack(player, ResourcePackRequest.resourcePackRequest(toPack).required(true).build()).thenAcceptAsync(res2 -> {
                                    if (res2.timedOut) player.kick(Component.text("Timed out"));
                                    else if (res2.failed) {
                                        severe("Failed to load " + worldKey + " resource pack for " + player.getName());
                                        player.sendMessage(Component.text("Resourcepack loading failed, please report this to a Staff member!", NamedTextColor.RED));
                                        onDecline.run();
                                    } else if (required.contains(worldKey) && !res2.accepted) {
                                        info(player.getName() + " tried to join " + worldKey + " but didn't accept the resourcepack");
                                        onDecline.run();
                                    } else onSuccess.run();
                                }, Bukkit.getScheduler().getMainThreadExecutor(plugin));
                            }, ClickCallback.Options.builder().lifetime(Duration.ofMinutes(10)).build())).build(),
                            ActionButton.builder(Component.text("Decline")).action(DialogAction.customClick((response, audience) -> {
                                latch.countDown();
                                Bukkit.getScheduler().runTask(plugin, onDecline::run);
                            }, ClickCallback.Options.builder().lifetime(Duration.ofMinutes(10)).build())).build()
                        ))
                        .base(DialogBase.builder(Component.text("Resourcepack Required")).body(List.of(DialogBody.plainMessage(toPack.prompt()))).build())));
                try {
                    latch.await(10, TimeUnit.MINUTES);
                } catch (InterruptedException e) {
                    Bukkit.getScheduler().runTask(plugin, onDecline::run);
                }
            } else Bukkit.getScheduler().runTask(plugin, onSuccess::run);
        });
    }

    private final HashSet<UUID> tempExceptions = new HashSet<>();

    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGHEST)
    public void onWorldChange(PlayerMoveEvent event) {
        if (event.getFrom().getWorld() == event.getTo().getWorld()) return;
        if (tempExceptions.remove(event.getPlayer().getUniqueId())) return;
        var fromPack = worldPacks.get(event.getFrom().getWorld().key().asString());
        if (fromPack != null) event.getPlayer().removeResourcePacks(fromPack.packs().stream().map(ResourcePackInfo::id).toList());
        var worldKey = event.getTo().getWorld().key().asString();
        var toPack = worldPacks.get(worldKey);
        if (toPack == null) return;
        tryLoadPack(event.getPlayer(), toPack, worldKey, () -> {
            tempExceptions.add(event.getPlayer().getUniqueId());
            event.getPlayer().teleportAsync(event.getTo());
        }, () -> {
            event.getPlayer().sendMessage(Component.text("You need to accept the Resourcepack to go to that world!", NamedTextColor.RED));
        });
        event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGHEST)
    public void onWorldChange(PlayerTeleportEvent event) {
        onWorldChange((PlayerMoveEvent) event);
    }

    private static CompletableFuture<LoadResult> sendResourcePack(Audience audience, ResourcePackRequest request) {
        return CompletableFuture.supplyAsync(() -> {
            var latch = new CountDownLatch(request.packs().size());
            var failed = new AtomicBoolean(false);
            var accepted = new AtomicBoolean(true);

            var packs = request.packs().stream().map(ResourcePackInfo::id).collect(Collectors.toCollection(HashSet::new));
            audience.sendResourcePacks(
                ResourcePackRequest.resourcePackRequest(request)
                    .callback((uuid, status, aud) -> {
                        if (!packs.contains(uuid)) return;
                        switch (status) {
                            case FAILED_DOWNLOAD:
                            case FAILED_RELOAD:
                            case DISCARDED:
                            case INVALID_URL:
                                Bukkit.getLogger().severe("Failed to load resource pack for: " + audience);
                                failed.set(true);
                                break;
                            case DECLINED:
                                accepted.set(false);
                                break;
                            case SUCCESSFULLY_LOADED:
                                break;
                        }
                        latch.countDown();
                    })
            );
            try {
                latch.await(10, TimeUnit.MINUTES);
            } catch (InterruptedException e) {
                accepted.set(false);
            }
            return new LoadResult(latch.getCount() != 0, accepted.get(), failed.get());
        });
    }

    private record LoadResult(boolean timedOut, boolean accepted, boolean failed) {
    }

    @Override
    public boolean enable(PaperCommandManager commandManager) {
        if (!super.enable(commandManager)) return false; // should never fail
        config = new YamlFileConfig(plugin, "resourcepack-config.yml");
        return true;
    }

    @Override
    public void reload() {
        config.reload();
        var globalPacks = parsePacks(config.getMapList("global.packs"));
        if (globalPacks.isEmpty()) global = null;
        else
            global = ResourcePackRequest.resourcePackRequest()
                .packs(globalPacks)
                .required(config.getBoolean("global.required", false))
                .prompt(MiniMsgLegacyHybridSerializer.INSTANCE.deserialize(config.getString("global.prompt")))
                .build();
        var worlds = config.getConfigurationSection("worlds");
        worldPacks.clear();
        required.clear();
        if (worlds != null) {
            for (var worldName : worlds.getKeys(false)) {
                var key = Key.key(worldName).asString();
                var world = worlds.getConfigurationSection(worldName);
                var packs = parsePacks(world.getMapList("packs"));
                if (packs.isEmpty()) continue;
                worldPacks.put(key, ResourcePackRequest.resourcePackRequest()
                    .packs(packs)
                    .required(false)
                    .prompt(MiniMsgLegacyHybridSerializer.INSTANCE.deserialize(world.getString("prompt"))).build());
                if (world.getBoolean("required", false)) required.add(key);
            }
        }
    }

    private static List<ResourcePackInfo> parsePacks(List<Map<?, ?>> maps) {
        if (maps == null || maps.isEmpty()) return Collections.emptyList();
        var newPacks = new ArrayList<ResourcePackInfo>();
        for (Map<?, ?> map : maps) {
            if (!(map.get("name") instanceof String name)) continue;
            if (!(map.get("url") instanceof String url)) continue;
            if (!(map.get("hash") instanceof String hash)) continue;
            newPacks.add(ResourcePackInfo.resourcePackInfo(UUID.nameUUIDFromBytes(name.getBytes()), URI.create(url), hash));
        }
        return newPacks;
    }
}
