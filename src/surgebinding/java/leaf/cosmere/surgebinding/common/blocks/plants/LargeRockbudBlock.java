package leaf.cosmere.surgebinding.common.blocks.plants;

import com.mojang.serialization.MapCodec;
import leaf.cosmere.surgebinding.common.registries.SurgebindingBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;

public class LargeRockbudBlock extends RetractingPlantBlock implements BonemealableBlock
{
	public static final MapCodec<LargeRockbudBlock> CODEC = simpleCodec(LargeRockbudBlock::new);
	static final VoxelShape OPEN = Block.box(0, 0, 0, 16, 16, 16);
	static final VoxelShape SHELL = Block.box(1, 0, 1, 15, 13, 15);

	public LargeRockbudBlock(Properties properties)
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
		return isRetracted(state) ? SHELL : OPEN;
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
		level.playSound(null, pos, SoundEvents.BIG_DRIPLEAF_TILT_DOWN, SoundSource.BLOCKS, 0.6f, 0.9f);
	}

	//bone meal on large sets a new bud growing nearby
	@Override
	public boolean isValidBonemealTarget(@NotNull LevelReader level, @NotNull BlockPos pos, @NotNull BlockState state)
	{
		return true;
	}

	@Override
	public boolean isBonemealSuccess(@NotNull Level level, @NotNull RandomSource random, @NotNull BlockPos pos, @NotNull BlockState state)
	{
		return true;
	}

	@Override
	public void performBonemeal(@NotNull ServerLevel level, @NotNull RandomSource random, @NotNull BlockPos pos, @NotNull BlockState state)
	{
		final BlockState bud = SurgebindingBlocks.ROCKBUD.getBlock().defaultBlockState();
		for (int tries = 0; tries < 8; tries++)
		{
			final BlockPos at = pos.offset(random.nextInt(5) - 2, random.nextInt(3) - 1, random.nextInt(5) - 2);
			if (level.isEmptyBlock(at) && bud.canSurvive(level, at))
			{
				level.setBlock(at, bud, Block.UPDATE_ALL);
				return;
			}
		}
	}
}
