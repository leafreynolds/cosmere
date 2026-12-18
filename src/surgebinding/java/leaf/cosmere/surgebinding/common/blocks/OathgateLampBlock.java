package leaf.cosmere.surgebinding.common.blocks;

import com.mojang.serialization.MapCodec;
import leaf.cosmere.surgebinding.common.blocks.entities.OathgateLampBlockEntity;
import leaf.cosmere.surgebinding.common.gems.GemForm;
import leaf.cosmere.surgebinding.common.gems.Gems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import leaf.cosmere.surgebinding.common.registries.SurgebindingBlockEntities;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.EnumMap;
import java.util.Map;

//worldgen lamps cannot be broken
public class OathgateLampBlock extends BaseEntityBlock
{
	public static final MapCodec<OathgateLampBlock> CODEC = simpleCodec(OathgateLampBlock::new);
	public static final IntegerProperty GEM = IntegerProperty.create("gem", 0, 9);
	public static final IntegerProperty LIGHT = IntegerProperty.create("light", 0, 15);
	public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
	//wall to the south
	private static final VoxelShape NORTH_SHAPE = Block.box(5, 3, 7, 11, 13, 16);
	private static final Map<Direction, VoxelShape> SHAPES = shapes();

	public OathgateLampBlock(Properties properties)
	{
		super(properties.lightLevel(state -> state.getValue(LIGHT)));
		registerDefaultState(stateDefinition.any().setValue(GEM, 0).setValue(LIGHT, 0)
				.setValue(FACING, Direction.NORTH));
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec()
	{
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
	{
		builder.add(GEM, LIGHT, FACING);
	}

	private static Map<Direction, VoxelShape> shapes()
	{
		Map<Direction, VoxelShape> map = new EnumMap<>(Direction.class);
		map.put(Direction.NORTH, NORTH_SHAPE);
		map.put(Direction.SOUTH, Block.box(5, 3, 0, 11, 13, 9));
		map.put(Direction.WEST, Block.box(7, 3, 5, 16, 13, 11));
		map.put(Direction.EAST, Block.box(0, 3, 5, 9, 13, 11));
		return map;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
	{
		return SHAPES.get(state.getValue(FACING));
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context)
	{
		Direction face = context.getClickedFace();
		if (face.getAxis().isVertical())
		{
			return null;
		}
		BlockState state = defaultBlockState().setValue(FACING, face);
		return state.canSurvive(context.getLevel(), context.getClickedPos()) ? state : null;
	}

	@Override
	protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos)
	{
		Direction facing = state.getValue(FACING);
		BlockPos wall = pos.relative(facing.getOpposite());
		return level.getBlockState(wall).isFaceSturdy(level, wall, facing);
	}

	@Override
	protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbour,
	                                 LevelAccessor level, BlockPos pos, BlockPos neighbourPos)
	{
		if (direction == state.getValue(FACING).getOpposite() && !sealed(level, pos)
				&& !state.canSurvive(level, pos))
		{
			return Blocks.AIR.defaultBlockState();
		}
		return super.updateShape(state, direction, neighbour, level, pos, neighbourPos);
	}

	@Override
	protected BlockState rotate(BlockState state, Rotation rotation)
	{
		return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
	}

	@Override
	protected BlockState mirror(BlockState state, Mirror mirror)
	{
		return state.rotate(mirror.getRotation(state.getValue(FACING)));
	}

	@Override
	protected RenderShape getRenderShape(BlockState state)
	{
		return RenderShape.MODEL;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state)
	{
		return new OathgateLampBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
	                                                              BlockEntityType<T> type)
	{
		return level.isClientSide ? null : createTickerHelper(type,
				SurgebindingBlockEntities.OATHGATE_LAMP.get(), OathgateLampBlockEntity::serverTick);
	}

	//placed lamps start empty
	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack)
	{
		super.setPlacedBy(level, pos, state, placer, stack);
		if (level.getBlockEntity(pos) instanceof OathgateLampBlockEntity lamp)
		{
			lamp.markBuilt();
		}
	}

	@Override
	protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
	                                          Player player, InteractionHand hand, BlockHitResult hit)
	{
		boolean cut = Gems.of(stack).map(g -> g.form() == GemForm.CUT).orElse(false);
		if (!cut || !(level.getBlockEntity(pos) instanceof OathgateLampBlockEntity lamp)
				|| lamp.hasGem())
		{
			return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
		}
		if (!level.isClientSide)
		{
			lamp.setGem(stack.copyWithCount(1));
			stack.consume(1, player);
		}
		return ItemInteractionResult.sidedSuccess(level.isClientSide);
	}

	private static boolean sealed(BlockGetter level, BlockPos pos)
	{
		return level.getBlockEntity(pos) instanceof OathgateLampBlockEntity lamp && lamp.sealed();
	}

	@Override
	protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos)
	{
		return sealed(level, pos) ? 0 : super.getDestroyProgress(state, player, level, pos);
	}

	@Override
	public float getExplosionResistance(BlockState state, BlockGetter level, BlockPos pos, Explosion explosion)
	{
		return sealed(level, pos) ? Blocks.BEDROCK.getExplosionResistance()
		                          : super.getExplosionResistance(state, level, pos, explosion);
	}

	//withers and dragons too
	@Override
	public boolean canEntityDestroy(BlockState state, BlockGetter level, BlockPos pos, Entity entity)
	{
		return !sealed(level, pos) && super.canEntityDestroy(state, level, pos, entity);
	}

	@Override
	protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved)
	{
		if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof OathgateLampBlockEntity lamp)
		{
			Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), lamp.takeGem());
		}
		super.onRemove(state, level, pos, newState, moved);
	}
}
