package leaf.cosmere.aviar.common.entity;

import leaf.cosmere.aviar.common.blocks.entities.AviarPerchBlockEntity;
import leaf.cosmere.aviar.common.config.AviarConfigs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

//keeps a knocked out aviar from being lost to lava, walls or the void
public class AviarRescue
{
	public static final int SAFE_SPOT_RADIUS = 8;

	public static boolean isInDanger(AviarBird bird)
	{
		final ServerLevel level = (ServerLevel) bird.level();
		final BlockPos pos = bird.blockPosition();

		return bird.isInFluidType()
		       || bird.isOnFire()
		       || level.getBlockState(pos).is(BlockTags.FIRE)
		       || bird.isInWall()
		       || bird.getY() < level.getMinBuildHeight();
	}

	public static Optional<BlockPos> findSafeSpot(ServerLevel level, BlockPos origin, int radius)
	{
		BlockPos best = null;
		double bestDistance = Double.MAX_VALUE;

		for (BlockPos pos : BlockPos.betweenClosed(
				origin.offset(-radius, -radius, -radius),
				origin.offset(radius, radius, radius)))
		{
			final double distance = pos.distSqr(origin);
			if (distance >= bestDistance || !isSafe(level, pos))
			{
				continue;
			}
			best = pos.immutable();
			bestDistance = distance;
		}

		return Optional.ofNullable(best);
	}

	private static boolean isSafe(ServerLevel level, BlockPos pos)
	{
		//unloaded chunks would be generated just to look at them
		if (!level.isInWorldBounds(pos) || !level.isLoaded(pos))
		{
			return false;
		}

		final BlockPos below = pos.below();
		if (!level.isInWorldBounds(below)
				|| !level.getBlockState(below).isFaceSturdy(level, below, Direction.UP))
		{
			return false;
		}

		return isFree(level, pos) && isFree(level, pos.above());
	}

	private static boolean isFree(ServerLevel level, BlockPos pos)
	{
		final BlockState state = level.getBlockState(pos);
		return state.getCollisionShape(level, pos).isEmpty()
		       && state.getFluidState().isEmpty()
		       && !state.is(BlockTags.FIRE);
	}

	public static void rescue(AviarBird bird)
	{
		if (!(bird.level() instanceof ServerLevel level))
		{
			return;
		}

		final Optional<BlockPos> spot = findSafeSpot(level, bird.blockPosition(), SAFE_SPOT_RADIUS);
		if (spot.isPresent())
		{
			moveTo(bird, level, Vec3.atBottomCenterOf(spot.get()));
			return;
		}

		if (moveToOwner(bird) || sendHome(bird))
		{
			return;
		}

		moveToSharedSpawn(bird);
	}

	private static boolean moveToOwner(AviarBird bird)
	{
		final var ownerId = bird.getOwnerUUID();
		final MinecraftServer server = bird.getServer();
		if (ownerId == null || server == null)
		{
			return false;
		}

		//a dead or spectating owner is no safe place to land
		final ServerPlayer owner = findOwner(server, ownerId);
		if (owner == null || !owner.isAlive() || owner.isSpectator())
		{
			return false;
		}

		final ServerLevel ownerLevel = owner.serverLevel();
		final Vec3 target = findSafeSpot(ownerLevel, owner.blockPosition(), SAFE_SPOT_RADIUS)
				.map(Vec3::atBottomCenterOf)
				.orElse(owner.position());
		moveTo(bird, ownerLevel, target);
		return true;
	}

	//asking each level also finds players who never went through the player list
	@Nullable
	static ServerPlayer findOwner(MinecraftServer server, UUID ownerId)
	{
		for (ServerLevel level : server.getAllLevels())
		{
			if (level.getPlayerByUUID(ownerId) instanceof ServerPlayer player)
			{
				return player;
			}
		}
		return null;
	}

