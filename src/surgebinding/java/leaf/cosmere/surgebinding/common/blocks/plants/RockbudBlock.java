package leaf.cosmere.surgebinding.common.blocks.plants;

import com.mojang.serialization.MapCodec;
import leaf.cosmere.surgebinding.common.registries.SurgebindingBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;

public class RockbudBlock extends RetractingPlantBlock implements BonemealableBlock
{
	public static final MapCodec<RockbudBlock> CODEC = simpleCodec(RockbudBlock::new);
	static final VoxelShape OPEN = Block.box(1, 0, 1, 15, 12, 15);
	static final VoxelShape SHUT = Block.box(3.5, 0, 3.5, 12.5, 7, 12.5);

	static final VoxelShape SHELL = Block.box(3.5, 0, 3.5, 12.5, 7, 12.5);

	public RockbudBlock(Properties properties)
	{
		super(properties);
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

	//odds a random tick grows it on to a large rockbud
	static final int GROW_ODDS = 60;

	@Override
	protected void randomTick(@NotNull BlockState state, @NotNull ServerLevel level, @NotNull BlockPos pos, @NotNull RandomSource random)
	{
		super.randomTick(state, level, pos, random);
		if (random.nextInt(GROW_ODDS) == 0)
		{
			grow(level, pos);
		}
	}

	void grow(ServerLevel level, BlockPos pos)
	{
		final BlockState now = level.getBlockState(pos);
		if (now.is(this))
		{
			level.setBlock(pos, SurgebindingBlocks.LARGE_ROCKBUD.getBlock().defaultBlockState()
					.setValue(RETRACTED, now.getValue(RETRACTED)), Block.UPDATE_ALL);
		}
	}

	@Override
	public boolean isValidBonemealTarget(@NotNull LevelReader level, @NotNull BlockPos pos, @NotNull BlockState state)
	{
		return true;
	}

	@Override
	public boolean isBonemealSuccess(@NotNull Level level, @NotNull RandomSource random, @NotNull BlockPos pos, @NotNull BlockState state)
	{
		return random.nextInt(3) == 0;
	}

	@Override
	public void performBonemeal(@NotNull ServerLevel level, @NotNull RandomSource random, @NotNull BlockPos pos, @NotNull BlockState state)
	{
		grow(level, pos);
	}

	@Override
	protected void onRetract(Level level, BlockPos pos)
	{
		level.playSound(null, pos, SoundEvents.BIG_DRIPLEAF_TILT_DOWN, SoundSource.BLOCKS, 0.4f, 1.4f);
	}
}
