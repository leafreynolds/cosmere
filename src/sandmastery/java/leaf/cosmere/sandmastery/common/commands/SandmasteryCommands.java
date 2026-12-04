package leaf.cosmere.sandmastery.common.commands;

import com.mojang.brigadier.CommandDispatcher;
import leaf.cosmere.common.commands.CosmereCommand;
import leaf.cosmere.sandmastery.common.Sandmastery;
import leaf.cosmere.sandmastery.common.commands.subcommands.AddOvermasteryCommand;
import leaf.cosmere.sandmastery.common.commands.subcommands.ClearOvermasteryCommand;
import leaf.cosmere.sandmastery.common.commands.subcommands.DiemCommand;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;

public class SandmasteryCommands
{
	public static void register(CommandDispatcher<CommandSourceStack> dispatcher)
	{
		dispatcher.register(CosmereCommand.debug(Commands.literal(Sandmastery.MODID)
				.then(AddOvermasteryCommand.register(dispatcher))
				.then(ClearOvermasteryCommand.register(dispatcher))
				.then(DiemCommand.register(dispatcher))));
	}
}
