package leaf.cosmere.surgebinding.common.commands.subcommands;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import leaf.cosmere.api.Roshar;
import leaf.cosmere.common.cap.entity.SpiritwebCapability;
import leaf.cosmere.common.commands.subcommands.ModCommand;
import leaf.cosmere.surgebinding.common.capabilities.SurgebindingSpiritwebSubmodule;
import leaf.cosmere.surgebinding.common.commands.arguments.RadiantOrderArgumentType;
import leaf.cosmere.surgebinding.common.gems.Sphere;
import leaf.cosmere.surgebinding.common.investiture.Stormlight;
import leaf.cosmere.surgebinding.common.registries.SurgebindingItems;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.Collection;
import java.util.List;

//dev kit for trying an order
public class TestKitCommand extends ModCommand
{
	private static final int SPHERES = 16;

	public static ArgumentBuilder<CommandSourceStack, ?> register(CommandDispatcher<CommandSourceStack> dispatcher)
	{
		return Commands.literal("kit")
				.then(Commands.argument("order", RadiantOrderArgumentType.createArgument())
						.executes(c -> giveKit(c, List.of(c.getSource().getPlayerOrException())))
						.then(Commands.argument("target", EntityArgument.players())
								.executes(c -> giveKit(c, EntityArgument.getPlayers(c, "target")))));
	}

	private static int giveKit(CommandContext<CommandSourceStack> context, Collection<ServerPlayer> players)
	{
		Roshar.RadiantOrder order = context.getArgument("order", Roshar.RadiantOrder.class);
		Roshar.Gemstone gem = order.getGemstone();

		for (ServerPlayer player : players)
		{
			SpiritwebCapability.get(player).ifPresent(spiritweb ->
			{
				SurgebindingSpiritwebSubmodule.getSubmodule(spiritweb).setHerald(true);
				spiritweb.syncToClients(player);
			});

			give(player, new ItemStack(SurgebindingItems.HONORBLADES.get(order).get()));
			give(player, filled(SurgebindingItems.sphere(Sphere.BROAM, gem).get().getDefaultInstance()));
			give(player, filled(SurgebindingItems.sphere(Sphere.MARK, gem).get().getDefaultInstance()));

			context.getSource().sendSuccess(() -> Component.translatable(
					"command.surgebinding.test.kit", order.getName(), player.getDisplayName()), true);
		}
		return players.size();
	}

	private static ItemStack filled(ItemStack stack)
	{
		stack.setCount(SPHERES);
		Stormlight.insert(stack, Long.MAX_VALUE / 2, false);
		return stack;
	}

	//full inventory drops at feet
	private static void give(ServerPlayer player, ItemStack stack)
	{
		if (!player.getInventory().add(stack))
		{
			player.drop(stack, false);
		}
	}

	@Override
	public int run(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
	{
		return SINGLE_SUCCESS;
	}
}
