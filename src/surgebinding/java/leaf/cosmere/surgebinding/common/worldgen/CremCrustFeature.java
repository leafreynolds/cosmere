package leaf.cosmere.surgebinding.common.worldgen;

import leaf.cosmere.surgebinding.common.highstorm.HighstormSchedule;
import leaf.cosmere.surgebinding.common.highstorm.HighstormSettings;
import leaf.cosmere.surgebinding.common.highstorm.StormShelter;
import leaf.cosmere.surgebinding.common.registries.SurgebindingTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import leaf.cosmere.surgebinding.common.Surgebinding;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import leaf.cosmere.surgebinding.common.registries.SurgebindingBlocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.synth.PerlinSimplexNoise;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import leaf.cosmere.surgebinding.common.worldgen.oathgate.OathgateKind;
import leaf.cosmere.surgebinding.common.worldgen.oathgate.OathgatePiece;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;

//ages of storms left a crust of packed crem
public class CremCrustFeature extends Feature<CremCrustConfiguration>
{
	private static final TagKey<Block> ROSHAR_PLANTS = TagKey.create(Registries.BLOCK, Surgebinding.rl("roshar_plants"));
	//vanilla's biome info noise, which is marked for removal
	private static final PerlinSimplexNoise NOISE =
			new PerlinSimplexNoise(new WorldgenRandom(new LegacyRandomSource(2345L)), List.of(0));
	private static final double PATCH = 0.04;
	//strong storms leave few bare gaps
	private static final double BARE_EAST = -0.85;
	private static final double BARE_WEST = 0.1;
	private static final double CLUSTER = 0.004;
	private static final double CLUSTER_EDGE = 0.6;
	private static final double DETAIL = 0.07;
	private static final int SKIN = 2;
	//smooths over battlements
	private static final int CREST = SKIN + 1;
	//fills alcoves but not rooms past doorways
	private static final int RECESS = 1;
	private static final int SIDE_RAMP = 3;
	//storms come from the east
	private static final int WINDWARD = 4;
	//leaves deep drops open like a moat
	private static final int RAMP_RISE = 20;
	private static final int MARGIN = SKIN + SIDE_RAMP + WINDWARD;

	public CremCrustFeature()
	{
		super(CremCrustConfiguration.CODEC);
	}

	@Override
	public boolean place(FeaturePlaceContext<CremCrustConfiguration> context)
	{
		final WorldGenLevel level = context.level();
		final BlockPos origin = context.origin();
		final int minX = origin.getX() & ~15;
		final int minZ = origin.getZ() & ~15;
		final int topY = HighstormSettings.fromConfig().topY();
		final List<OathgatePiece> gates = new ArrayList<>();
		final List<BoundingBox> builds = structuresNear(level, origin, gates);
		final boolean[] buried = new boolean[16 * 16];
		boolean placed = false;
		if (!builds.isEmpty())
		{
			placed = buryArea(level, minX, minZ, 16, 16, builds, 2, topY, buried);
		}
		//gate paving would take the crust
		markGates(gates, minX, minZ, 16, 16, buried);
		for (int dx = 0; dx < 16; dx++)
		{
			for (int dz = 0; dz < 16; dz++)
			{
				final int x = minX + dx;
				final int z = minZ + dz;
				if (buried[dx * 16 + dz])
				{
					continue;
				}
				final RosharRegion region = RosharMap.get().regionAt(x, z);
				if (region == RosharRegion.SHINOVAR)
				{
					continue;
				}
				final double strength = HighstormSchedule.strength(region, x, z);
				final double bare = strength >= 0.5 ? BARE_EAST : BARE_WEST;
				if (NOISE.getValue(x * PATCH, z * PATCH, false) < bare)
				{
					continue;
				}
				placed |= crustColumn(level, x, z, strength >= 0.5 ? 2 : 1, topY);
			}
		}
		final BlockPos corner = new BlockPos(minX, origin.getY(), minZ);
		for (Holder<PlacedFeature> feature : context.config().after())
		{
			placed |= feature.value().place(level, context.chunkGenerator(), context.random(), corner);
		}
		return placed;
	}

	public static List<BoundingBox> structuresNear(WorldGenLevel level, BlockPos origin, List<OathgatePiece> gates)
	{
		final StructureManager structures = ClearOfOathgatesPlacement.structures(level);
		if (structures == null)
		{
			return new ArrayList<>();
		}
		//big starts share pieces across chunks
		final LinkedHashSet<BoundingBox> boxes = new LinkedHashSet<>();
		final LinkedHashSet<OathgatePiece> gatePieces = new LinkedHashSet<>();
		final ChunkPos centre = new ChunkPos(origin);
		for (int cx = -1; cx <= 1; cx++)
		{
			for (int cz = -1; cz <= 1; cz++)
			{
				final BlockPos at = new ChunkPos(centre.x + cx, centre.z + cz).getWorldPosition();
				ClearOfOathgatesPlacement.startsAt(level, structures, at, (structure, start) ->
						{
							for (StructurePiece piece : start.getPieces())
							{
								if (piece instanceof OathgatePiece gate)
								{
									gatePieces.add(gate);
								}
								if (keptClear(piece))
								{
									continue;
								}
								boxes.add(piece.getBoundingBox());
							}
						});
			}
		}
		gates.addAll(gatePieces);
		return new ArrayList<>(boxes);
	}

