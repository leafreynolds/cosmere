/*
 * File updated ~ 29 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.surgebinding.common.worldgen.oathgate;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.material.FluidState;

//draws into the current chunk
public class WorldCanvas implements BlockCanvas
{
	private final WorldGenLevel level;
	private final BoundingBox box;
	private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

	public WorldCanvas(WorldGenLevel level, BoundingBox box)
	{
		this.level = level;
		this.box = box;
	}

	@Override
	public void set(int x, int y, int z, BlockState state)
	{
		pos.set(x, y, z);
		if (!box.isInside(pos))
		{
			return;
		}
		level.setBlock(pos, state, 2);
		FluidState fluid = level.getFluidState(pos);
		if (!fluid.isEmpty())
		{
			level.scheduleTick(pos, fluid.getType(), 0);
		}
		//connections settle once the chunk is done
		if (needsShapeUpdate(state))
		{
			level.getChunk(pos).markPosForPostprocessing(pos.immutable());
		}
	}

	private static boolean needsShapeUpdate(BlockState state)
	{
		var block = state.getBlock();
		return block instanceof WallBlock || block instanceof CrossCollisionBlock
				|| block instanceof IronBarsBlock || block instanceof StairBlock
				|| block instanceof LanternBlock;
	}

	@Override
	public void clear(int x, int y, int z)
	{
		pos.set(x, y, z);
		if (box.isInside(pos) && !level.getBlockState(pos).isAir())
		{
			level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
		}
	}

	@Override
	public boolean solid(int x, int y, int z)
	{
		pos.set(x, y, z);
		BlockState state = level.getBlockState(pos);
		return !state.isAir() && state.getFluidState().isEmpty() && !state.canBeReplaced();
	}

	@Override
	public boolean wet(int x, int y, int z)
	{
		pos.set(x, y, z);
		return !level.getFluidState(pos).isEmpty();
	}

	@Override
	public BlockState get(int x, int y, int z)
	{
		pos.set(x, y, z);
		return level.getBlockState(pos);
	}

	@Override
	public int minX()
	{
		return box.minX();
	}

	@Override
	public int maxX()
	{
		return box.maxX();
	}

	@Override
	public int minZ()
	{
		return box.minZ();
	}

	@Override
	public int maxZ()
	{
		return box.maxZ();
	}

	@Override
	public int minY()
	{
		return box.minY();
	}
}
