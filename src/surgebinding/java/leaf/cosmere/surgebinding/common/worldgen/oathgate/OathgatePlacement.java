/*
 * File updated ~ 29 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.surgebinding.common.worldgen.oathgate;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import leaf.cosmere.surgebinding.common.registries.SurgebindingWorldgen;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;

import java.util.Optional;

//fixed sites from the map
public class OathgatePlacement extends StructurePlacement
{
	public static final MapCodec<OathgatePlacement> CODEC =
			RecordCodecBuilder.mapCodec(i -> placementCodec(i)
					.and(OathgateKind.CODEC.fieldOf("kind").forGetter(p -> p.kind))
					.apply(i, OathgatePlacement::new));

	private final OathgateKind kind;

	public OathgatePlacement(Vec3i locateOffset, FrequencyReductionMethod method, float frequency, int salt,
	                         Optional<ExclusionZone> exclusionZone, OathgateKind kind)
	{
		super(locateOffset, method, frequency, salt, exclusionZone);
		this.kind = kind;
	}

	public OathgateKind kind()
	{
		return kind;
	}

	@Override
	protected boolean isPlacementChunk(ChunkGeneratorStructureState state, int chunkX, int chunkZ)
	{
		return OathgateSites.at(kind, chunkX, chunkZ).isPresent()
				|| (kind == OathgateKind.SHADESMAR_URITHIRU && NohadonsStairways.isTowerChunk(chunkX, chunkZ))
				|| (kind == OathgateKind.SHADESMAR_CITY && OathgateStructure.isTailCandidate(chunkX, chunkZ))
				|| (kind == OathgateKind.SHADESMAR_URITHIRU && OathgateStructure.isWalkwayTail(chunkX, chunkZ));
	}

	@Override
	public StructurePlacementType<?> type()
	{
		return SurgebindingWorldgen.OATHGATE_PLACEMENT.get();
	}
}
