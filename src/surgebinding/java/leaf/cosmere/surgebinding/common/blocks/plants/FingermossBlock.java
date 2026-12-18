package leaf.cosmere.surgebinding.common.blocks.plants;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;

//only flinches when its rock is struck
public class FingermossBlock extends RetractingPlantBlock
{
	public static final MapCodec<FingermossBlock> CODEC = simpleCodec(FingermossBlock::new);
	static final VoxelShape OPEN = Block.box(1, 0, 1, 15, 7, 15);
	static final VoxelShape SHUT = Block.box(1, 0, 1, 15, 2, 15);

	public FingermossBlock(Properties properties)
	{
		super(properties);
	}

	@Override
	protected @NotNull MapCodec<? extends Block> codec()
	{
		return CODEC;
	}

	@Override
	protected VoxelShape shape(BlockState state)
	{
		return isRetracted(state) ? SHUT : OPEN;
	}

	//comparators read a flinch
	@Override
	protected boolean hasAnalogOutputSignal(@NotNull BlockState state)
	{
		return true;
	}

	@Override
	protected int getAnalogOutputSignal(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos)
	{
		return isRetracted(state) ? 15 : 0;
	}

	//comparators only, neighbours would flinch too
	@Override
	public void retract(Level level, BlockPos pos, BlockState state)
	{
		final boolean was = isRetracted(state);
		super.retract(level, pos, state);
		if (!was)
		{
			level.updateNeighbourForOutputSignal(pos, this);
		}
	}

	@Override
	protected void open(Level level, BlockPos pos, BlockState state)
	{
		super.open(level, pos, state);
		level.updateNeighbourForOutputSignal(pos, this);
	}

	@Override
	protected boolean disturbed(Level level, BlockPos pos)
	{
		return false;
	}

	@Override
	protected void entityInside(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos, @NotNull Entity entity)
	{
	}

	@Override
	protected void neighborChanged(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos,
	                               @NotNull Block neighbour, @NotNull BlockPos neighbourPos, boolean moved)
	{
		super.neighborChanged(state, level, pos, neighbour, neighbourPos, moved);
		final BlockState now = level.getBlockState(pos);
		if (!level.isClientSide && now.is(this))
		{
			retract(level, pos, now);
		}
	}

	//fingermoss beside or on the struck block
	public static void strike(Level level, BlockPos struck)
	{
		for (BlockPos pos : BlockPos.betweenClosed(struck.offset(-1, 0, -1), struck.offset(1, 1, 1)))
		{
			final BlockState state = level.getBlockState(pos);
			if (state.getBlock() instanceof FingermossBlock moss)
			{
				moss.retract(level, pos.immutable(), state);
			}
		}
	}
}
