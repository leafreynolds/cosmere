package leaf.cosmere.surgebinding.common.blocks.plants;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.pathfinder.PathType;
import org.jetbrains.annotations.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;

public class PrickletacBlock extends RetractingPlantBlock implements BonemealableBlock
{
	public static final MapCodec<PrickletacBlock> CODEC = simpleCodec(PrickletacBlock::new);
	//the last age stands a block and a half tall
	public static final int MAX_AGE = 3;
	public static final IntegerProperty AGE = IntegerProperty.create("age", 0, MAX_AGE);
	static final VoxelShape[] SHAPES = {
			Block.box(4, 0, 4, 12, 12, 12),
			Block.box(2, 0, 2, 14, 14, 14),
			Block.box(1, 0, 1, 15, 15, 15),
			Block.box(0, 0, 0, 16, 24, 16)
	};

	//a heavy limb breaks off and its buds root nearby
	static final int SPREAD_REACH = 3;
	static final int CROWDED = 3;

	public PrickletacBlock(Properties properties)
	{
		super(properties);
		registerDefaultState(defaultBlockState().setValue(AGE, 0));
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

	@Override
	protected VoxelShape shape(BlockState state)
	{
		return SHAPES[state.getValue(AGE)];
	}

	@Override
	protected void entityInside(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos, @NotNull Entity entity)
	{
		if (!(entity instanceof LivingEntity))
		{
			return;
		}
		entity.makeStuckInBlock(state, new Vec3(0.8, 0.75, 0.8));
		if (!level.isClientSide && !isRetracted(state))
		{
			entity.hurt(level.damageSources().cactus(), 1f);
			retract(level, pos, state);
		}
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
		final int age = now.getValue(AGE);
		if (canGrow(level, pos, now) && random.nextInt(6) == 0)
		{
			//each new generation builds on the shells of the last
			level.setBlock(pos, now.setValue(AGE, age + 1), Block.UPDATE_CLIENTS);
		}
		else if (age >= MAX_AGE - 1 && random.nextInt(12) == 0)
		{
			spread(level, pos, random);
		}
	}

	//last age needs the block above
	private boolean canGrow(LevelReader level, BlockPos pos, BlockState state)
	{
		final int age = state.getValue(AGE);
		return age < MAX_AGE && (age < MAX_AGE - 1 || level.isEmptyBlock(pos.above()));
	}

	@Override
	public boolean isValidBonemealTarget(@NotNull LevelReader level, @NotNull BlockPos pos, @NotNull BlockState state)
	{
		return canGrow(level, pos, state);
	}

	@Override
	public boolean isBonemealSuccess(@NotNull Level level, @NotNull RandomSource random, @NotNull BlockPos pos,
	                                 @NotNull BlockState state)
	{
		return true;
	}

	//one age a use
	@Override
	public void performBonemeal(@NotNull ServerLevel level, @NotNull RandomSource random, @NotNull BlockPos pos,
	                            @NotNull BlockState state)
	{
		if (canGrow(level, pos, state))
		{
			level.setBlock(pos, state.setValue(AGE, state.getValue(AGE) + 1), Block.UPDATE_CLIENTS);
		}
	}

	@Override
	protected @NotNull BlockState updateShape(@NotNull BlockState state, @NotNull Direction direction,
	                                          @NotNull BlockState neighbour, @NotNull LevelAccessor level,
	                                          @NotNull BlockPos pos, @NotNull BlockPos neighbourPos)
	{
		final BlockState updated = super.updateShape(state, direction, neighbour, level, pos, neighbourPos);
		if (updated.is(this) && direction == Direction.UP && updated.getValue(AGE) == MAX_AGE && !neighbour.isAir())
		{
			return updated.setValue(AGE, MAX_AGE - 1);
		}
		return updated;
	}

	//mobs keep clear like they do round berry bushes
	@Override
	public @Nullable PathType getBlockPathType(@NotNull BlockState state, @NotNull BlockGetter level,
	                                           @NotNull BlockPos pos, @Nullable Mob mob)
	{
		return PathType.DAMAGE_OTHER;
	}

	void spread(ServerLevel level, BlockPos pos, RandomSource random)
	{
		final BlockPos target = pos.offset(
				random.nextInt(SPREAD_REACH * 2 + 1) - SPREAD_REACH,
				random.nextInt(3) - 1,
				random.nextInt(SPREAD_REACH * 2 + 1) - SPREAD_REACH);
		final BlockState bud = defaultBlockState();
		if (!level.isEmptyBlock(target) || !bud.canSurvive(level, target))
		{
			return;
		}
		int near = 0;
		for (BlockPos other : BlockPos.betweenClosed(
				target.offset(-SPREAD_REACH, -1, -SPREAD_REACH),
				target.offset(SPREAD_REACH, 1, SPREAD_REACH)))
		{
			if (level.getBlockState(other).is(this) && ++near >= CROWDED)
			{
				return;
			}
		}
		level.setBlock(target, bud, Block.UPDATE_ALL);
	}
}
