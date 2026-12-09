/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.gametest;

import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

import java.util.UUID;

public final class TestPlayers
{
	private TestPlayers()
	{
	}

	//a real server player standing in the test area
	//its connection drops packets instead of checking them, so other mods' join packets can't fail the test
	//a fresh identity each time, the factory hands back the same player for the same profile
	public static FakePlayer standingAt(GameTestHelper helper, BlockPos relative)
	{
		FakePlayer player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "cosmere_test"));
		Vec3 at = helper.absoluteVec(Vec3.atBottomCenterOf(relative));
		player.moveTo(at.x, at.y, at.z, 0, 0);
		return player;
	}
}
