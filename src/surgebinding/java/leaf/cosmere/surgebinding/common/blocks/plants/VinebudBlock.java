package leaf.cosmere.surgebinding.common.blocks.plants;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;

public class VinebudBlock extends RetractingPlantBlock
{
	public static final MapCodec<VinebudBlock> CODEC = simpleCodec(VinebudBlock::new);
	static final VoxelShape OPEN = Block.box(2, 0, 2, 14, 16, 14);
	static final VoxelShape SHUT = Block.box(4, 0, 4, 12, 7.5, 12);

	//the shell is solid enough to step up on
	static final VoxelShape SHELL = Block.box(4.5, 0, 4.5, 11.5, 7.5, 11.5);

	//player planted vinebuds never pull in
	public static final BooleanProperty TAME = BooleanProperty.create("tame");

	public VinebudBlock(Properties properties)
	{
		super(properties);
		registerDefaultState(defaultBlockState().setValue(TAME, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
	{
		super.createBlockStateDefinition(builder);
		builder.add(TAME);
	}

	@Override
	public BlockState getStateForPlacement(@NotNull BlockPlaceContext context)
	{
		return super.getStateForPlacement(context).setValue(TAME, true);
	}

	@Override
	public void retract(Level level, BlockPos pos, BlockState state)
	{
		if (!state.getValue(TAME))
		{
			super.retract(level, pos, state);
		}
	}

	@Override
	protected void randomTick(@NotNull BlockState state, @NotNull ServerLevel level, @NotNull BlockPos pos, @NotNull RandomSource random)
	{
		if (!state.getValue(TAME))
		{
			super.randomTick(state, level, pos, random);
		}
	}

	@Override
	protected @NotNull MapCodec<? extends Block> codec()
	{
		return CODEC;
	}

	@Override
	public double senseRange()
	{
		return 2.5;
	}

	@Override
	protected VoxelShape shape(BlockState state)
	{
		return isRetracted(state) ? SHUT : OPEN;
	}

	@Override
	protected @NotNull VoxelShape getCollisionShape(@NotNull BlockState state, @NotNull BlockGetter level,
	                                                @NotNull BlockPos pos, @NotNull CollisionContext context)
	{
		return SHELL;
	}

	@Override
	protected void onRetract(Level level, BlockPos pos)
	{
		level.playSound(null, pos, SoundEvents.BIG_DRIPLEAF_TILT_DOWN, SoundSource.BLOCKS, 0.3f, 1.7f);
	}
}
