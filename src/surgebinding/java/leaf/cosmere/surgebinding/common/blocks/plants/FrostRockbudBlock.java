package leaf.cosmere.surgebinding.common.blocks.plants;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;

public class FrostRockbudBlock extends RetractingPlantBlock
{
	public static final MapCodec<FrostRockbudBlock> CODEC = simpleCodec(FrostRockbudBlock::new);
	static final VoxelShape HALF_OPEN = Block.box(5, 0, 5, 11, 5, 11);
	static final VoxelShape SHUT = Block.box(5.5, 0, 5.5, 10.5, 4, 10.5);

	public FrostRockbudBlock(Properties properties)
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
		return isRetracted(state) ? SHUT : HALF_OPEN;
	}

	@Override
	protected @NotNull VoxelShape getCollisionShape(@NotNull BlockState state, @NotNull BlockGetter level,
	                                                @NotNull BlockPos pos, @NotNull CollisionContext context)
	{
		return SHUT;
	}
}
