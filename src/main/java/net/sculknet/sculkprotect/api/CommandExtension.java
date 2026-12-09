package net.sculknet.sculkprotect.api;

import java.util.List;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import com.mojang.brigadier.tree.LiteralCommandNode;

public interface CommandExtension extends SculkProtectExtension {
    List<CommandBuilder> registerSubcommands();

    interface CommandBuilder {
        LiteralCommandNode<CommandSourceStack> build();
    }
}
