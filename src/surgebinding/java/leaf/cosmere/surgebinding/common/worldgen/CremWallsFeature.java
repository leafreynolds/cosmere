package leaf.cosmere.surgebinding.common.worldgen;

import leaf.cosmere.surgebinding.common.Surgebinding;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

import java.util.Set;

//plateaus of the shattered plains are crem down to the old stone
public class CremWallsFeature extends Feature<NoneFeatureConfiguration>
{
	public static final int STONE_TOP = 23;
	private static final Set<ResourceKey<Biome>> PLAINS = Set.of(
			ResourceKey.create(Registries.BIOME, Surgebinding.rl("shattered_plains")),
			ResourceKey.create(Registries.BIOME, Surgebinding.rl("shattered_chasms")));

	public CremWallsFeature()
	{
		super(NoneFeatureConfiguration.CODEC);
	}

	@Override
	public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context)
	{
		final WorldGenLevel level = context.level();
		final BlockPos origin = context.origin();
		final ChunkAccess chunk = level.getChunk(origin);
		final int minX = origin.getX() & ~15;
		final int minZ = origin.getZ() & ~15;
		final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		final LevelChunkSection[] sections = chunk.getSections();
		boolean placed = false;
		for (int dx = 0; dx < 16; dx++)
		{
			for (int dz = 0; dz < 16; dz++)
			{
				final int x = minX + dx;
				final int z = minZ + dz;
				final int top = chunk.getHeight(Heightmap.Types.WORLD_SURFACE_WG, dx, dz);
				//stored biome skips the blending lookups
				if (!chunk.getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(top - 1), QuartPos.fromBlock(z))
						.is(PLAINS::contains))
				{
					continue;
				}
				//surface rules never reach deep chasm floors
				pos.set(x, top - 1, z);
				if (chunk.getBlockState(pos).is(Blocks.STONE))
				{
					chunk.setBlockState(pos, Blocks.MOSS_BLOCK.defaultBlockState(), false);
				}
				final int wobble = CremBands.wobble(x, z);
				//solid for solid needs no heightmap or light work
				for (int y = STONE_TOP + 1; y < top; y++)
				{
					final int index = chunk.getSectionIndex(y);
					if (index < 0 || index >= sections.length)
					{
						continue;
					}
					final LevelChunkSection section = sections[index];
					if (section.hasOnlyAir())
					{
						y |= 15;
						continue;
					}
					if (section.getBlockState(dx, y & 15, dz).is(Blocks.STONE))
					{
						section.setBlockState(dx, y & 15, dz, CremBands.shade(y, wobble), false);
						placed = true;
					}
				}
			}
		}
		if (placed)
		{
			chunk.setUnsaved(true);
		}
		return placed;
	}
}
