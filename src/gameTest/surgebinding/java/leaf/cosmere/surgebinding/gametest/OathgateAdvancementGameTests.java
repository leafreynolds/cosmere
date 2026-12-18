package leaf.cosmere.surgebinding.gametest;

import com.mojang.authlib.GameProfile;
import leaf.cosmere.gametest.HarnessGameTests;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.oathgate.OathgateTravel;
import leaf.cosmere.surgebinding.common.oathgate.OathgateTravel.Frame;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

//roshar advancements
@GameTestHolder(Surgebinding.MODID)
@PrefixGameTestTemplate(false)
public class OathgateAdvancementGameTests
{
	private static final List<String> IDS = List.of(
			"roshar/root", "roshar/find_oathgate", "roshar/use_oathgate", "roshar/oathgate_shadesmar",
			"roshar/urithiru");

	private static AdvancementHolder advancement(GameTestHelper helper, String path)
	{
		return helper.getLevel().getServer().getAdvancements().get(Surgebinding.rl(path));
	}

	//reaches past its floor, alone in its batch
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE,
			batch = "oathgate_advancements")
	public static void travelGrantsTheGateAdvancement(GameTestHelper helper)
	{
		for (String id : IDS)
		{
			helper.assertTrue(advancement(helper, id) != null, id + " should load");
		}
		helper.assertTrue(advancement(helper, "roshar/find_oathgate").value().parent()
						.equals(Optional.of(Surgebinding.rl("roshar/root"))),
				"finding a gate should hang off the root");

		var level = helper.getLevel();
		//fake players never earn advancements
		//so a real one borrows a fake's dead connection
		ServerPlayer player = new ServerPlayer(level.getServer(), level,
				new GameProfile(UUID.randomUUID(), "oathgate_test"), ClientInformation.createDefault());
		player.connection = FakePlayerFactory.getMinecraft(level).connection;
		Frame from = new Frame(level, helper.absolutePos(new BlockPos(3, 1, 3)), Direction.SOUTH, 3, 4,
				List.of(), true);
		Vec3 on = helper.absoluteVec(new Vec3(3.5, 2, 3.5));
		player.teleportTo(on.x, on.y, on.z);
		Frame to = new Frame(level, from.centre().offset(0, 0, 40), Direction.SOUTH, 3, 3, List.of(), true);
		OathgateTravel.move(List.of(player), from, to);

		var progress = player.getAdvancements();
		helper.assertTrue(progress.getOrStartProgress(advancement(helper, "roshar/use_oathgate")).isDone(),
				"a gate trip should grant the travel advancement");
		helper.assertFalse(progress.getOrStartProgress(advancement(helper, "roshar/oathgate_shadesmar"))
				.isDone(), "a trip within roshar should not count as crossing");
		helper.succeed();
	}
}
