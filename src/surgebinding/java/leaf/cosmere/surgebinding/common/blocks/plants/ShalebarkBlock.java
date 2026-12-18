package leaf.cosmere.surgebinding.common.blocks.plants;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;

public class ShalebarkBlock extends RetractingPlantBlock
{
	public static final MapCodec<ShalebarkBlock> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
			DyeColor.CODEC.fieldOf("colour").forGetter(block -> block.colour),
			propertiesCodec()
	).apply(instance, ShalebarkBlock::new));
	static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 9, 15);
	static final VoxelShape STACKED = Block.box(1, 0, 1, 15, 16, 15);
	//grows like cactus
	public static final BooleanProperty UP = BlockStateProperties.UP;

	private final DyeColor colour;

	public ShalebarkBlock(DyeColor colour, Properties properties)
	{
		super(properties);
		this.colour = colour;
		registerDefaultState(defaultBlockState().setValue(UP, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
	{
		super.createBlockStateDefinition(builder);
		builder.add(UP);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context)
	{
		final BlockState state = super.getStateForPlacement(context);
		return state.setValue(UP,
				context.getLevel().getBlockState(context.getClickedPos().above()).getBlock() instanceof ShalebarkBlock);
	}

	@Override
	protected @NotNull BlockState updateShape(@NotNull BlockState state, @NotNull Direction direction,
	                                          @NotNull BlockState neighbour, @NotNull LevelAccessor level,
	                                          @NotNull BlockPos pos, @NotNull BlockPos neighbourPos)
	{
		final BlockState updated = super.updateShape(state, direction, neighbour, level, pos, neighbourPos);
		return direction == Direction.UP && updated.getBlock() == this
		       ? updated.setValue(UP, neighbour.getBlock() instanceof ShalebarkBlock) : updated;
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

	//up to three high
	public static final int MAX_HEAP = 3;

	@Override
	protected boolean canSurvive(@NotNull BlockState state, @NotNull LevelReader level, @NotNull BlockPos pos)
	{
		int below = 0;
		while (below < MAX_HEAP && level.getBlockState(pos.below(below + 1)).getBlock() instanceof ShalebarkBlock)
		{
			below++;
		}
		if (below == 0)
		{
			return super.canSurvive(state, level, pos);
		}
		return below < MAX_HEAP;
	}

	@Override
	public double senseRange()
	{
		return 2.5;
	}

	@Override
	protected VoxelShape shape(BlockState state)
	{
		return state.getValue(UP) ? STACKED : SHAPE;
	}
}
