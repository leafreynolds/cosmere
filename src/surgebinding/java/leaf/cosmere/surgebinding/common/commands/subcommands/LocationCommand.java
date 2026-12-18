package leaf.cosmere.surgebinding.common.commands.subcommands;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import leaf.cosmere.common.commands.subcommands.ModCommand;
import leaf.cosmere.surgebinding.common.registries.SurgebindingDimensions;
import leaf.cosmere.surgebinding.common.worldgen.RosharMap;
import leaf.cosmere.surgebinding.common.worldgen.oathgate.OathgateSites;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

//roshar locations ish
public class LocationCommand extends ModCommand
{
	public static ArgumentBuilder<CommandSourceStack, ?> register(CommandDispatcher<CommandSourceStack> dispatcher)
	{
		return Commands.literal("location")
				.then(realm("roshar", SurgebindingDimensions.ROSHAR_DIM_KEY))
				.then(realm("shadesmar", SurgebindingDimensions.SHADESMAR_DIM_KEY));
	}

	private static ArgumentBuilder<CommandSourceStack, ?> realm(String name, ResourceKey<Level> dim)
	{
		return Commands.literal(name)
				.then(Commands.argument("site", StringArgumentType.word())
						.suggests((c, b) -> SharedSuggestionProvider.suggest(
								c.getSource().getLevel().dimension() == dim ? sites(dim).keySet() : List.of(), b))
						.executes(c -> sendTo(c, dim, List.of(c.getSource().getPlayerOrException())))
						.then(Commands.argument("target", EntityArgument.players())
								.executes(c -> sendTo(c, dim, EntityArgument.getPlayers(c, "target")))));
	}

	public static Map<String, BlockPos> sites(ResourceKey<Level> dim)
	{
		RosharMap map = RosharMap.get();
		Map<String, BlockPos> out = new TreeMap<>();
		if (dim == SurgebindingDimensions.SHADESMAR_DIM_KEY)
		{
			out.putAll(map.cognitiveSites());
			return out;
		}
		if (dim != SurgebindingDimensions.ROSHAR_DIM_KEY)
		{
			return out;
		}
		out.putAll(map.physicalSites());
		out.put(OathgateSites.URITHIRU, map.urithiruSite());
		out.put("urithiru_ring", OathgateSites.ringCentre());
		OathgateSites.urithiru().forEach(s -> out.put(s.name(), new BlockPos(s.x(), 0, s.z())));
		return out;
	}

	//null when a player standing in here may jump to a site of that realm
	public static Component refusal(ResourceKey<Level> here, ResourceKey<Level> dim)
	{
		if (here == dim)
		{
			return null;
		}
		String realm = dim.location().getPath();
		return Component.translatableWithFallback("command.surgebinding.test.location.wrong_realm",
				"%s sites can only be reached from inside %s, not from %s",
				realm, realm, here.location().toString());
	}

	private static int sendTo(CommandContext<CommandSourceStack> context, ResourceKey<Level> dim,
	                          Collection<ServerPlayer> players)
	{
		String site = StringArgumentType.getString(context, "site");
		BlockPos at = sites(dim).get(site);
		if (at == null)
		{
			context.getSource().sendFailure(Component.translatableWithFallback(
					"command.surgebinding.test.location.unknown", "No %s site called %s",
					dim.location().getPath(), site));
			return 0;
		}
		ServerLevel level = context.getSource().getServer().getLevel(dim);
		if (level == null)
		{
			return 0;
		}

		//load first, unloaded columns read as min y
		level.getChunk(at.getX() >> 4, at.getZ() >> 4);
		int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ());
		int sent = 0;
		for (ServerPlayer player : players)
		{
			Component refused = refusal(player.level().dimension(), dim);
			if (refused != null)
			{
				context.getSource().sendFailure(refused);
				continue;
			}
			player.teleportTo(level, at.getX() + 0.5, y, at.getZ() + 0.5, player.getYRot(), player.getXRot());
			player.resetFallDistance();
			context.getSource().sendSuccess(() -> Component.translatableWithFallback(
					"command.surgebinding.test.location", "Sent %s to %s in %s",
					player.getDisplayName(), site, dim.location().getPath()), true);
			sent++;
		}
		return sent;
	}

	@Override
	public int run(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
	{
		return SINGLE_SUCCESS;
	}
}