	//only narak's gate lies buried
	private static boolean keptClear(StructurePiece piece)
	{
		return piece instanceof OathgatePiece gate
				&& !(gate.layout().kind() == OathgateKind.CITY && gate.layout().site().equals("narak"));
	}

	public static void markGates(List<OathgatePiece> gates, int minX, int minZ, int sizeX, int sizeZ, boolean[] skip)
	{
		for (OathgatePiece gate : gates)
		{
			for (int dx = 0; dx < sizeX; dx++)
			{
				for (int dz = 0; dz < sizeZ; dz++)
				{
					if (gate.covers(minX + dx, minZ + dz))
					{
						skip[dx * sizeZ + dz] = true;
					}
				}
			}
		}
	}

	public static boolean buryArea(WorldGenLevel level, int minX, int minZ, int sizeX, int sizeZ,
	                               List<BoundingBox> builds, int depth, int topY, boolean[] buried)
	{
		//neighbours may not have built yet
		final int off = 2 * MARGIN;
		final int wide = sizeX + 2 * off;
		final int deep = sizeZ + 2 * off;
		final int[] buildTop = new int[wide * deep];
		Arrays.fill(buildTop, Integer.MIN_VALUE);
		boolean any = false;
		for (int dx = 0; dx < sizeX; dx++)
		{
			for (int dz = 0; dz < sizeZ; dz++)
			{
				final int x = minX + dx;
				final int z = minZ + dz;
				final int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
				if (inBuild(builds, x, z, top))
				{
					buildTop[(dx + off) * deep + dz + off] = builtTop(level, x, z, top);
					any |= buildTop[(dx + off) * deep + dz + off] != Integer.MIN_VALUE;
				}
			}
		}
		if (!any)
		{
			return false;
		}

		boolean placed = false;
		for (int dx = -MARGIN; dx < sizeX + MARGIN; dx++)
		{
			for (int dz = -MARGIN; dz < sizeZ + MARGIN; dz++)
			{
				final int x = minX + dx;
				final int z = minZ + dz;
				final boolean inside = dx >= 0 && dz >= 0 && dx < sizeX && dz < sizeZ;
				final int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
				boolean near = false;
				for (int ox = -SKIN; ox <= SKIN && !near; ox++)
				{
					for (int oz = -SKIN; oz <= SKIN && !near; oz++)
					{
						near = ox * ox + oz * oz <= SKIN * SKIN
								&& buildTop[(dx + off + ox) * deep + dz + off + oz] != Integer.MIN_VALUE;
					}
				}
				int fillTo = Integer.MIN_VALUE;
				if (near)
				{
					int reach = Integer.MIN_VALUE;
					for (int ox = -CREST; ox <= CREST; ox++)
					{
						for (int oz = -CREST; oz <= CREST; oz++)
						{
							reach = Math.max(reach, buildTop[(dx + off + ox) * deep + dz + off + oz]);
						}
					}
					fillTo = reach + depth;
				}
				fillTo = Math.max(fillTo, ramp(buildTop, deep, dx + off, dz + off, x, top, depth));
				if (fillTo == Integer.MIN_VALUE)
				{
					continue;
				}
				if (inside)
				{
					buried[dx * sizeZ + dz] = true;
				}
				fillTo = Math.min(topY, fillTo);
				for (int y = top; y < fillTo; y++)
				{
					final BlockPos pos = new BlockPos(x, y, z);
					if (!level.getBlockState(pos).isAir())
					{
						break;
					}
					level.setBlock(pos, CremBands.at(x, y, z), Block.UPDATE_CLIENTS);
					placed = true;
				}
				if (!near || !inside)
				{
					continue;
				}
				final int floor = Math.max(level.getMinBuildHeight(), lowestBuild(builds, x, z));
				for (int y = Math.min(top, fillTo) - 1; y >= floor; y--)
				{
					final BlockPos pos = new BlockPos(x, y, z);
					if (level.getBlockState(pos).isAir() && opensOutside(level, builds, pos, minX, minZ, sizeX, sizeZ))
					{
						level.setBlock(pos, CremBands.at(x, y, z), Block.UPDATE_CLIENTS);
						placed = true;
					}
				}
			}
		}
		return placed;
	}

	private static int ramp(int[] buildTop, int deep, int i, int j, int x, int top, int depth)
	{
		final double extra = WINDWARD * HighstormSchedule.ramp(x);
		int best = Integer.MIN_VALUE;
		for (int ox = -MARGIN; ox <= MARGIN; ox++)
		{
			for (int oz = -MARGIN; oz <= MARGIN; oz++)
			{
				final int build = buildTop[(i + ox) * deep + j + oz];
				if (build == Integer.MIN_VALUE)
				{
					continue;
				}
				final double d = Math.sqrt(ox * ox + oz * oz);
				//the build lies west of us, facing the storm
				final double windward = d == 0 ? 0 : Math.max(0, -ox / d);
				final double length = SKIN + SIDE_RAMP + extra * windward;
				final int crest = build + depth + (windward > 0.5 ? 1 : 0);
				if (d > length || crest <= top || crest - top > RAMP_RISE)
				{
					continue;
				}
				final double t = Math.max(0, d - SKIN) / (length - SKIN + 1);
				best = Math.max(best, (int) Math.ceil(crest - (crest - top) * t));
			}
		}
		return best;
	}

