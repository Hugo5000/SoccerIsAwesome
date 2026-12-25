package at.iamsoccer.soccerisawesome;

import co.aikar.commands.PaperCommandManager;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import org.bukkit.Bukkit;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

public abstract class AbstractModule {
    private final String name;
    private final List<Listener> listeners;

    public final SoccerIsAwesomePlugin plugin;

    public AbstractModule(SoccerIsAwesomePlugin plugin, String name, Listener... listeners) {
        this.plugin = plugin;
        this.name = name;
        this.listeners = new ArrayList<>(listeners.length + 1);
        this.listeners.addAll(Arrays.asList(listeners));
        if (this instanceof Listener listener) {
            this.listeners.add(listener);
        }
    }

    public boolean enable(PaperCommandManager commandManager) {
        for (Listener listener : listeners) {
            Bukkit.getPluginManager().registerEvents(listener, plugin);
        }
        return true;
    }

    public final void reloadConfigAndModule() {
        plugin.saveDefaultConfig();
        plugin.reloadConfig();
        reload();
    }

    public boolean hasReloadLogic() {
        try {
            return !this.getClass().getMethod("reload").getDeclaringClass().equals(AbstractModule.class);
        } catch (NoSuchMethodException e) {
            return true;
        }
    }

    public void reload() {}

    public void lifecycleHandler(SoccerIsAwesomePlugin.ICommandRegistration register) {}
    public void shiaCommand(LiteralArgumentBuilder<CommandSourceStack> shiaCommand) {}

    public boolean disable(PaperCommandManager commandManager) {
        for (Listener listener : listeners) {
            HandlerList.unregisterAll(listener);
        }
        return true;
    }

    public final String getName() {
        return name;
    }

    public final void warn(String s) {
        plugin.warn(String.format("[%s] %s", name, s));
    }
    public final void info(String s) {
        plugin.info(String.format("[%s] %s", name, s));
    }
    public final void severe(String s, Throwable t) {
        plugin.severe(String.format("[%s] %s", name, s), t);
    }
    public final void severe(String s) {
        plugin.severe(String.format("[%s] %s", name, s));
    }
}
