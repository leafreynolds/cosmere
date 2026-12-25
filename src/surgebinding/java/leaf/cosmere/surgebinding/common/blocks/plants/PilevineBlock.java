package leaf.cosmere.surgebinding.common.blocks.plants;

import com.mojang.serialization.MapCodec;
import leaf.cosmere.surgebinding.common.registries.SurgebindingItems;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;

public class PilevineBlock extends RosharPlantBlock
{
	public static final MapCodec<PilevineBlock> CODEC = simpleCodec(PilevineBlock::new);
	public static final BooleanProperty TOP = BooleanProperty.create("top");
	public static final BooleanProperty FRUIT = BooleanProperty.create("fruit");

	static final int REGROW_ODDS = 20;
	public static final int MAX_PILE = 4;
	static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 16, 15);

	public PilevineBlock(Properties properties)
	{
		super(properties.randomTicks());
		registerDefaultState(defaultBlockState().setValue(TOP, true).setValue(FRUIT, true));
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
		builder.add(TOP, FRUIT);
	}

	@Override
	protected VoxelShape shape(BlockState state)
	{
		return SHAPE;
	}

	@Override
	protected boolean canSurvive(@NotNull BlockState state, @NotNull LevelReader level, @NotNull BlockPos pos)
	{
		int below = 0;
		while (below < MAX_PILE && level.getBlockState(pos.below(below + 1)).getBlock() instanceof PilevineBlock)
		{
			below++;
		}
		return below == 0 ? super.canSurvive(state, level, pos) : below < MAX_PILE;
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context)
	{
		return super.getStateForPlacement(context).setValue(FRUIT, false).setValue(TOP,
				!(context.getLevel().getBlockState(context.getClickedPos().above()).getBlock() instanceof PilevineBlock));
	}

	public static boolean ripe(BlockState state)
	{
		return state.getValue(TOP) && state.getValue(FRUIT);
	}

	@Override
	protected void randomTick(@NotNull BlockState state, @NotNull ServerLevel level, @NotNull BlockPos pos,
	                          @NotNull RandomSource random)
	{
		if (state.getValue(TOP) && !state.getValue(FRUIT) && random.nextInt(REGROW_ODDS) == 0)
		{
			level.setBlock(pos, state.setValue(FRUIT, true), Block.UPDATE_CLIENTS);
		}
	}

	@Override
	protected @NotNull InteractionResult useWithoutItem(@NotNull BlockState state, @NotNull Level level,
	                                                    @NotNull BlockPos pos, @NotNull Player player,
	                                                    @NotNull BlockHitResult hit)
	{
		if (!ripe(state))
		{
			return super.useWithoutItem(state, level, pos, player, hit);
		}
		if (!level.isClientSide)
		{
			popResource(level, pos, new ItemStack(SurgebindingItems.PILEVINE_FRUIT.get(), 1 + level.random.nextInt(2)));
			level.playSound(null, pos, SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, SoundSource.BLOCKS, 1f,
					0.8f + level.random.nextFloat() * 0.4f);
			level.setBlock(pos, state.setValue(FRUIT, false), Block.UPDATE_CLIENTS);
			level.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(player, state));
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}

	@Override
	protected @NotNull BlockState updateShape(@NotNull BlockState state, @NotNull Direction direction,
	                                          @NotNull BlockState neighbour, @NotNull LevelAccessor level,
	                                          @NotNull BlockPos pos, @NotNull BlockPos neighbourPos)
	{
		final BlockState updated = super.updateShape(state, direction, neighbour, level, pos, neighbourPos);
		return direction == Direction.UP && updated.getBlock() == this
		       ? updated.setValue(TOP, !(neighbour.getBlock() instanceof PilevineBlock)) : updated;
	}
}
