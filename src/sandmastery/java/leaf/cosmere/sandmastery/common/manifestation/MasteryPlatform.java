/*
 * File updated ~ 10 - 8 - 2024 ~ Leaf
 */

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

import java.util.ArrayList;
import java.util.List;

//ribbons over the shoulder harden into temporary sand under the master's feet
public class MasteryPlatform extends SandmasteryManifestation
{
	public MasteryPlatform(Taldain.Mastery mastery)
	{
		super(mastery);
	}

	@Override
	public boolean isInUse(ISpiritweb data, SandmasterySpiritwebSubmodule submodule, long now)
	{
		return submodule.isHotkeyDown(SandmasteryConstants.PLATFORM_HOTKEY_FLAG);
	}

	@Override
	public void tickRibbons(ISpiritweb data, SandmasterySpiritwebSubmodule submodule, int n, long now)
	{
		if (!submodule.isInUse(mastery))
		{
			return;
		}
		LivingEntity living = data.getLiving();
		Level level = living.level();
		BlockState sand = SandmasteryBlocks.TEMPORARY_SAND_BLOCK.getBlock().defaultBlockState();
		//under the master's own feet, laid flat to their floor: x and z run along the two axes across their gravity
		Direction gravity = GravityChangerAPI.getGravityDirection(living);
		BlockPos centre = MiscHelper.feetBlock(living).relative(gravity, living.isCrouching() ? 2 : 1);
		Direction acrossX = RotationUtil.dirPlayerToWorld(Direction.EAST, gravity);
		Direction acrossZ = RotationUtil.dirPlayerToWorld(Direction.SOUTH, gravity);
		int size = n / 2;

		List<BlockPos> spots = new ArrayList<>();
		int fresh = 0;
		for (int x = -size; x <= size; x++)
		{
			for (int z = -size; z <= size; z++)
			{
				BlockPos pos = centre.relative(acrossX, x).relative(acrossZ, z);
				BlockState there = level.getBlockState(pos);
				if (there.isAir())
				{
					fresh++;
					spots.add(pos);
				}
				else if (there.is(sand.getBlock()))
				{
					spots.add(pos);
				}
			}
		}
		//holding the platform costs a little, each new block of it more
		if (spots.isEmpty() || !submodule.spend(data, 0.02 + 0.25 * fresh))
		{
			return;
		}
		for (BlockPos pos : spots)
		{
			level.setBlockAndUpdate(pos, sand);
			if (living instanceof ServerPlayer player)
			{
				DiemTrials.onSandPlaced(player, pos);
			}
		}
		submodule.touch(mastery, now);
	}
}
