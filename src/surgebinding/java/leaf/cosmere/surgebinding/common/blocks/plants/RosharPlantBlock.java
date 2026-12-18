package leaf.cosmere.surgebinding.common.blocks.plants;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

//rosharan plants grow in tidepools and flooded hollows as well
public abstract class RosharPlantBlock extends Block implements SimpleWaterloggedBlock
{
	public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;

	public RosharPlantBlock(Properties properties)
	{
		super(properties);
		registerDefaultState(defaultBlockState().setValue(WATERLOGGED, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
	{
		builder.add(WATERLOGGED);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context)
	{
		final boolean water = context.getLevel().getFluidState(context.getClickedPos()).is(Fluids.WATER);
		return defaultBlockState().setValue(WATERLOGGED, water);
	}

	@Override
	public boolean canPlaceLiquid(@Nullable Player player, @NotNull BlockGetter level, @NotNull BlockPos pos,
	                              BlockState state, @NotNull Fluid fluid)
	{
		return !state.getValue(WATERLOGGED) && (fluid == Fluids.WATER || fluid == Fluids.FLOWING_WATER);
	}

	@Override
	public boolean placeLiquid(@NotNull LevelAccessor level, @NotNull BlockPos pos, @NotNull BlockState state,
	                           FluidState fluid)
	{
		if (fluid.isSource())
		{
			return SimpleWaterloggedBlock.super.placeLiquid(level, pos, state, fluid);
		}
		if (!level.isClientSide())
		{
			level.destroyBlock(pos, true);
			level.setBlock(pos, fluid.createLegacyBlock(), Block.UPDATE_ALL);
		}
		return true;
	}

	@Override
	protected @NotNull FluidState getFluidState(BlockState state)
	{
		return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
	}

	protected abstract VoxelShape shape(BlockState state);

	@Override
	protected @NotNull VoxelShape getShape(@NotNull BlockState state, @NotNull BlockGetter level,
	                                       @NotNull BlockPos pos, @NotNull CollisionContext context)
	{
		return shape(state);
	}

	@Override
	protected boolean canSurvive(@NotNull BlockState state, LevelReader level, BlockPos pos)
	{
		final BlockPos below = pos.below();
		return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
	}

	@Override
	protected @NotNull BlockState updateShape(@NotNull BlockState state, @NotNull Direction direction,
	                                          @NotNull BlockState neighbour, @NotNull LevelAccessor level,
	                                          @NotNull BlockPos pos, @NotNull BlockPos neighbourPos)
	{
		if (direction == Direction.DOWN && !state.canSurvive(level, pos))
		{
			return Blocks.AIR.defaultBlockState();
		}
		if (state.getValue(WATERLOGGED))
		{
			level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
		}
		return super.updateShape(state, direction, neighbour, level, pos, neighbourPos);
	}

	@Override
	protected boolean propagatesSkylightDown(@NotNull BlockState state, @NotNull BlockGetter level, @NotNull BlockPos pos)
	{
		return !state.getValue(WATERLOGGED);
	}

	@Override
	protected boolean isPathfindable(@NotNull BlockState state, @NotNull PathComputationType type)
	{
		return type == PathComputationType.AIR && !hasCollision || super.isPathfindable(state, type);
	}
}
