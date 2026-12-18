package leaf.cosmere.surgebinding.common.blocks.plants;

import com.mojang.serialization.MapCodec;
import leaf.cosmere.surgebinding.common.registries.SurgebindingBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class LavisPolypBlock extends CropBlock implements SimpleWaterloggedBlock
{
	public static final MapCodec<LavisPolypBlock> CODEC = simpleCodec(LavisPolypBlock::new);
	public static final int MAX_AGE = 3;
	public static final IntegerProperty AGE = BlockStateProperties.AGE_3;
	public static final BooleanProperty WORMED = BooleanProperty.create("wormed");
	static final VoxelShape[] SHAPES = {
			Block.box(6, 0, 6, 10, 5, 10),
			Block.box(5, 0, 5, 11, 8, 11),
			Block.box(4, 0, 4, 12, 10, 12),
			Block.box(3, 0, 3, 13, 13, 13)
	};

	static final int WORM_ODDS = 8;

	public LavisPolypBlock(Properties properties)
	{
		super(properties);
		registerDefaultState(defaultBlockState().setValue(WORMED, false).setValue(BlockStateProperties.WATERLOGGED, false));
	}

	@Override
	public @NotNull MapCodec<? extends CropBlock> codec()
	{
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
	{
		builder.add(AGE, WORMED, BlockStateProperties.WATERLOGGED);
	}

	@Override
	public BlockState getStateForPlacement(@NotNull BlockPlaceContext context)
	{
		final boolean water = context.getLevel().getFluidState(context.getClickedPos()).is(Fluids.WATER);
		return defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, water);
	}

	@Override
	public boolean canPlaceLiquid(@Nullable Player player, @NotNull BlockGetter level, @NotNull BlockPos pos,
	                              BlockState state, @NotNull Fluid fluid)
	{
		return !state.getValue(BlockStateProperties.WATERLOGGED)
				&& (fluid == Fluids.WATER || fluid == Fluids.FLOWING_WATER);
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
		return state.getValue(BlockStateProperties.WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
	}

	@Override
	protected @NotNull BlockState updateShape(@NotNull BlockState state, @NotNull Direction direction,
	                                          @NotNull BlockState neighbour, @NotNull LevelAccessor level,
	                                          @NotNull BlockPos pos, @NotNull BlockPos neighbourPos)
	{
		if (state.getValue(BlockStateProperties.WATERLOGGED))
		{
			level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
		}
		return super.updateShape(state, direction, neighbour, level, pos, neighbourPos);
	}

	@Override
	protected @NotNull IntegerProperty getAgeProperty()
	{
		return AGE;
	}

	@Override
	public int getMaxAge()
	{
		return MAX_AGE;
	}

	@Override
	protected @NotNull ItemLike getBaseSeedId()
	{
		return SurgebindingBlocks.LAVIS_POLYP.asItem();
	}

	@Override
	protected @NotNull VoxelShape getShape(@NotNull BlockState state, @NotNull BlockGetter level,
	                                       @NotNull BlockPos pos, @NotNull CollisionContext context)
	{
		return SHAPES[state.getValue(AGE)];
	}

	@Override
	protected boolean mayPlaceOn(BlockState state, @NotNull BlockGetter level, @NotNull BlockPos pos)
	{
		return state.isFaceSturdy(level, pos, Direction.UP);
	}

	@Override
	protected boolean canSurvive(@NotNull BlockState state, LevelReader level, BlockPos pos)
	{
		final BlockPos below = pos.below();
		return mayPlaceOn(level.getBlockState(below), level, below);
	}

	public static boolean isWormed(BlockState state)
	{
		return state.getValue(WORMED);
	}

	@Override
	protected void randomTick(@NotNull BlockState state, @NotNull ServerLevel level, @NotNull BlockPos pos, @NotNull RandomSource random)
	{
		final int age = getAge(state);
		if (isWormed(state) || age >= MAX_AGE || level.getRawBrightness(pos, 0) < 9 || random.nextInt(5) != 0)
		{
			return;
		}
		if (random.nextInt(WORM_ODDS) == 0)
		{
			level.setBlock(pos, state.setValue(WORMED, true), Block.UPDATE_CLIENTS);
			return;
		}
		level.setBlock(pos, state.setValue(AGE, age + 1), Block.UPDATE_CLIENTS);
	}

	@Override
	public boolean isValidBonemealTarget(@NotNull LevelReader level, @NotNull BlockPos pos, @NotNull BlockState state)
	{
		return !isWormed(state) && super.isValidBonemealTarget(level, pos, state);
	}

	//one stage each
	@Override
	protected int getBonemealAgeIncrease(@NotNull Level level)
	{
		return 1;
	}

	@Override
	public void growCrops(@NotNull Level level, @NotNull BlockPos pos, @NotNull BlockState state)
	{
		final int age = Math.min(MAX_AGE, getAge(state) + getBonemealAgeIncrease(level));
		level.setBlock(pos, state.setValue(AGE, age), Block.UPDATE_CLIENTS);
	}

	@Override
	protected @NotNull ItemInteractionResult useItemOn(@NotNull ItemStack stack, @NotNull BlockState state, @NotNull Level level,
	                                                   @NotNull BlockPos pos, @NotNull Player player,
	                                                   @NotNull InteractionHand hand, @NotNull BlockHitResult hit)
	{
		//de-worming
		if (!stack.is(Items.SUGAR) || !isWormed(state))
		{
			return super.useItemOn(stack, state, level, pos, player, hand, hit);
		}
		if (level instanceof ServerLevel server)
		{
			stack.consume(1, player);
			level.setBlock(pos, state.setValue(WORMED, false), Block.UPDATE_CLIENTS);
			level.playSound(null, pos, SoundEvents.ROOTED_DIRT_BREAK, SoundSource.BLOCKS, 1f, 1.2f);
			server.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
					6, 0.25, 0.25, 0.25, 0);
		}
		return ItemInteractionResult.sidedSuccess(level.isClientSide);
	}
}
