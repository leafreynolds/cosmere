package leaf.cosmere.surgebinding.common.blocks.plants;

import com.mojang.serialization.MapCodec;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;

public class RosharanGrassBlock extends RetractingPlantBlock
{
	public static final MapCodec<RosharanGrassBlock> CODEC = simpleCodec(RosharanGrassBlock::new);
	static final VoxelShape OPEN = Block.box(2, 0, 2, 14, 10, 14);
	static final VoxelShape SHUT = Block.box(2, 0, 2, 14, 2, 14);

	public RosharanGrassBlock(Properties properties)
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
		return 1.8;
	}

	@Override
	protected int reopenDelay(RandomSource random)
	{
		return 40 + random.nextInt(60);
	}

	@Override
	protected VoxelShape shape(BlockState state)
	{
		return isRetracted(state) ? SHUT : OPEN;
	}
}
