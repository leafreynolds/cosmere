/*
 * File updated ~ 13 - 11 - 2023 ~ Leaf
 */

package leaf.cosmere.allomancy.common.commands;

import com.mojang.brigadier.CommandDispatcher;
import leaf.cosmere.allomancy.common.Allomancy;
import leaf.cosmere.allomancy.common.commands.subcommands.FillMetalReservesCommand;
import leaf.cosmere.allomancy.common.commands.subcommands.MistsCommand;
import leaf.cosmere.common.commands.CosmereCommand;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;


public class AllomancyCommands
{

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher)
	{
		dispatcher.register(CosmereCommand.debug(Commands.literal(Allomancy.MODID)
				.then(FillMetalReservesCommand.register(dispatcher))
				.then(MistsCommand.register())));
	}
}
