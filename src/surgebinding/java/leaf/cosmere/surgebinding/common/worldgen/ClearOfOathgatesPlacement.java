package leaf.cosmere.surgebinding.common.worldgen;

import com.mojang.serialization.MapCodec;
import leaf.cosmere.surgebinding.common.registries.SurgebindingPlacements;
import leaf.cosmere.surgebinding.common.registries.SurgebindingWorldgen;
import leaf.cosmere.surgebinding.common.worldgen.oathgate.OathgatePiece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import java.util.function.BiConsumer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import net.minecraft.world.level.levelgen.placement.PlacementFilter;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;

import javax.annotation.Nullable;

//nothing grows or drifts onto an oathgate platform
public class ClearOfOathgatesPlacement extends PlacementFilter
{
	public static final ClearOfOathgatesPlacement INSTANCE = new ClearOfOathgatesPlacement();
	public static final MapCodec<ClearOfOathgatesPlacement> CODEC = MapCodec.unit(() -> INSTANCE);

	private ClearOfOathgatesPlacement()
	{
	}

	@Override
	protected boolean shouldPlace(PlacementContext context, RandomSource random, BlockPos pos)
	{
		final StructureManager structures = structures(context.getLevel());
		return structures == null || !onOathgate(context.getLevel(), structures, pos);
	}

	@Nullable
	public static StructureManager structures(WorldGenLevel level)
	{
		if (level instanceof WorldGenRegion region)
		{
			return region.getLevel().structureManager().forWorldGenRegion(region);
		}
		return level instanceof ServerLevel server ? server.structureManager() : null;
	}

	public static boolean onOathgate(WorldGenLevel level, StructureManager structures, BlockPos pos)
	{
		final boolean[] hit = {false};
		startsAt(level, structures, pos, (structure, start) ->
		{
			if (hit[0] || structure.type() != SurgebindingWorldgen.OATHGATE.get())
			{
				return;
			}
			for (StructurePiece piece : start.getPieces())
			{
				if (piece instanceof OathgatePiece gate ? gate.covers(pos.getX(), pos.getZ())
				                                        : inColumn(piece.getBoundingBox(), pos.getX(), pos.getZ()))
				{
					hit[0] = true;
					return;
				}
			}
		});
		return hit[0];
	}

	//a far start would throw and stop the server
	public static void startsAt(WorldGenLevel level, StructureManager structures, BlockPos pos,
	                            BiConsumer<Structure, StructureStart> consumer)
	{
		structures.getAllStructuresAt(pos).forEach((structure, refs) ->
		{
			for (long ref : refs)
			{
				final int cx = ChunkPos.getX(ref);
				final int cz = ChunkPos.getZ(ref);
				if (!level.hasChunk(cx, cz))
				{
					continue;
				}
				final ChunkAccess chunk = level.getChunk(cx, cz, ChunkStatus.STRUCTURE_STARTS);
				final StructureStart start = structures.getStartForStructure(SectionPos.bottomOf(chunk), structure, chunk);
				if (start != null && start.isValid())
				{
					consumer.accept(structure, start);
				}
			}
		});
	}

	public static boolean inColumn(BoundingBox box, int x, int z)
	{
		return box.minX() <= x && x <= box.maxX() && box.minZ() <= z && z <= box.maxZ();
	}

	@Override
	public PlacementModifierType<?> type()
	{
		return SurgebindingPlacements.CLEAR_OF_OATHGATES.get();
	}
}
