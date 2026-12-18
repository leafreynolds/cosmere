package leaf.cosmere.surgebinding.common.worldgen;

import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.registries.SurgebindingBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

//chasmfiends pupate near narak, the tower most of all
public class ChrysalisFeature extends Feature<NoneFeatureConfiguration>
{
	public static final ResourceKey<Biome> PLATEAUS =
			ResourceKey.create(Registries.BIOME, Surgebinding.rl("shattered_plains"));
	public static final int PLATEAU_ODDS = 1500;
	public static final int TOWER_ODDS = 400;
	//fraction of the plains' radius
	public static final double CENTRE = 0.5;
	public static final double CAMP_CLEAR = 600;
	private static final double TOWER_INSET = 8;
	public static final double WIDE = 7;
	public static final int TALL = 18;
	public static final int SINK = 2;
	private static final double BULGE = 0.18;

	public ChrysalisFeature()
	{
		super(NoneFeatureConfiguration.CODEC);
	}

	public static double chance(int x, int z)
	{
		final RosharMap map = RosharMap.get();
		final BlockPos narak = map.narakSite();
		if (Math.hypot(x - narak.getX(), z - narak.getZ()) > CENTRE * map.shatteredRadius()
				|| ShatteredPattern.fromCrater(x, z) < CAMP_CLEAR)
		{
			return 0;
		}
		return ShatteredPattern.towerEdge(x, z) < -TOWER_INSET ? 1.0 / TOWER_ODDS : 1.0 / PLATEAU_ODDS;
	}

	@Override
	public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context)
	{
		final RandomSource random = context.random();
		final BlockPos origin = context.origin();
		//placed by command
		if (!(context.level() instanceof WorldGenRegion))
		{
			if (!context.level().getBlockState(origin.below()).isSolid())
			{
				return false;
			}
			build(context.level(), origin);
			return true;
		}
		//one cheap roll skips the lookups for most chunks
		final int roll = random.nextInt(PLATEAU_ODDS);
		if (roll >= PLATEAU_ODDS / TOWER_ODDS)
		{
			return false;
		}
		final int x = origin.getX();
		final int z = origin.getZ();
		final double odds = chance(x, z);
		if (odds == 0 || (roll != 0 && odds < 1.0 / TOWER_ODDS))
		{
			return false;
		}
		final WorldGenLevel level = context.level();
		final int top = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
		final BlockPos ground = new BlockPos(x, top - 1, z);
		if (!level.getBiome(ground).is(PLATEAUS)
				|| !level.getBlockState(ground).isSolid()
				|| ShatteredPattern.inChasm(x, z))
		{
			return false;
		}
		build(level, ground.above());
		return true;
	}

	private static double radius(double fromBottom)
	{
		final double t = 2 * fromBottom / TALL - 1;
		if (t <= -1 || t >= 1)
		{
			return 0;
		}
		return WIDE * Math.sqrt(1 - t * t) * (1 - BULGE * t);
	}

	public static void build(WorldGenLevel level, BlockPos base)
	{
		final BlockState shell = SurgebindingBlocks.CHASMFIEND_CHRYSALIS.getBlock().defaultBlockState();
		final BlockState core = SurgebindingBlocks.CHASMFIEND_CHRYSALIS_CORE.getBlock().defaultBlockState();
		final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		final int reach = (int) Math.ceil(WIDE * (1 + BULGE));
		for (int dy = -SINK; dy < TALL - SINK; dy++)
		{
			final double r = radius(dy + SINK + 0.5);
			for (int dx = -reach; dx <= reach; dx++)
			{
				for (int dz = -reach; dz <= reach; dz++)
				{
					if (dx * dx + dz * dz <= r * r)
					{
						pos.setWithOffset(base, dx, dy, dz);
						level.setBlock(pos, shell, 2);
					}
				}
			}
		}
		level.setBlock(base.above(), core, 2);
	}
}
