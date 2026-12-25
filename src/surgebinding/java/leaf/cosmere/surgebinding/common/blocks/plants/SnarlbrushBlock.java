package leaf.cosmere.surgebinding.common.blocks.plants;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;

public class SnarlbrushBlock extends RosharPlantBlock
{
	public static final MapCodec<SnarlbrushBlock> CODEC = simpleCodec(SnarlbrushBlock::new);
	public static final int MAX_WET = 2;
	public static final IntegerProperty WET = IntegerProperty.create("wet", 0, MAX_WET);
	static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 13, 15);

	public SnarlbrushBlock(Properties properties)
	{
		super(properties.randomTicks());
		registerDefaultState(defaultBlockState().setValue(WET, 0));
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
		builder.add(WET);
	}

	@Override
	protected VoxelShape shape(BlockState state)
	{
		return SHAPE;
	}

	public static boolean touchesWater(Level level, BlockPos pos)
	{
		if (level.isRainingAt(pos.above()))
		{
			return true;
		}
		for (Direction direction : Direction.values())
		{
			if (direction != Direction.UP && level.getFluidState(pos.relative(direction)).is(FluidTags.WATER))
			{
				return true;
			}
		}
		return false;
	}

	public void soak(Level level, BlockPos pos, BlockState state)
	{
		if (state.getValue(WET) != MAX_WET)
		{
			setWet(level, pos, state, MAX_WET);
		}
	}

	void setWet(Level level, BlockPos pos, BlockState state, int wet)
	{
		level.setBlock(pos, state.setValue(WET, wet), Block.UPDATE_CLIENTS);
		level.updateNeighbourForOutputSignal(pos, this);
	}

	//a comparator reads how wet it is
	@Override
	protected boolean hasAnalogOutputSignal(@NotNull BlockState state)
	{
		return true;
	}

	@Override
	protected int getAnalogOutputSignal(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos)
	{
		return state.getValue(WET) * 15 / MAX_WET;
	}

	@Override
	protected void randomTick(@NotNull BlockState state, @NotNull ServerLevel level, @NotNull BlockPos pos, @NotNull RandomSource random)
	{
		if (touchesWater(level, pos))
		{
			soak(level, pos, state);
		}
		else if (state.getValue(WET) > 0)
		{
			setWet(level, pos, state, state.getValue(WET) - 1);
		}
	}

	@Override
	protected void neighborChanged(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos,
	                               @NotNull Block neighbour, @NotNull BlockPos neighbourPos, boolean moved)
	{
		super.neighborChanged(state, level, pos, neighbour, neighbourPos, moved);
		if (!level.isClientSide && touchesWater(level, pos))
		{
			soak(level, pos, state);
		}
	}

	@Override
	protected @NotNull ItemInteractionResult useItemOn(@NotNull ItemStack stack, @NotNull BlockState state, @NotNull Level level,
	                                                   @NotNull BlockPos pos, @NotNull Player player,
	                                                   @NotNull InteractionHand hand, @NotNull BlockHitResult hit)
	{
		final PotionContents potion = stack.get(DataComponents.POTION_CONTENTS);
		final boolean bottle = stack.is(Items.POTION) && potion != null && potion.is(Potions.WATER);
		if (!bottle && !stack.is(Items.WATER_BUCKET))
		{
			return super.useItemOn(stack, state, level, pos, player, hand, hit);
		}
		if (!level.isClientSide)
		{
			soak(level, pos, state);
			level.playSound(null, pos, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.5f, 1.4f);
			if (bottle)
			{
				player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, Items.GLASS_BOTTLE.getDefaultInstance()));
			}
		}
		return ItemInteractionResult.sidedSuccess(level.isClientSide);
	}

	@Override
	protected void entityInside(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos, @NotNull Entity entity)
	{
		//slow like web
		entity.makeStuckInBlock(state, new Vec3(0.85, 0.9, 0.85));
	}
}
