package leaf.cosmere.surgebinding.common.worldgen.oathgate;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Set;

final class GuardedCanvas implements BlockCanvas
{
	private final BlockCanvas inner;
	private final Set<Long> guard;

	public GuardedCanvas(BlockCanvas inner, Set<Long> guard)
	{
		this.inner = inner;
		this.guard = guard;
	}

	@Override
	public void set(int x, int y, int z, BlockState state)
	{
		if (!guard.contains(BlockPos.asLong(x, y, z)))
		{
			inner.set(x, y, z, state);
		}
	}

	@Override
	public void clear(int x, int y, int z)
	{
		if (!guard.contains(BlockPos.asLong(x, y, z)))
		{
			inner.clear(x, y, z);
		}
	}

	@Override
	public boolean solid(int x, int y, int z)
	{
		return inner.solid(x, y, z);
	}

	@Override
	public boolean wet(int x, int y, int z)
	{
		return inner.wet(x, y, z);
	}

	@Override
	public BlockState get(int x, int y, int z)
	{
		return inner.get(x, y, z);
	}

	@Override
	public int minX()
	{
		return inner.minX();
	}

	@Override
	public int maxX()
	{
		return inner.maxX();
	}

	@Override
	public int minZ()
	{
		return inner.minZ();
	}

	@Override
	public int maxZ()
	{
		return inner.maxZ();
	}

	@Override
	public int minY()
	{
		return inner.minY();
	}
}
