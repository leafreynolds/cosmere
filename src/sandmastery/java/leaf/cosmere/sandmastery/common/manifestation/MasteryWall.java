package leaf.cosmere.sandmastery.common.manifestation;

import dev.munebase.gravity_api.api.GravityChangerAPI;
import dev.munebase.gravity_api.util.RotationUtil;
import leaf.cosmere.api.Taldain;
import leaf.cosmere.api.spiritweb.ISpiritweb;
import leaf.cosmere.sandmastery.common.capabilities.SandmasterySpiritwebSubmodule;
import leaf.cosmere.sandmastery.common.diem.trial.DiemTrials;
import leaf.cosmere.sandmastery.common.registries.SandmasteryBlocks;
import leaf.cosmere.sandmastery.common.utils.MiscHelper;
import leaf.cosmere.sandmastery.common.utils.SandmasteryConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;

//press to raise a wall of sand ahead, press again to let it crumble. Its ribbons hold it up, so they're out of the field while it stands
public class MasteryWall extends SandmasteryManifestation
{
	public MasteryWall(Taldain.Mastery mastery)
	{
		super(mastery);
	}

	@Override
	public boolean isInUse(ISpiritweb data, SandmasterySpiritwebSubmodule submodule, long now)
	{
		return submodule.hasWall();
	}

	@Override
	public void tickRibbons(ISpiritweb data, SandmasterySpiritwebSubmodule submodule, int n, long now)
	{
		LivingEntity living = data.getLiving();
		if (submodule.wasPressed(SandmasteryConstants.WALL_HOTKEY_FLAG))
		{
			if (submodule.hasWall())
			{
				submodule.setWall(null, 0);
				return;
			}
			raise(living, submodule, n, now);
		}

		List<BlockPos> wall = submodule.getWall();
		if (wall == null)
		{
			return;
		}
		BlockPos middle = wall.get(submodule.getWallWidth() / 2);
		if (living.position().distanceTo(Vec3.atCenterOf(middle)) > 8 + n)
		{
			submodule.setWall(null, 0);
			return;
		}

		Level level = living.level();
		BlockState sand = SandmasteryBlocks.TEMPORARY_SAND_BLOCK.getBlock().defaultBlockState();
		int rows = wall.size() / submodule.getWallWidth();
		if (submodule.getWallRows() < rows && living.tickCount % 2 == 0)
		{
			//rises one row at a time
			int row = submodule.getWallRows();
			for (BlockPos pos : wall.subList(row * submodule.getWallWidth(), (row + 1) * submodule.getWallWidth()))
			{
				if (level.getBlockState(pos).isAir())
				{
					if (!submodule.spend(data, 0.25))
					{
						submodule.setWall(null, 0);
						return;
					}
					level.setBlockAndUpdate(pos, sand);
					if (living instanceof ServerPlayer player)
					{
						DiemTrials.onSandPlaced(player, pos);
					}
				}
			}
			submodule.addWallRow();
		}
		else if (living.tickCount % 20 == 0)
		{
			//temporary sand crumbles unless the ribbons keep holding it
			if (!submodule.spend(data, 0.01 * wall.size()))
			{
				submodule.setWall(null, 0);
				return;
			}
			for (BlockPos pos : wall)
			{
				if (level.getBlockState(pos).is(sand.getBlock()))
				{
					level.setBlockAndUpdate(pos, sand);
				}
			}
		}
	}

	private void raise(LivingEntity living, SandmasterySpiritwebSubmodule submodule, int n, long now)
	{
		//worked out on the master's own floor, then turned to the world, so a master on a wall or ceiling raises it from there
		Direction gravity = GravityChangerAPI.getGravityDirection(living);
		Direction up = gravity.getOpposite();
		Direction localFacing = Direction.fromYRot(living.getYRot());
		Direction facing = RotationUtil.dirPlayerToWorld(localFacing, gravity);
		BlockPos centre = MiscHelper.feetBlock(living).relative(facing, 2);
		//settle onto the ground ahead
		for (int i = 0; i < 4 && living.level().getBlockState(centre.relative(gravity)).isAir(); i++)
		{
			centre = centre.relative(gravity);
		}
		int width = 1 + n;
		submodule.setWall(MiscHelper.wallBlocks(centre, RotationUtil.dirPlayerToWorld(localFacing.getClockWise(), gravity), up, width, 2 + n / 2), width);
		submodule.markAction(mastery, now, Vec3.atCenterOf(centre.relative(up)));
	}

	@Override
	public void tickAlways(ISpiritweb data, SandmasterySpiritwebSubmodule submodule, long now)
	{
		if (submodule.hasWall() && submodule.getAllocated(mastery) <= 0)
		{
			submodule.setWall(null, 0);
		}
	}
}
