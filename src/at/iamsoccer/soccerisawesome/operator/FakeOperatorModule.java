package at.iamsoccer.soccerisawesome.operator;

import at.iamsoccer.soccerisawesome.AbstractModule;
import at.iamsoccer.soccerisawesome.SoccerIsAwesomePlugin;
import co.aikar.commands.PaperCommandManager;
import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.event.context.ContextUpdateEvent;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;

public class FakeOperatorModule extends AbstractModule implements Listener {
    private static final byte OP_LEVEL_FOR_STUFFS = 2;

    public FakeOperatorModule(SoccerIsAwesomePlugin plugin) {
        super(plugin, "FakeOperator");
    }

    @Override
    public boolean enable(PaperCommandManager commandManager) {
        if(!super.enable(commandManager)) return false;

        if(Bukkit.getPluginManager().isPluginEnabled("LuckPerms")) {
            LuckPerms api = LuckPermsProvider.get();
            api.getEventBus().subscribe(ContextUpdateEvent.class, event -> {
                event.getSubject(Player.class).ifPresent(player -> {
                    if (player.hasPermission("shia.fakeop")) {
                        player.sendOpLevel(OP_LEVEL_FOR_STUFFS);
                    }
                });
            });
        }
        return true;
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (player.hasPermission("shia.fakeop")) {
            player.sendOpLevel(OP_LEVEL_FOR_STUFFS);
        }
    }
}