	public static boolean ownerIsFar(AviarBird bird)
	{
		final var ownerId = bird.getOwnerUUID();
		final MinecraftServer server = bird.getServer();
		if (ownerId == null || server == null)
		{
			return true;
		}

		final ServerPlayer owner = findOwner(server, ownerId);
		if (owner == null || owner.level() != bird.level())
		{
			return true;
		}

		final double range = AviarConfigs.SERVER.KNOCKOUT_HOME_DISTANCE.get();
		return owner.distanceToSqr(bird) > range * range;
	}

	//the bird is removed too, so it can't be in two places at once
	public static boolean sendHome(AviarBird bird)
	{
		final Optional<AviarPerchBlockEntity> perch = findHomePerch(bird);
		if (perch.isEmpty()
				|| perch.get().hasBird()
				|| !perch.get().tryStoreBird(AviarBirdTags.save(bird)))
		{
			return false;
		}

		bird.discard();
		return true;
	}

	public static Optional<AviarPerchBlockEntity> findHomePerch(AviarBird bird)
	{
		final MinecraftServer server = bird.getServer();
		final Optional<GlobalPos> home = bird.getHomePerch();
		if (server == null || home.isEmpty())
		{
			return Optional.empty();
		}

		final ServerLevel homeLevel = server.getLevel(home.get().dimension());
		if (homeLevel == null)
		{
			return Optional.empty();
		}

		final BlockPos pos = home.get().pos();
		//the chunk is loaded on purpose, a perch far away is the normal case
		return homeLevel.getChunkAt(pos).getBlockEntity(pos) instanceof AviarPerchBlockEntity perch
		       ? Optional.of(perch)
		       : Optional.empty();
	}

	//the chunk around a bird left behind may unload next, and an unloaded bird never ticks
	public static void sendDownedBirdsHome(ServerPlayer owner, boolean loggingOut)
	{
		final MinecraftServer server = owner.getServer();
		if (server == null || !AviarConfigs.SERVER.PERCH_TELEPORT_HOME.get())
		{
			return;
		}

		for (ServerLevel level : server.getAllLevels())
		{
			//sending a bird home removes it, which can't happen mid iteration
			final List<AviarBird> downed = new ArrayList<>();
			for (Entity entity : level.getAllEntities())
			{
				if (entity instanceof AviarBird bird
						&& bird.isTame()
						&& bird.isKnockedOut()
						&& owner.getUUID().equals(bird.getOwnerUUID()))
				{
					downed.add(bird);
				}
			}

			//a player logging off is still in the level when the event fires
			downed.stream()
					.filter(bird -> loggingOut || ownerIsFar(bird))
					.forEach(AviarRescue::sendHome);
		}
	}

	private static void moveToSharedSpawn(AviarBird bird)
	{
		final MinecraftServer server = bird.getServer();
		if (server == null)
		{
			return;
		}

		final ServerLevel overworld = server.overworld();
		final BlockPos spawn = overworld.getHeightmapPos(
				Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, overworld.getSharedSpawnPos());
		moveTo(bird, overworld, Vec3.atBottomCenterOf(spawn));
	}

	//the bird stays knocked out, a cross dimension move rebuilds it from its saved data
	private static void moveTo(AviarBird bird, ServerLevel level, Vec3 target)
	{
		if (bird.level() == level)
		{
			bird.teleportTo(target.x, target.y, target.z);
			bird.setDeltaMovement(Vec3.ZERO);
			bird.resetFallDistance();
			bird.clearFire();
			return;
		}

		final var moved = bird.changeDimension(new DimensionTransition(
				level, target, Vec3.ZERO, bird.getYRot(), bird.getXRot(),
				DimensionTransition.DO_NOTHING));
		if (moved != null)
		{
			moved.resetFallDistance();
			moved.clearFire();
		}
	}

	//called once a second while knocked out
	public static void tickDowned(AviarBird bird)
	{
		if (AviarConfigs.SERVER.PERCH_TELEPORT_HOME.get() && ownerIsFar(bird) && sendHome(bird))
		{
			return;
		}

		if (isInDanger(bird))
		{
			rescue(bird);
		}
	}
}
