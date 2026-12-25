package leaf.cosmere.surgebinding.common.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

import javax.annotation.Nullable;
import java.util.List;
import java.util.stream.Stream;

//glass forests by thaylen and lasting integrity
public class ShadesmarFloraFeature extends Feature<NoneFeatureConfiguration>
{
	private static final double BASE = 0.06;
	//shallow seas above teem with life
	private static final double SHALLOW = 3;
	private static final double FOREST = 2.5;
	private static final int FOREST_RADIUS = 1100;
	//its forest lies south of the fortress
	private static final int INTEGRITY_SOUTH = 900;
	private static final int NAMELESS_RADIUS = 1400;
	private static final double NAMELESS = 0.015;
	private static final int MAX_PER_CHUNK = 6;
	//keeps a mushroom tree's cap inside its chunk
	private static final int INSET = 3;

	public enum Kind
	{
		CRYSTAL, SHRUB, TREE
	}

	private static final List<Block> GLASS = Stream.of(
			Blocks.WHITE_STAINED_GLASS, Blocks.LIGHT_BLUE_STAINED_GLASS, Blocks.CYAN_STAINED_GLASS,
			Blocks.BLUE_STAINED_GLASS, Blocks.PURPLE_STAINED_GLASS, Blocks.MAGENTA_STAINED_GLASS,
			Blocks.PINK_STAINED_GLASS, Blocks.RED_STAINED_GLASS, Blocks.ORANGE_STAINED_GLASS,
			Blocks.YELLOW_STAINED_GLASS, Blocks.LIME_STAINED_GLASS, Blocks.GREEN_STAINED_GLASS,
			Blocks.GLASS, Blocks.TINTED_GLASS).toList();

	private static final List<Block> CRYSTALS = Stream.of(
			Blocks.AMETHYST_CLUSTER, Blocks.LARGE_AMETHYST_BUD, Blocks.MEDIUM_AMETHYST_BUD).toList();

	private record Places(@Nullable BlockPos thaylen, @Nullable BlockPos integrity, @Nullable BlockPos nameless)
	{
	}

	private static final class Lazy
	{
		private static final Places PLACES = new Places(
				RosharMap.get().physicalSites().get("thaylen_city"),
				RosharMap.get().cognitiveSites().get("lasting_integrity"),
				RosharMap.get().cognitiveSites().get("nameless"));
	}

	public ShadesmarFloraFeature()
	{
		super(NoneFeatureConfiguration.CODEC);
	}

