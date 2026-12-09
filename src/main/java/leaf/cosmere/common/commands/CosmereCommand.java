/*
 * File updated ~ 24 - 4 - 2021 ~ Leaf
 *
 * Special thank you to the New Tardis Mod team.
 * That mod taught me how to correctly add new commands, among other things!
 * https://tardis-mod.com/books/home/page/links#bkmrk-source
 */

package leaf.cosmere.common.commands;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import leaf.cosmere.common.Cosmere;
import leaf.cosmere.common.commands.subcommands.*;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;


public class CosmereCommand
{

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher)
	{
		dispatcher.register(Commands.literal(Cosmere.MODID)
				.then(EyeCommand.register(dispatcher))
				.then(ManifestationCommand.register(dispatcher))
				.then(CosmereEffectCommand.register(dispatcher))
				.then(ChooseMetalbornPowersCommand.register(dispatcher))
				.then(StructureCommand.register(dispatcher))
		);
		dispatcher.register(debug(Commands.literal(Cosmere.MODID)
				.then(SummonCommand.register(dispatcher))));
	}

	public static LiteralArgumentBuilder<CommandSourceStack> debug(ArgumentBuilder<CommandSourceStack, ?> module)
	{
		return Commands.literal(Cosmere.MODID)
				.then(Commands.literal("debug")
						.requires(context -> context.hasPermission(2))
						.then(module));
	}
}
