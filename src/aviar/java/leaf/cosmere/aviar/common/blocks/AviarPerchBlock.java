package leaf.cosmere.aviar.common.blocks;

import com.mojang.serialization.MapCodec;
import leaf.cosmere.aviar.common.blocks.entities.AviarPerchBlockEntity;
import leaf.cosmere.aviar.common.entity.AviarShoulders;
import leaf.cosmere.aviar.common.eventHandlers.AviarShoulderEvents;
import leaf.cosmere.aviar.common.registries.AviarBlockEntityTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

//holds one aviar as nbt, sneak with an empty main hand to perch a shoulder bird or take it back
public class AviarPerchBlock extends BaseEntityBlock
{
	public static final MapCodec<AviarPerchBlock> CODEC = simpleCodec(AviarPerchBlock::new);
	public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;

	public static final String PERCH_TAKEN = "aviar.perch_taken";
	public static final String NOT_YOUR_BIRD = "aviar.perch_not_yours";

	//crossbar top, where a perched bird's feet rest
	public static final float PERCH_TOP = 14f / 16f;

	private static final VoxelShape BASE = box(3, 0, 3, 13, 2, 13);
	private static final VoxelShape POST = box(7, 2, 7, 9, 12, 9);
	private static final VoxelShape SHAPE_X =
			Shapes.or(BASE, POST, box(1, 12, 7, 15, 14, 9));
	private static final VoxelShape SHAPE_Z =
			Shapes.or(BASE, POST, box(7, 12, 1, 9, 14, 15));

	public AviarPerchBlock(BlockBehaviour.Properties properties)
	{
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
	}

	public static BlockBehaviour.Properties properties(WoodType wood)
	{
		final Block planks = BuiltInRegistries.BLOCK.get(
				ResourceLocation.withDefaultNamespace(wood.name() + "_planks"));
		//pistons break it rather than refuse, so the bird is let out
		final BlockBehaviour.Properties properties = BlockBehaviour.Properties.of()
				.mapColor(planks.defaultMapColor())
				.instrument(NoteBlockInstrument.BASS)
				.strength(2f, 3f)
				.sound(wood.soundType())
				.noOcclusion()
				.pushReaction(PushReaction.DESTROY);
		final boolean nether = wood == WoodType.CRIMSON || wood == WoodType.WARPED;
		return nether ? properties : properties.ignitedByLava();
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec()
	{
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
	{
		builder.add(FACING);
	}

	//the bird faces whoever placed the perch
	@Nullable
	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context)
	{
		return defaultBlockState()
				.setValue(FACING, context.getHorizontalDirection().getOpposite());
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
	protected VoxelShape getShape(
			BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
	{
		//the crossbar runs across the way the bird faces
		return state.getValue(FACING).getAxis() == Direction.Axis.Z ? SHAPE_X : SHAPE_Z;
	}

	@Override
	protected RenderShape getRenderShape(BlockState state)
	{
		return RenderShape.MODEL;
	}

	@Nullable
	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state)
	{
		return new AviarPerchBlockEntity(pos, state);
	}

	@Nullable
	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
			Level level, BlockState state, BlockEntityType<T> type)
	{
		return level.isClientSide
		       ? null
		       : createTickerHelper(type, AviarBlockEntityTypes.PERCH.get(),
				       AviarPerchBlockEntity::serverTick);
	}

	@Override
	protected InteractionResult useWithoutItem(
			BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
	{
		if (player.isSpectator()
				|| !player.isSecondaryUseActive()
				|| !AviarShoulders.hasEmptyMainHand(player)
				|| !(level.getBlockEntity(pos) instanceof AviarPerchBlockEntity perch))
		{
			return InteractionResult.PASS;
		}

		//shoulders and the stored bird are both synced
		final AviarShoulders.Shoulder carried = AviarShoulders.findAviar(player);
		if (carried == null && !perch.hasBird())
		{
			return InteractionResult.PASS;
		}

		if (level.isClientSide)
		{
			return InteractionResult.SUCCESS;
		}

		if (!perch.hasBird())
		{
			return perchBird(perch, carried);
		}

		if (!perch.isOwnedBy(player) && carried != null)
		{
			player.displayClientMessage(Component.translatable(PERCH_TAKEN), true);
			return InteractionResult.CONSUME;
		}
		return takeBird(perch, player);
	}

	private static InteractionResult perchBird(
			AviarPerchBlockEntity perch, AviarShoulders.Shoulder carried)
	{
		if (!perch.tryStoreBird(carried.tag().copy()))
		{
			return InteractionResult.CONSUME;
		}

		carried.set().accept(new CompoundTag());
		return InteractionResult.SUCCESS;
	}

	private static InteractionResult takeBird(AviarPerchBlockEntity perch, Player player)
	{
		if (!perch.isOwnedBy(player))
		{
			player.displayClientMessage(Component.translatable(NOT_YOUR_BIRD), true);
			return InteractionResult.CONSUME;
		}

		if (!AviarShoulders.hasFreeShoulder(player))
		{
			player.displayClientMessage(
					Component.translatable(AviarShoulderEvents.SHOULDERS_FULL), true);
			return InteractionResult.CONSUME;
		}

		AviarShoulders.putOnFreeShoulder(player, perch.takeBird());
		return InteractionResult.SUCCESS;
	}

	//covers hands, explosions, pistons and commands,
	//don't delete the damn bird
	@Override
	protected void onRemove(
			BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved)
	{
		if (!state.is(newState.getBlock())
				&& level.getBlockEntity(pos) instanceof AviarPerchBlockEntity perch)
		{
			perch.releaseBird();
		}
		super.onRemove(state, level, pos, newState, moved);
	}
}