	@Override
	public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context)
	{
		final WorldGenLevel level = context.level();
		final RandomSource rng = context.random();
		final int minX = context.origin().getX() & ~15;
		final int minZ = context.origin().getZ() & ~15;
		//towns stand on obsidian too
		if (!level.getChunk(minX >> 4, minZ >> 4).getAllReferences().isEmpty())
		{
			return false;
		}
		final double density = density(minX + 8, minZ + 8);
		int count = Math.min(MAX_PER_CHUNK, Mth.floor(density) + (rng.nextDouble() < Mth.frac(density) ? 1 : 0));
		final boolean barren = density <= NAMELESS;
		final boolean forest = density >= 1;
		boolean placed = false;
		while (count-- > 0)
		{
			final int x = minX + INSET + rng.nextInt(16 - 2 * INSET);
			final int z = minZ + INSET + rng.nextInt(16 - 2 * INSET);
			final int y = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
			final Kind kind = barren ? Kind.CRYSTAL : pick(rng, forest);
			placed |= grow(level, rng, new BlockPos(x, y, z), kind);
		}
		return placed;
	}

	private static Kind pick(RandomSource rng, boolean forest)
	{
		final float roll = rng.nextFloat();
		if (forest)
		{
			return roll < 0.55f ? Kind.TREE : roll < 0.85f ? Kind.SHRUB : Kind.CRYSTAL;
		}
		return roll < 0.15f ? Kind.TREE : roll < 0.55f ? Kind.SHRUB : Kind.CRYSTAL;
	}

	public static double density(int x, int z)
	{
		final Places places = Lazy.PLACES;
		if (near(places.nameless(), 0, x, z, NAMELESS_RADIUS) > 0)
		{
			return NAMELESS;
		}
		final RosharRegion above = RosharMap.get().regionAt(x, z);
		final boolean shallow = above == RosharRegion.RESHI_SEA || above == RosharRegion.PURELAKE;
		final double open = BASE * (shallow ? SHALLOW : 1);
		final double forest = Math.max(
				near(places.thaylen(), 0, x, z, FOREST_RADIUS),
				near(places.integrity(), INTEGRITY_SOUTH, x, z, FOREST_RADIUS));
		return open + (FOREST - open) * forest;
	}

	private static double near(@Nullable BlockPos site, int south, int x, int z, int radius)
	{
		if (site == null)
		{
			return 0;
		}
		final double dx = x - site.getX();
		final double dz = z - (site.getZ() + south);
		final double d = Math.sqrt(dx * dx + dz * dz) / radius;
		if (d >= 1)
		{
			return 0;
		}
		final double s = 1 - d;
		return s * s * (3 - 2 * s);
	}

	public static boolean grow(WorldGenLevel level, RandomSource rng, BlockPos pos, Kind kind)
	{
		final BlockState ground = level.getBlockState(pos.below());
		if (!(ground.is(Blocks.OBSIDIAN) || ground.is(Blocks.CRYING_OBSIDIAN)) || !level.isEmptyBlock(pos))
		{
			return false;
		}
		switch (kind)
		{
			case CRYSTAL -> crystal(level, rng, pos);
			case SHRUB -> shrub(level, rng, pos);
			case TREE -> tree(level, rng, pos);
		}
		return true;
	}

	private static void crystal(WorldGenLevel level, RandomSource rng, BlockPos pos)
	{
		set(level, pos, cluster(rng));
		for (Direction d : Direction.Plane.HORIZONTAL)
		{
			final BlockPos side = pos.relative(d);
			if (rng.nextInt(3) == 0 && level.isEmptyBlock(side)
					&& level.getBlockState(side.below()).isFaceSturdy(level, side.below(), Direction.UP))
			{
				set(level, side, Blocks.SMALL_AMETHYST_BUD.defaultBlockState()
						.setValue(AmethystClusterBlock.FACING, Direction.UP));
			}
		}
	}

	private static void shrub(WorldGenLevel level, RandomSource rng, BlockPos pos)
	{
		final BlockState glass = glass(rng);
		set(level, pos, glass);
		final int extra = 1 + rng.nextInt(3);
		for (int i = 0; i < extra; i++)
		{
			final Direction d = Direction.Plane.HORIZONTAL.getRandomDirection(rng);
			final BlockPos side = pos.relative(d);
			if (level.isEmptyBlock(side))
			{
				set(level, side, glass);
			}
		}
		if (rng.nextBoolean() && level.isEmptyBlock(pos.above()))
		{
			set(level, pos.above(), cluster(rng));
		}
	}

	private static void tree(WorldGenLevel level, RandomSource rng, BlockPos pos)
	{
		final int height = 3 + rng.nextInt(4);
		final BlockState stem = rng.nextInt(3) == 0 ? Blocks.TINTED_GLASS.defaultBlockState() : glass(rng);
		final BlockState cap = glass(rng);
		final int radius = height > 4 ? 3 : 2;
		final BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		//a stem would cut through the overhang
		for (int y = 1; y <= height; y++)
		{
			if (!level.isEmptyBlock(p.setWithOffset(pos, 0, y, 0)))
			{
				shrub(level, rng, pos);
				return;
			}
		}
		for (int y = 0; y < height; y++)
		{
			set(level, p.setWithOffset(pos, 0, y, 0), stem);
		}
		for (int dx = -radius; dx <= radius; dx++)
		{
			for (int dz = -radius; dz <= radius; dz++)
			{
				final int d2 = dx * dx + dz * dz;
				if (d2 > radius * radius + 1)
				{
					continue;
				}
				p.setWithOffset(pos, dx, height, dz);
				if (level.isEmptyBlock(p))
				{
					set(level, p, cap);
				}
				if (d2 >= radius * radius - 1)
				{
					p.move(Direction.DOWN);
					if (level.isEmptyBlock(p))
					{
						set(level, p, cap);
					}
				}
			}
		}
	}

	private static BlockState glass(RandomSource rng)
	{
		return GLASS.get(rng.nextInt(GLASS.size())).defaultBlockState();
	}

	private static BlockState cluster(RandomSource rng)
	{
		return CRYSTALS.get(rng.nextInt(CRYSTALS.size())).defaultBlockState()
				.setValue(AmethystClusterBlock.FACING, Direction.UP);
	}

	private static void set(WorldGenLevel level, BlockPos pos, BlockState state)
	{
		level.setBlock(pos, state, Block.UPDATE_CLIENTS);
	}
}
