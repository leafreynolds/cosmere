package leaf.cosmere.surgebinding.common.blocks;

import com.mojang.serialization.MapCodec;
import leaf.cosmere.surgebinding.common.oathgate.OathgateTravel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;

//faces into the control room
public class OathgateKeyholeBlock extends HorizontalDirectionalBlock
{
	public static final MapCodec<OathgateKeyholeBlock> CODEC = simpleCodec(OathgateKeyholeBlock::new);

	public OathgateKeyholeBlock(Properties properties)
	{
		super(properties);
		registerDefaultState(stateDefinition.any()
				.setValue(FACING, Direction.SOUTH));
	}

	@Override
	protected MapCodec<? extends HorizontalDirectionalBlock> codec()
	{
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
	{
		builder.add(FACING);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context)
	{
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
	}

	@Override
	protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
	                                          Player player, InteractionHand hand, BlockHitResult hit)
	{
		if (!OathgateTravel.isBlade(stack))
		{
			return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
		}
		if (level instanceof ServerLevel server && player instanceof ServerPlayer serverPlayer)
		{
			OathgateTravel.useBlade(server, pos, serverPlayer, stack);
		}
		return ItemInteractionResult.sidedSuccess(level.isClientSide);
	}
}
