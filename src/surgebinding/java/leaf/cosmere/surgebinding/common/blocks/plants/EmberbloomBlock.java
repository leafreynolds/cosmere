package leaf.cosmere.surgebinding.common.blocks.plants;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;

public class EmberbloomBlock extends RosharPlantBlock
{
	public static final MapCodec<EmberbloomBlock> CODEC = simpleCodec(EmberbloomBlock::new);
	static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 15, 15);

	public EmberbloomBlock(Properties properties)
	{
		super(properties);
	}

	@Override
	protected @NotNull MapCodec<? extends Block> codec()
	{
		return CODEC;
	}

	@Override
	protected VoxelShape shape(BlockState state)
	{
		return SHAPE;
	}
}
