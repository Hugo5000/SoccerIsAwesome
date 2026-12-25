package at.iamsoccer.soccerisawesome.effectItems;

import com.destroystokyo.paper.event.player.PlayerArmorChangeEvent;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.UUID;

public class EffectItemListener implements Listener {
    private final JavaPlugin plugin;

    private final HashMap<UUID, EnumMap<EquipmentSlot, BukkitTask>> effectRunables = new HashMap<>();

    public EffectItemListener(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onPlayerChangeArmor(PlayerArmorChangeEvent event) {
        effectRunables.computeIfPresent(event.getPlayer().getUniqueId(), (uuid, runnables) -> {
            runnables.computeIfPresent(event.getSlot(), (slot, runnable) -> {
                runnable.cancel();
                return null;
            });
            if (runnables.isEmpty()) return null;
            return runnables;
        });

        @Nullable var longs = event.getNewItem().getPersistentDataContainer().get(EffectItemEnchantModule.LIMITED_TO, PersistentDataType.LONG_ARRAY);
        if(longs != null) {
            var uuid = new UUID(longs[0], longs[1]);
            if(!uuid.equals(event.getPlayer().getUniqueId())) return;
        }
        var effectEnchants = new ArrayList<PotionEffect>();
        event.getNewItem().getEnchantments().forEach((enchantment, level) -> {
            @Nullable var effect = RegistryAccess.registryAccess().getRegistry(RegistryKey.MOB_EFFECT).get(enchantment.key());
            if (effect == null) return;
            effectEnchants.add(effect.createEffect(40, level - 1)
                .withAmbient(true)
                .withIcon(true)
                .withParticles(true)
            );
        });
        if (effectEnchants.isEmpty()) return;
        var active = effectRunables.compute(event.getPlayer().getUniqueId(), (uuid, old) -> old != null ? old : new EnumMap<>(EquipmentSlot.class));
        active.put(event.getSlot(), Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            effectEnchants.forEach(effect -> effect.apply(event.getPlayer()));
        }, 0, 20));
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onPlayerLeave(PlayerQuitEvent event) {
        effectRunables.computeIfPresent(event.getPlayer().getUniqueId(), (uuid, runnables) -> {
            runnables.forEach((slot, runnable) -> runnable.cancel());
            return null;
        });
    }
}
