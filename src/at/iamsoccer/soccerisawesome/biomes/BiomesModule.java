package at.iamsoccer.soccerisawesome.biomes;

import at.iamsoccer.soccerisawesome.AbstractModule;
import at.iamsoccer.soccerisawesome.SoccerIsAwesomePlugin;
import co.aikar.commands.PaperCommandManager;
import com.mojang.brigadier.Command;
import dev.wyck.biome.CustomBiome;
import dev.wyck.keys.ResourceKey;
import io.papermc.paper.command.brigadier.Commands;
import org.bukkit.entity.Player;

import java.util.Collections;

public class BiomesModule extends AbstractModule {
    private final BiomeDialogFactory biomeDialogFactory = new BiomeDialogFactory();
    public BiomesModule(SoccerIsAwesomePlugin plugin) {
        super(plugin, "Biomes");
    }

    @Override
    public boolean enable(PaperCommandManager commandManager) {
        if(!super.enable(commandManager)) return false;

        CustomBiome.builder(ResourceKey.of("shia", "custom"))
            .build()
            .register();

        return true;
    }

    @Override
    public void lifecycleHandler(SoccerIsAwesomePlugin.ICommandRegistration register) {
        register.register(Commands.literal("biomes")
                .requires(css -> css.getSender() instanceof Player player && player.hasPermission("shia.biomes"))
            .executes(ctx -> {
                var player = (Player)ctx.getSource().getSender();
                biomeDialogFactory.open(player);
                return Command.SINGLE_SUCCESS;
        }).build(), "Allows modification of biomes", Collections.emptyList());
    }
}
