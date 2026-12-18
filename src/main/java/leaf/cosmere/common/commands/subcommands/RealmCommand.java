package leaf.cosmere.common.commands.subcommands;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FluidState;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

//hop to any dimension near the same spot, landing like spreadplayers on safe ground
public class RealmCommand
{
	//how far to look round the target for dry ground
	public static final int SEARCH = 24;
	//offsets nearest first, so the first safe one is the closest
	private static final List<int[]> RINGS = rings(SEARCH);
	//no ceiling to scan under
	public static final int OPEN_SKY = Integer.MAX_VALUE;

	public static ArgumentBuilder<CommandSourceStack, ?> register()
	{
		return Commands.literal("realm")
				.requires(source -> source.hasPermission(2))
				.executes(RealmCommand::list)
				.then(Commands.argument("realm", StringArgumentType.greedyString())
						.suggests((c, b) -> SharedSuggestionProvider.suggest(
								names(c.getSource().getServer()).keySet(), b))
						.executes(RealmCommand::go));
	}

	//short names for every level, the full id where two share a name
	public static Map<String, ResourceKey<Level>> names(MinecraftServer server)
	{
		final Map<String, List<ResourceKey<Level>>> byShort = new LinkedHashMap<>();
		for (ResourceKey<Level> key : server.levelKeys())
		{
			byShort.computeIfAbsent(shortName(key), k -> new ArrayList<>()).add(key);
		}
		final Map<String, ResourceKey<Level>> out = new LinkedHashMap<>();
		byShort.forEach((name, keys) ->
		{
			if (keys.size() == 1)
			{
				out.put(name, keys.getFirst());
			}
			else
			{
				keys.forEach(k -> out.put(k.location().toString(), k));
			}
		});
		return out;
	}

	private static String shortName(ResourceKey<Level> key)
	{
		final String path = key.location().getPath();
		return path.startsWith("the_") ? path.substring(4) : path;
	}

	private static int list(CommandContext<CommandSourceStack> context)
	{
		final String all = String.join(", ", names(context.getSource().getServer()).keySet());
		context.getSource().sendSuccess(() -> Component.translatable("command.cosmere.realm.list", all), false);
		return 1;
	}

