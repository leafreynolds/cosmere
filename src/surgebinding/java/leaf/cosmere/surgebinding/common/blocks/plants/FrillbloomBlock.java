package leaf.cosmere.surgebinding.common.blocks.plants;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;

public class FrillbloomBlock extends RetractingPlantBlock implements BonemealableBlock
{
	public static final MapCodec<FrillbloomBlock> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
			DyeColor.CODEC.fieldOf("colour").forGetter(block -> block.colour),
			propertiesCodec()
	).apply(instance, FrillbloomBlock::new));
	public static final BooleanProperty TALL = BooleanProperty.create("tall");
	static final VoxelShape OPEN = Block.box(2, 0, 2, 14, 14, 14);
	static final VoxelShape OPEN_TALL = Block.box(1, 0, 1, 15, 24, 15);
	static final VoxelShape SHUT = Block.box(5, 0, 5, 11, 7, 11);

	private final DyeColor colour;

	public FrillbloomBlock(DyeColor colour, Properties properties)
	{
		super(properties);
		this.colour = colour;
		registerDefaultState(defaultBlockState().setValue(TALL, false));
	}

	public DyeColor colour()
	{
		return colour;
	}

	@Override
	protected @NotNull MapCodec<? extends Block> codec()
	{
		return CODEC;
	}

	@Override
	public double senseRange()
	{
		return 2.0;
	}

	@Override
	protected VoxelShape shape(BlockState state)
	{
		return isRetracted(state) ? SHUT : state.getValue(TALL) ? OPEN_TALL : OPEN;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
	{
		super.createBlockStateDefinition(builder);
		builder.add(TALL);
	}

	@Override
	protected @NotNull BlockState updateShape(@NotNull BlockState state, @NotNull Direction direction,
	                                          @NotNull BlockState neighbour, @NotNull LevelAccessor level,
	                                          @NotNull BlockPos pos, @NotNull BlockPos neighbourPos)
	{
		final BlockState updated = super.updateShape(state, direction, neighbour, level, pos, neighbourPos);
		if (updated.is(this) && direction == Direction.UP && updated.getValue(TALL) && !neighbour.isAir())
		{
			return updated.setValue(TALL, false);
		}
		return updated;
	}

	@Override
	public boolean isValidBonemealTarget(@NotNull LevelReader level, @NotNull BlockPos pos, @NotNull BlockState state)
	{
		return !state.getValue(TALL) && level.isEmptyBlock(pos.above());
	}

	@Override
	public boolean isBonemealSuccess(@NotNull Level level, @NotNull RandomSource random, @NotNull BlockPos pos, @NotNull BlockState state)
	{
		return true;
	}

	@Override
	public void performBonemeal(@NotNull ServerLevel level, @NotNull RandomSource random, @NotNull BlockPos pos, @NotNull BlockState state)
	{
		level.setBlock(pos, state.setValue(TALL, true), Block.UPDATE_ALL);
	}
}
