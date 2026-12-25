/*
 * File updated ~ 29 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.surgebinding.common.worldgen.oathgate;

import net.minecraft.world.level.block.state.BlockState;

//builders loop over what's covered
public interface BlockCanvas
{
	void set(int x, int y, int z, BlockState state);

	void clear(int x, int y, int z);

	boolean solid(int x, int y, int z);

	boolean wet(int x, int y, int z);

	//null where the canvas can't tell
	default BlockState get(int x, int y, int z)
	{
		return null;
	}

	int minX();

	int maxX();

	int minZ();

	int maxZ();

	int minY();

	@FunctionalInterface
	interface ColumnConsumer
	{
		void accept(int x, int z);
	}

	default void columns(int x0, int z0, int x1, int z1, ColumnConsumer consumer)
	{
		int ax = Math.max(Math.min(x0, x1), minX());
		int bx = Math.min(Math.max(x0, x1), maxX());
		int az = Math.max(Math.min(z0, z1), minZ());
		int bz = Math.min(Math.max(z0, z1), maxZ());
		for (int x = ax; x <= bx; x++)
		{
			for (int z = az; z <= bz; z++)
			{
				consumer.accept(x, z);
			}
		}
	}

	default boolean covers(int x, int z)
	{
		return x >= minX() && x <= maxX() && z >= minZ() && z <= maxZ();
	}

	default void fillDown(int x, int y, int z, BlockState state, int maxDepth)
	{
		int floor = Math.max(minY(), y - maxDepth);
		for (int yy = y; yy >= floor && !solid(x, yy, z); yy--)
		{
			set(x, yy, z, state);
		}
	}
}
