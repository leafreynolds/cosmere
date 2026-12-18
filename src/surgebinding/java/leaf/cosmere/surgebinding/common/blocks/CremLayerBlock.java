package leaf.cosmere.surgebinding.common.blocks;

import com.mojang.serialization.MapCodec;
import leaf.cosmere.surgebinding.common.capabilities.world.RosharCapability;
import leaf.cosmere.surgebinding.common.highstorm.CremSettling;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;
import java.util.stream.IntStream;

//crem layers like snow
public class CremLayerBlock extends Block
{
	public static final MapCodec<CremLayerBlock> CODEC = simpleCodec(CremLayerBlock::new);
	public static final int MAX_LAYERS = 8;
	public static final IntegerProperty LAYERS = IntegerProperty.create("layers", 1, MAX_LAYERS);
	public static final int DRY_STAGES = 4;
	public static final IntegerProperty DRY = IntegerProperty.create("dry", 0, DRY_STAGES - 1);

	private static final VoxelShape[] SHAPES = IntStream.rangeClosed(0, MAX_LAYERS)
			.mapToObj(i -> Block.box(0, 0, 0, 16, i * 2, 16))
			.toArray(VoxelShape[]::new);

	public CremLayerBlock(Properties properties)
	{
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(LAYERS, 1));
	}

	@Override
	protected MapCodec<? extends Block> codec()
	{
		return CODEC;
	}

	@Override
	protected boolean isPathfindable(BlockState state, PathComputationType type)
	{
		return type == PathComputationType.LAND && state.getValue(LAYERS) < 5;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
	{
		return SHAPES[state.getValue(LAYERS)];
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
	{
		return SHAPES[state.getValue(LAYERS) - 1];
	}

	@Override
	protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos)
	{
		return SHAPES[state.getValue(LAYERS)];
	}

	@Override
	protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
	{
		return SHAPES[state.getValue(LAYERS)];
	}

	@Override
	protected boolean useShapeForLightOcclusion(BlockState state)
	{
		return true;
	}

	@Override
	protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos)
	{
		final BlockPos below = pos.below();
		final BlockState ground = level.getBlockState(below);
		//a full stack holds more like snow does
		return Block.isFaceFull(ground.getCollisionShape(level, below), Direction.UP)
				|| ground.getBlock() instanceof CremLayerBlock && ground.getValue(LAYERS) == MAX_LAYERS;
	}

	@Override
	protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor,
	                                 LevelAccessor level, BlockPos pos, BlockPos neighborPos)
	{
		return state.canSurvive(level, pos)
		       ? super.updateShape(state, direction, neighbor, level, pos, neighborPos)
		       : Blocks.AIR.defaultBlockState();
	}

	@Override
	protected boolean canBeReplaced(BlockState state, BlockPlaceContext context)
	{
		final int layers = state.getValue(LAYERS);
		if (context.getItemInHand().is(asItem()) && layers < MAX_LAYERS)
		{
			return !context.replacingClickedOnBlock() || context.getClickedFace() == Direction.UP;
		}
		return layers == 1;
	}

	@Nullable
	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context)
	{
		final BlockState existing = context.getLevel().getBlockState(context.getClickedPos());
		if (existing.is(this))
		{
			final int layers = existing.getValue(LAYERS);
			final BlockState taller = existing.setValue(LAYERS, Math.min(MAX_LAYERS, layers + 1));
			//fresh mud on top starts the drying over
			return taller.hasProperty(DRY) ? taller.setValue(DRY, 0) : taller;
		}
		return super.getStateForPlacement(context);
	}

	@Override
	protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random)
	{
		RosharCapability.get(level).ifPresent(roshar -> CremSettling.hardenIfDue(level, roshar, pos, random));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
	{
		builder.add(LAYERS, DRY);
	}
}
