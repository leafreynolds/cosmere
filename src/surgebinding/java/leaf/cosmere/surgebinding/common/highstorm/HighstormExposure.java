package leaf.cosmere.surgebinding.common.highstorm;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

//cover means something solid to the east
public final class HighstormExposure
{
	public static final double REACH = 16;
	private static final double STEP = 0.5;
	private static final int MIN_SKY_LIGHT = 14;

	//rising ray sees over low walls
	private static final Vec3[] RAYS = {
			new Vec3(1, 0, 0),
			new Vec3(1, 0.5, 0).normalize(),
	};

	private HighstormExposure()
	{
	}

	public static boolean isExposed(Level level, Vec3 from)
	{
		final BlockPos at = BlockPos.containing(from);
		if (level.getBrightness(LightLayer.SKY, at) < MIN_SKY_LIGHT)
		{
			return false;
		}
		for (Vec3 ray : RAYS)
		{
			if (!blocked(level, from, ray))
			{
				return true;
			}
		}
		return false;
	}

	private static boolean stops(Level level, BlockPos pos, BlockState state)
	{
		if (state.is(BlockTags.LEAVES) || state.is(BlockTags.FENCES) || state.is(Blocks.IRON_BARS))
		{
			return false;
		}
		if (state.isCollisionShapeFullBlock(level, pos))
		{
			return true;
		}
		final VoxelShape shape = state.getCollisionShape(level, pos);
		return !shape.isEmpty()
				&& (covers(shape, Direction.Axis.X) || covers(shape, Direction.Axis.Y));
	}

	private static boolean covers(VoxelShape shape, Direction.Axis along)
	{
		for (int a = 0; a < 4; a++)
		{
			for (int b = 0; b < 4; b++)
			{
				final double u = (a + 0.5) / 4;
				final double v = (b + 0.5) / 4;
				boolean hit = false;
				for (AABB box : shape.toAabbs())
				{
					final boolean inside = along == Direction.Axis.X
					                       ? box.minY <= u && u <= box.maxY && box.minZ <= v && v <= box.maxZ
					                       : box.minX <= u && u <= box.maxX && box.minZ <= v && v <= box.maxZ;
					if (inside)
					{
						hit = true;
						break;
					}
				}
				if (!hit)
				{
					return false;
				}
			}
		}
		return true;
	}

	private static boolean blocked(Level level, Vec3 from, Vec3 ray)
	{
		final BlockPos start = BlockPos.containing(from);
		//door panel in our own block
		final BlockState here = level.getBlockState(start);
		if (stops(level, start, here)
				&& here.getCollisionShape(level, start).max(Direction.Axis.X) > from.x - start.getX())
		{
			return true;
		}
		BlockPos last = start;
		for (double d = STEP; d <= REACH; d += STEP)
		{
			final BlockPos pos = BlockPos.containing(from.add(ray.scale(d)));
			if (pos.equals(last) || pos.equals(start))
			{
				continue;
			}
			last = pos;
			if (!level.isLoaded(pos))
			{
				return false;
			}
			if (stops(level, pos, level.getBlockState(pos)))
			{
				return true;
			}
		}
		return false;
	}
}
