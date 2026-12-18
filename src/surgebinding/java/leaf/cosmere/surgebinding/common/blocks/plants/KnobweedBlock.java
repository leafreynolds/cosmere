package leaf.cosmere.surgebinding.common.blocks.plants;

import com.mojang.serialization.MapCodec;
import leaf.cosmere.surgebinding.common.items.KnobweedSapItem;
import leaf.cosmere.surgebinding.common.registries.SurgebindingItems;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;

//only the frond pulls in, for storms
public class KnobweedBlock extends RetractingPlantBlock implements BonemealableBlock
{
	public static final MapCodec<KnobweedBlock> CODEC = simpleCodec(KnobweedBlock::new);
	public static final IntegerProperty AGE = IntegerProperty.create("age", 0, 2);
	public static final int STUMP = 0;
	public static final int GROWN = 2;

	//about ten minutes from stump to milk
	static final int GROW_ODDS = 5;
	static final VoxelShape STUMP_SHAPE = Block.box(5, 0, 5, 11, 5, 11);
	static final VoxelShape STEM_SHAPE = Block.box(5, 0, 5, 11, 11, 11);
	static final VoxelShape SHAPE = Block.box(5, 0, 5, 11, 14, 11);

	//odds a storm carries a frond downwind
	static final float STORM_SPREAD = 0.1f;

	public KnobweedBlock(Properties properties)
	{
		super(properties);
		registerDefaultState(defaultBlockState().setValue(AGE, GROWN));
	}

	@Override
	protected @NotNull MapCodec<? extends Block> codec()
	{
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
	{
		super.createBlockStateDefinition(builder);
		builder.add(AGE);
	}

	//replanted reeds aren't ready to milk
	@Override
	public BlockState getStateForPlacement(@NotNull BlockPlaceContext context)
	{
		return super.getStateForPlacement(context).setValue(AGE, GROWN - 1);
	}

	@Override
	protected VoxelShape shape(BlockState state)
	{
		return switch (state.getValue(AGE))
		{
			case STUMP -> STUMP_SHAPE;
			case GROWN -> SHAPE;
			default -> STEM_SHAPE;
		};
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
	protected @NotNull ItemInteractionResult useItemOn(@NotNull ItemStack stack, @NotNull BlockState state, @NotNull Level level,
	                                                   @NotNull BlockPos pos, @NotNull Player player,
	                                                   @NotNull InteractionHand hand, @NotNull BlockHitResult hit)
	{
		final boolean topUp = stack.is(SurgebindingItems.KNOBWEED_SAP.get()) && !KnobweedSapItem.isFull(stack);
		if (!(stack.is(Items.GLASS_BOTTLE) || topUp) || state.getValue(AGE) < GROWN)
		{
			return super.useItemOn(stack, state, level, pos, player, hand, hit);
		}
		if (!level.isClientSide)
		{
			final ItemStack sap = KnobweedSapItem.withFill(topUp ? KnobweedSapItem.fill(stack) + 1 : 1);
			player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, sap));
			level.setBlock(pos, state.setValue(AGE, STUMP), Block.UPDATE_CLIENTS);
			level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1f, 1f);
		}
		return ItemInteractionResult.sidedSuccess(level.isClientSide);
	}

	@Override
	protected void randomTick(@NotNull BlockState state, @NotNull ServerLevel level, @NotNull BlockPos pos, @NotNull RandomSource random)
	{
		super.randomTick(state, level, pos, random);
		final BlockState now = level.getBlockState(pos);
		if (!now.is(this))
		{
			return;
		}
		if (now.getValue(AGE) < GROWN && random.nextInt(GROW_ODDS) == 0)
		{
			level.setBlock(pos, now.setValue(AGE, now.getValue(AGE) + 1), Block.UPDATE_CLIENTS);
		}
		//only fully grown reeds can spread to the wind
		if (now.getValue(AGE) == GROWN && stormNear(level, pos) && random.nextFloat() < STORM_SPREAD)
		{
			blowDownwind(level, pos, random);
		}
	}

	//storms run east to west
	void blowDownwind(ServerLevel level, BlockPos pos, RandomSource random)
	{
		final BlockPos target = pos.offset(-2 - random.nextInt(6), random.nextInt(3) - 1, random.nextInt(5) - 2);
		final BlockState seedling = defaultBlockState()
				.setValue(RETRACTED, true)
				.setValue(AGE, STUMP);
		if (level.isEmptyBlock(target) && seedling.canSurvive(level, target))
		{
			level.setBlock(target, seedling, Block.UPDATE_ALL);
		}
	}

	@Override
	public boolean isValidBonemealTarget(@NotNull LevelReader level, @NotNull BlockPos pos, @NotNull BlockState state)
	{
		return state.getValue(AGE) < GROWN;
	}

	@Override
	public boolean isBonemealSuccess(@NotNull Level level, @NotNull RandomSource random, @NotNull BlockPos pos,
	                                 @NotNull BlockState state)
	{
		return true;
	}

	@Override
	public void performBonemeal(@NotNull ServerLevel level, @NotNull RandomSource random, @NotNull BlockPos pos,
	                            @NotNull BlockState state)
	{
		if (state.getValue(AGE) < GROWN)
		{
			level.setBlock(pos, state.setValue(AGE, state.getValue(AGE) + 1), Block.UPDATE_CLIENTS);
		}
	}
}
