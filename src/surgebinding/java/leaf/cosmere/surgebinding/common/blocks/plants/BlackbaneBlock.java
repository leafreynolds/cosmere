package leaf.cosmere.surgebinding.common.blocks.plants;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;

//a poisonous unclaimed hills plant
public class BlackbaneBlock extends RosharPlantBlock
{
	public static final MapCodec<BlackbaneBlock> CODEC = simpleCodec(BlackbaneBlock::new);
	static final VoxelShape SHAPE = Block.box(3, 0, 3, 13, 12, 13);

	public BlackbaneBlock(Properties properties)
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
