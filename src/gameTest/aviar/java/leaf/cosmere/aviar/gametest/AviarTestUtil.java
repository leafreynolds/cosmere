package leaf.cosmere.aviar.gametest;

import leaf.cosmere.aviar.common.entity.AviarBird;
import leaf.cosmere.aviar.common.registries.AviarEntityTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import com.mojang.authlib.GameProfile;
import java.util.UUID;

public class AviarTestUtil
{
	//no free will so goals can't wander it out of range mid test
	public static AviarBird spawnAviar(GameTestHelper helper, BlockPos pos)
	{
		return helper.spawnWithNoFreeWill(AviarEntityTypes.AVIAR_ENTITY.get(), pos);
	}

	public static AviarBird spawnTamedAviar(GameTestHelper helper, Player owner, BlockPos pos)
	{
		final AviarBird bird = spawnAviar(helper, pos);
		bird.tame(owner);
		return bird;
	}

	//real server player without a connection, so it is in the level's player list
	public static ServerPlayer makeOwner(GameTestHelper helper)
	{
		final var level = helper.getLevel();
		final ServerPlayer player = FakePlayerFactory.get(
				level, new GameProfile(UUID.randomUUID(), "aviar_owner"));
		player.setGameMode(GameType.SURVIVAL);
		player.moveTo(helper.absoluteVec(new BlockPos(3, 2, 3).getCenter()));
		level.addNewPlayer(player);
		return player;
	}

	public static void removeOwner(GameTestHelper helper, ServerPlayer player)
	{
		helper.getLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
	}
}
