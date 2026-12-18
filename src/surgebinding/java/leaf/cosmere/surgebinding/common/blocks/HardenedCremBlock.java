package leaf.cosmere.surgebinding.common.blocks;

import com.mojang.serialization.MapCodec;
import leaf.cosmere.surgebinding.common.registries.SurgebindingBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

//set crem keeps its layer height
public class HardenedCremBlock extends CremLayerBlock
{
	public static final MapCodec<HardenedCremBlock> CODEC = simpleCodec(HardenedCremBlock::new);

	public HardenedCremBlock(Properties properties)
	{
		super(properties);
	}

	@Override
	protected MapCodec<? extends Block> codec()
	{
		return CODEC;
	}

	@Override
	protected boolean canBeReplaced(BlockState state, BlockPlaceContext context)
	{
		return context.getItemInHand().is(asItem())
				&& state.getValue(LAYERS) < MAX_LAYERS
				&& (!context.replacingClickedOnBlock() || context.getClickedFace() == Direction.UP);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context)
	{
		final BlockState state = super.getStateForPlacement(context);
		return state != null && state.is(this) && state.getValue(LAYERS) == MAX_LAYERS
		       ? SurgebindingBlocks.PACKED_CREM.getBlock().defaultBlockState()
		       : state;
	}

	//no drying left to track
	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
	{
		builder.add(LAYERS);
	}

	@Override
	protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random)
	{
	}
}
