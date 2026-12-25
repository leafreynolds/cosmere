/*
 * File updated ~ 4 - 2 - 2025 ~ Leaf
 */

package leaf.cosmere.surgebinding.common.commands;

import com.mojang.brigadier.CommandDispatcher;
import leaf.cosmere.common.commands.CosmereCommand;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.commands.subcommands.HeraldCommand;
import leaf.cosmere.surgebinding.common.commands.subcommands.LocationCommand;
import leaf.cosmere.surgebinding.common.commands.subcommands.StormCommand;
import leaf.cosmere.surgebinding.common.commands.subcommands.TestKitCommand;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;


public class SurgebindingCommands
{

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher)
	{
		dispatcher.register(CosmereCommand.debug(Commands.literal(Surgebinding.MODID)
				.then(HeraldCommand.register(dispatcher))
				.then(TestKitCommand.register(dispatcher))
				.then(LocationCommand.register(dispatcher))
				.then(StormCommand.register(dispatcher))));
	}
}
