/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.surgebinding.common.blocks;

import com.mojang.serialization.MapCodec;
import leaf.cosmere.surgebinding.common.gems.GemCutting;
import leaf.cosmere.surgebinding.common.gems.GemData;
import leaf.cosmere.surgebinding.common.gems.Gems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;
import java.util.Locale;

//a saw and a bench side by side,
// use an uncut gem on it to cut one whole gem,
// or crouch to cut it into spheres
public class GemCuttingStationBlock extends HorizontalDirectionalBlock
{
	public static final MapCodec<GemCuttingStationBlock> CODEC = simpleCodec(GemCuttingStationBlock::new);
	public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);
	private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 9, 16);

	public GemCuttingStationBlock(Properties properties)
	{
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, Part.SAW));
	}

	@Override
	protected MapCodec<? extends HorizontalDirectionalBlock> codec()
	{
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
	{
		builder.add(FACING, PART);
	}

	//the bench sits to the right of the saw as you face it
	private static Direction toBench(Direction facing)
	{
		return facing.getCounterClockWise();
	}

	private static Direction toPartner(BlockState state)
	{
		Direction bench = toBench(state.getValue(FACING));
		return state.getValue(PART) == Part.SAW ? bench : bench.getOpposite();
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context)
	{
		Direction facing = context.getHorizontalDirection().getOpposite();
		BlockPos benchPos = context.getClickedPos().relative(toBench(facing));
		Level level = context.getLevel();
		if (level.getBlockState(benchPos).canBeReplaced(context) && level.getWorldBorder().isWithinBounds(benchPos))
		{
			return defaultBlockState().setValue(FACING, facing);
		}
		return null;
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack)
	{
		super.setPlacedBy(level, pos, state, placer, stack);
		if (!level.isClientSide)
		{
			BlockPos benchPos = pos.relative(toBench(state.getValue(FACING)));
			level.setBlock(benchPos, state.setValue(PART, Part.BENCH), Block.UPDATE_ALL);
			level.blockUpdated(pos, Blocks.AIR);
			state.updateNeighbourShapes(level, pos, Block.UPDATE_ALL);
		}
	}

	//either half goes when the other does
	@Override
	protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
	                                 LevelAccessor level, BlockPos pos, BlockPos neighborPos)
	{
		if (direction == toPartner(state))
		{
			boolean partnerPresent = neighborState.is(this)
					&& neighborState.getValue(PART) != state.getValue(PART)
					&& neighborState.getValue(FACING) == state.getValue(FACING);
			return partnerPresent ? state : Blocks.AIR.defaultBlockState();
		}
		return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
	}

	//breaking the bench in creative shouldn't leave the saw to drop
	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player)
	{
		if (!level.isClientSide && player.isCreative() && state.getValue(PART) == Part.BENCH)
		{
			BlockPos sawPos = pos.relative(toPartner(state));
			BlockState saw = level.getBlockState(sawPos);
			if (saw.is(this) && saw.getValue(PART) == Part.SAW)
			{
				level.setBlock(sawPos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
				level.levelEvent(player, 2001, sawPos, Block.getId(saw));
			}
		}
		return super.playerWillDestroy(level, pos, state, player);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
	{
		return SHAPE;
	}

	@Override
	protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
	                                          Player player, InteractionHand hand, BlockHitResult hitResult)
	{
		GemData data = Gems.get(stack);
		if (data == null || !GemCutting.canCut(stack))
		{
			return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
		}
		if (!level.isClientSide)
		{
			List<ItemStack> results = player.isCrouching()
			                          ? GemCutting.cutIntoSpheres(data, level.random)
			                          : List.of(GemCutting.cutWhole(data, level.random));
			stack.consume(1, player);
			for (ItemStack result : results)
			{
				Block.popResourceFromFace(level, pos, Direction.UP, result);
			}
			level.playSound(null, pos, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 1, 1);
		}
		return ItemInteractionResult.sidedSuccess(level.isClientSide);
	}

	public enum Part implements StringRepresentable
	{
		SAW,
		BENCH;

		@Override
		public String getSerializedName()
		{
			return name().toLowerCase(Locale.ROOT);
		}
	}
}