	private static boolean opensOutside(WorldGenLevel level, List<BoundingBox> builds, BlockPos pos,
	                                    int minX, int minZ, int sizeX, int sizeZ)
	{
		for (Direction dir : Direction.Plane.HORIZONTAL)
		{
			for (int step = 1; step <= RECESS; step++)
			{
				final BlockPos at = pos.relative(dir, step);
				//the far side may not be generated yet
				if (at.getX() < minX || at.getZ() < minZ || at.getX() >= minX + sizeX || at.getZ() >= minZ + sizeZ)
				{
					break;
				}
				final BlockState state = level.getBlockState(at);
				//drifted crem still counts as open
				if (!state.isAir() && !state.is(SurgebindingTags.Blocks.PACKED_CREMS))
				{
					break;
				}
				final int height = level.getHeight(Heightmap.Types.MOTION_BLOCKING, at.getX(), at.getZ());
				if (groundTop(level, at.getX(), at.getZ(), height) <= at.getY())
				{
					return true;
				}
			}
		}
		return false;
	}

	private static int lowestBuild(List<BoundingBox> builds, int x, int z)
	{
		int lowest = Integer.MAX_VALUE;
		for (BoundingBox box : builds)
		{
			if (box.minX() <= x && x <= box.maxX() && box.minZ() <= z && z <= box.maxZ())
			{
				lowest = Math.min(lowest, box.minY());
			}
		}
		return lowest;
	}

	private static boolean inBuild(List<BoundingBox> builds, int x, int z, int top)
	{
		for (BoundingBox box : builds)
		{
			//skip buried ruins
			if (box.minX() <= x && x <= box.maxX() && box.minZ() <= z && z <= box.maxZ()
					&& box.maxY() >= top - 3)
			{
				return true;
			}
		}
		return false;
	}

	private static int builtTop(WorldGenLevel level, int x, int z, int top)
	{
		final int ground = groundTop(level, x, z, top);
		final BlockState surface = level.getBlockState(new BlockPos(x, ground - 1, z));
		return surface.is(SurgebindingTags.Blocks.CREM_SETTLES_ON) ? Integer.MIN_VALUE : ground;
	}

	private static int groundTop(WorldGenLevel level, int x, int z, int top)
	{
		int y = top;
		while (y > level.getMinBuildHeight()
				&& level.getBlockState(new BlockPos(x, y - 1, z)).is(SurgebindingTags.Blocks.PACKED_CREMS))
		{
			y--;
		}
		return y;
	}

	public static boolean crustColumn(WorldGenLevel level, int x, int z, int depth, int topY)
	{
		final int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
		if (top >= StormShelter.topAt(x, z, topY))
		{
			return false;
		}
		final BlockPos above = new BlockPos(x, top, z);
		final BlockState over = level.getBlockState(above);
		//ground under plants and snow still crusts
		if (!over.isAir() && !over.is(ROSHAR_PLANTS) && !over.is(Blocks.SNOW))
		{
			return false;
		}
		boolean placed = false;
		for (int i = 1; i <= depth; i++)
		{
			final BlockPos pos = above.below(i);
			final BlockState state = level.getBlockState(pos);
			if (!state.is(SurgebindingTags.Blocks.CREM_SETTLES_ON) || state.is(SurgebindingTags.Blocks.PACKED_CREMS))
			{
				break;
			}
			level.setBlock(pos, CremBands.at(x, pos.getY(), z), Block.UPDATE_CLIENTS);
			placed = true;
		}
		final BlockPos ground = above.below();
		final BlockState patch = surfacePatch(x, z);
		if (patch != null && level.getBlockState(ground).is(SurgebindingTags.Blocks.PACKED_CREMS))
		{
			level.setBlock(ground, patch, Block.UPDATE_CLIENTS);
			placed = true;
		}
		return placed;
	}

	@Nullable
	public static BlockState surfacePatch(int x, int z)
	{
		final double cluster = NOISE.getValue(x * CLUSTER + 1731, z * CLUSTER - 911, false);
		if (Math.abs(cluster) < CLUSTER_EDGE)
		{
			return null;
		}
		final double detail = NOISE.getValue(x * DETAIL - 377, z * DETAIL + 2203, false);
		final double cut = 0.3 - 1.5 * (Math.abs(cluster) - CLUSTER_EDGE);
		if (detail < cut)
		{
			return null;
		}
		return cluster > 0
		       ? SurgebindingBlocks.CREM_COBBLE.getBlock().defaultBlockState()
		       : Blocks.GRAVEL.defaultBlockState();
	}
}
