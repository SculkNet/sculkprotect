package net.sculknet.sculkprotect.api;

import java.util.List;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import com.mojang.brigadier.tree.LiteralCommandNode;

public interface CommandExtension extends SculkProtectExtension {
    List<CommandBuilder> registerSubcommands(CommandBuildContext context);

    interface CommandBuilder {
        LiteralCommandNode<CommandSourceStack> build();
    }
}