	private static int go(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
	{
		final ServerPlayer player = context.getSource().getPlayerOrException();
		final MinecraftServer server = context.getSource().getServer();
		final String asked = StringArgumentType.getString(context, "realm").trim();
		ResourceKey<Level> to = names(server).get(asked);
		if (to == null)
		{
			//the full id always works too
			to = server.levelKeys().stream()
					.filter(k -> k.location().toString().equals(asked))
					.findFirst().orElse(null);
		}
		final ServerLevel level = to == null ? null : server.getLevel(to);
		if (level == null)
		{
			context.getSource().sendFailure(Component.translatable("command.cosmere.realm.unknown", asked));
			return 0;
		}
		final String name = to.location().toString();
		//nether distances shrink like a portal trip
		final double scale = DimensionType.getTeleportationScale(player.level().dimensionType(),
				level.dimensionType());
		final int x = clampToBorder(level, Mth.floor(player.getX() * scale), true);
		final int z = clampToBorder(level, Mth.floor(player.getZ() * scale), false);
		final BlockPos spot = landing(level, x, z);
		if (spot == null)
		{
			context.getSource().sendFailure(Component.translatable("command.cosmere.realm.no_ground", name));
			return 0;
		}
		player.teleportTo(level, spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5,
				player.getYRot(), player.getXRot());
		player.resetFallDistance();
		context.getSource().sendSuccess(() -> Component.translatable("command.cosmere.realm",
				name, spot.getX(), spot.getY(), spot.getZ()), true);
		return 1;
	}

	private static int clampToBorder(ServerLevel level, int v, boolean x)
	{
		final var border = level.getWorldBorder();
		final double min = x ? border.getMinX() : border.getMinZ();
		final double max = x ? border.getMaxX() : border.getMaxZ();
		return Mth.clamp(v, Mth.ceil(min) + 1, Mth.floor(max) - 2);
	}

	//dry ground near the spot, then wet but not lava on the spot, then dry ground near spawn
	@Nullable
	public static BlockPos landing(ServerLevel level, int x, int z)
	{
		final int top = ceilingTop(level);
		final BlockPos near = safeSpot(level, x, z, SEARCH, false, top);
		if (near != null)
		{
			return near;
		}
		final BlockPos wet = safeSpot(level, x, z, 0, true, top);
		if (wet != null)
		{
			return wet;
		}
		//the end shares the overworld spawn, its main island sits at the origin
		final BlockPos spawn = level.dimension() == Level.END ? BlockPos.ZERO : level.getSharedSpawnPos();
		return safeSpot(level, spawn.getX(), spawn.getZ(), SEARCH, false, top);
	}

	//scan from under the roof for dimensions that have one
	public static int ceilingTop(ServerLevel level)
	{
		return level.dimensionType().hasCeiling()
		       ? Math.min(level.getMinBuildHeight() + level.getLogicalHeight(), level.getMaxBuildHeight()) - 1
		       : OPEN_SKY;
	}

	//feet spot nearest x z, wet allows standing in a still pool that isn't lava
	@Nullable
	public static BlockPos safeSpot(ServerLevel level, int x, int z, int radius, boolean wetOk, int ceilingTop)
	{
		for (int[] o : RINGS)
		{
			if (Math.max(Math.abs(o[0]), Math.abs(o[1])) > radius)
			{
				continue;
			}
			final BlockPos at = column(level, x + o[0], z + o[1], wetOk, ceilingTop);
			if (at != null)
			{
				return at;
			}
		}
		return null;
	}

	@Nullable
	private static BlockPos column(ServerLevel level, int x, int z, boolean wetOk, int ceilingTop)
	{
		//load first, unloaded columns read as min y
		level.getChunk(x >> 4, z >> 4);
		if (ceilingTop == OPEN_SKY)
		{
			final int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
			if (y <= level.getMinBuildHeight() || y + 1 >= level.getMaxBuildHeight())
			{
				return null;
			}
			final BlockPos feet = new BlockPos(x, y, z);
			return standable(level, feet, wetOk) ? feet : null;
		}
		//top down under the roof, the first gap with ground is the highest cave floor
		final BlockPos.MutableBlockPos feet = new BlockPos.MutableBlockPos(x, ceilingTop - 1, z);
		for (; feet.getY() > level.getMinBuildHeight(); feet.move(Direction.DOWN))
		{
			if (standable(level, feet, wetOk))
			{
				return feet.immutable();
			}
		}
		return null;
	}

	private static boolean standable(ServerLevel level, BlockPos feet, boolean wetOk)
	{
		final BlockPos below = feet.below();
		final BlockState ground = level.getBlockState(below);
		if (!clear(level, feet, wetOk) || !clear(level, feet.above(), false) || hurts(ground))
		{
			return false;
		}
		final FluidState pool = ground.getFluidState();
		if (pool.isEmpty())
		{
			return ground.isFaceSturdy(level, below, Direction.UP);
		}
		return wetOk && !pool.is(FluidTags.LAVA);
	}

	//room to stand, no fire, wet only when allowed and never lava
	private static boolean clear(ServerLevel level, BlockPos pos, boolean wetOk)
	{
		final BlockState state = level.getBlockState(pos);
		final FluidState fluid = state.getFluidState();
		if (!fluid.isEmpty() && (!wetOk || fluid.is(FluidTags.LAVA)))
		{
			return false;
		}
		return state.getCollisionShape(level, pos).isEmpty() && !state.is(BlockTags.FIRE)
				&& !state.is(Blocks.SWEET_BERRY_BUSH) && !state.is(Blocks.POWDER_SNOW);
	}

	private static boolean hurts(BlockState ground)
	{
		return ground.is(Blocks.MAGMA_BLOCK) || ground.is(BlockTags.CAMPFIRES) || ground.is(Blocks.CACTUS)
				|| ground.getFluidState().is(FluidTags.LAVA);
	}

	private static List<int[]> rings(int radius)
	{
		final List<int[]> out = new ArrayList<>();
		for (int dx = -radius; dx <= radius; dx++)
		{
			for (int dz = -radius; dz <= radius; dz++)
			{
				out.add(new int[]{dx, dz});
			}
		}
		out.sort(Comparator.comparingInt(o -> o[0] * o[0] + o[1] * o[1]));
		return out;
	}
}
