package leaf.cosmere.surgebinding.common.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import leaf.cosmere.surgebinding.common.registries.SurgebindingPlacements;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;

import java.util.stream.Stream;

//a spread past the edge lands on unfinished neighbours
public class InChunkPlacement extends PlacementModifier
{
	public static final MapCodec<InChunkPlacement> CODEC = Codec.intRange(0, 7)
			.fieldOf("inset")
			.xmap(InChunkPlacement::new, p -> p.inset);

	private final int inset;

	public InChunkPlacement(int inset)
	{
		this.inset = inset;
	}

	@Override
	public Stream<BlockPos> getPositions(PlacementContext context, RandomSource random, BlockPos pos)
	{
		final int span = 16 - 2 * inset;
		final int x = (pos.getX() & ~15) + inset + random.nextInt(span);
		final int z = (pos.getZ() & ~15) + inset + random.nextInt(span);
		return Stream.of(new BlockPos(x, pos.getY(), z));
	}

	@Override
	public PlacementModifierType<?> type()
	{
		return SurgebindingPlacements.IN_CHUNK.get();
	}
}
