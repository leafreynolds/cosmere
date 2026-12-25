package leaf.cosmere.surgebinding.common.oathgate;

import leaf.cosmere.api.investiture.InvestitureUnits;
import leaf.cosmere.common.cap.entity.SpiritwebCapability;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.blocks.OathgateKeyholeBlock;
import leaf.cosmere.surgebinding.common.blocks.entities.OathgateLampBlockEntity;
import leaf.cosmere.surgebinding.common.capabilities.SurgebindingSpiritwebSubmodule;
import leaf.cosmere.surgebinding.common.gems.Gems;
import leaf.cosmere.surgebinding.common.gems.Sphere;
import leaf.cosmere.surgebinding.common.items.HonorbladeItem;
import leaf.cosmere.surgebinding.common.items.ShardbladeItem;
import leaf.cosmere.surgebinding.common.network.packets.OpenOathgateScreenMessage;
import leaf.cosmere.surgebinding.common.registries.SurgebindingBlocks;
import leaf.cosmere.surgebinding.common.registries.SurgebindingCriteria;
import leaf.cosmere.surgebinding.common.registries.SurgebindingDimensions;
import leaf.cosmere.surgebinding.common.worldgen.oathgate.OathgateSites;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

public final class OathgateTravel
{
	public static final int LAMPS = 10;
	public static final long MARK = InvestitureUnits.fromBeu(Sphere.MARK.volume() * Gems.CUT_BEU_PER_CHIP);
	//by ideal, first to fifth
	private static final int[] MARKS_PER_ENTITY = {3, 3, 3, 2, 1};
	private static final int[] MARKS_TO_WAKE = {50, 50, 50, 35, 20};
	public static final int ROOM_REACH = 24;
	public static final int LAMP_HEIGHT = 8;
	private static final int PLATFORM_REACH = 64;
	private static final int HEADROOM = 24;
	private static final int SITE_REACH = 12;
	//crem ramps pile high by walls
	private static final int MAX_LIFT = HEADROOM;
	//shadesmar has no control room
	private static final int SHADESMAR_ROOM = 6;
	private static final double TURN_REACH = 8;

	public enum Result
	{
		SENT,
		DEAD_BLADE,
		NO_BLADE,
		NO_ROOM,
		NO_PAIR,
		NO_SHADESMAR,
		NOT_LIT,
		NOT_ENOUGH_LIGHT,
		LOCKED;

		public String key()
		{
			return "message.surgebinding.oathgate." + name().toLowerCase();
		}
	}

	//gate is false when the far end is empty
	public record Frame(ServerLevel level, BlockPos centre, Direction facing, int roomRadius, int platformRadius,
	                    List<BlockPos> lamps, boolean gate)
	{
		public int reach(boolean wholePlatform)
		{
			return wholePlatform ? platformRadius : roomRadius;
		}
	}

	//problem is null when the trip can go
	public record Plan(String target, boolean wholePlatform, @Nullable Result problem,
	                   @Nullable Frame from, @Nullable Frame to, Component destinationName,
	                   List<Entity> here, List<Entity> there, int lampsLit,
	                   long travellerLight, long perEntity, long drain, long cost)
	{
		private static Plan failed(String target, boolean wholePlatform, Result problem)
		{
			return new Plan(target, wholePlatform, problem, null, null, Component.empty(),
					List.of(), List.of(), 0, 0, 0, 0, 0);
		}

		public List<Entity> travellers()
		{
			return Stream.concat(here.stream(), there.stream()).toList();
		}

		//lamps cover the drain, travellers the extras
		public long available()
		{
			return travellerLight;
		}

		public boolean canGo()
		{
			return problem == null && available() >= cost;
		}
	}

	private OathgateTravel()
	{
	}

	public static boolean isBlade(ItemStack stack)
	{
		return stack.getItem() instanceof ShardbladeItem;
	}

	public static boolean isLivingBlade(ItemStack stack)
	{
		return stack.getItem() instanceof HonorbladeItem
				|| (stack.getItem() instanceof ShardbladeItem blade && blade.isLiving(stack));
	}

	public static Result useBlade(ServerLevel level, BlockPos keyhole, ServerPlayer player, ItemStack blade)
	{
		if (!isLivingBlade(blade))
		{
			tell(player, Result.DEAD_BLADE);
			return Result.DEAD_BLADE;
		}
		Frame frame = frame(level, keyhole, level.getBlockState(keyhole));
		if (frame == null)
		{
			tell(player, Result.NO_ROOM);
			return Result.NO_ROOM;
		}
		Optional<OathgateSites.Site> site = generatedSite(level, frame.centre());
		if (site.isEmpty())
		{
			tell(player, Result.NO_PAIR);
			return Result.NO_PAIR;
		}
		String here = OathgateSites.location(site.get());
		unlock(player, here);
		Surgebinding.packetHandler().sendTo(OpenOathgateScreenMessage.of(level, keyhole, here, ideal(player)), player);
		return Result.SENT;
	}

	public static void unlock(ServerPlayer player, String location)
	{
		if (OathgateUnlocks.get(player.server).unlock(location))
		{
			player.displayClientMessage(Component.translatable("message.surgebinding.oathgate.unlocked",
					locationName(location)), false);
		}
	}

	public static Component locationName(String location)
	{
		return Component.translatable("gui.surgebinding.oathgate.site." + location);
	}

	private static void tell(Player player, Result result)
	{
		player.displayClientMessage(Component.translatable(result.key()), true);
	}

	public static int ideal(LivingEntity living)
	{
		return SpiritwebCapability.get(living)
				.map(SurgebindingSpiritwebSubmodule::getSubmodule)
				.map(SurgebindingSpiritwebSubmodule::getIdeal)
				.orElse(1);
	}

	public static long perEntity(int ideal)
	{
		return MARK * MARKS_PER_ENTITY[Math.clamp(ideal, 1, 5) - 1];
	}

	public static long wakeCost(int ideal)
	{
		return MARK * MARKS_TO_WAKE[Math.clamp(ideal, 1, 5) - 1];
	}

	public static Result activate(ServerPlayer player, BlockPos keyhole, String target, boolean wholePlatform)
	{
		ServerLevel level = player.serverLevel();
		if (!(level.getBlockState(keyhole).getBlock() instanceof OathgateKeyholeBlock)
				|| player.distanceToSqr(Vec3.atCenterOf(keyhole)) > TURN_REACH * TURN_REACH)
		{
			tell(player, Result.NO_BLADE);
			return Result.NO_BLADE;
		}
		Result blade = bladeProblem(player);
		if (blade != null)
		{
			tell(player, blade);
			return blade;
		}
		Result result = activate(plan(level, keyhole, target, wholePlatform, ideal(player)));
		if (result != Result.SENT)
		{
			tell(player, result);
		}
		return result;
	}

	@Nullable
	public static Result bladeProblem(Player player)
	{
		ItemStack main = player.getItemInHand(InteractionHand.MAIN_HAND);
		ItemStack off = player.getItemInHand(InteractionHand.OFF_HAND);
		if (isLivingBlade(main) || isLivingBlade(off))
		{
			return null;
		}
		return isBlade(main) || isBlade(off) ? Result.DEAD_BLADE : Result.NO_BLADE;
	}

	public static Plan plan(ServerLevel level, BlockPos keyhole, String target, boolean wholePlatform, int ideal)
	{
		return plan(level, keyhole, target, wholePlatform, ideal, false);
	}

	//preview skips loading the far end
	public static Plan plan(ServerLevel level, BlockPos keyhole, String target, boolean wholePlatform, int ideal,
	                        boolean preview)
	{
		Frame from = frame(level, keyhole, level.getBlockState(keyhole));
		if (from == null)
		{
			return Plan.failed(target, wholePlatform, Result.NO_ROOM);
		}
		Optional<OathgateSites.Site> site = generatedSite(level, from.centre());
		if (site.isEmpty())
		{
			return Plan.failed(target, wholePlatform, Result.NO_PAIR);
		}
		ServerLevel destLevel;
		BlockPos destSpot;
		Component name;
		if (target.equals(OathgateSites.location(site.get())))
		{
			destLevel = otherRealm(level);
			if (destLevel == null)
			{
				return Plan.failed(target, false, Result.NO_SHADESMAR);
			}
			//shadesmar takes the control room only
			wholePlatform = false;
			destSpot = new BlockPos(site.get().x(), 0, site.get().z());
			name = Component.translatable(isShadesmar(destLevel)
			                              ? "gui.surgebinding.oathgate.shadesmar"
			                              : "gui.surgebinding.oathgate.physical");
		}
		else
		{
			if (!OathgateUnlocks.get(level.getServer()).isUnlocked(target))
			{
				return Plan.failed(target, wholePlatform, Result.LOCKED);
			}
			Optional<OathgateSites.Site> dest = OathgateSites.destination(site.get(), target);
			if (dest.isEmpty())
			{
				return Plan.failed(target, wholePlatform, Result.NO_PAIR);
			}
			destLevel = level;
			destSpot = new BlockPos(dest.get().x(), 0, dest.get().z());
			name = locationName(target);
		}
		Frame to = preview ? null : destination(destLevel, destSpot);
		List<Entity> here = gather(from, from.reach(wholePlatform));
		List<Entity> there = to != null && to.gate() ? gather(to, to.reach(wholePlatform)) : List.of();
		int lit = 0;
		for (OathgateLampBlockEntity lamp : lamps(level, from.lamps()))
		{
			lit += lamp.lit() ? 1 : 0;
		}
		long carried = 0;
		List<Entity> travellers = Stream.concat(here.stream(), there.stream()).toList();
		for (SurgebindingSpiritwebSubmodule holder : holders(travellers))
		{
			carried += holder.getStormlight();
		}
		long perEntity = perEntity(ideal);
		int living = (int) travellers.stream().filter(e -> e instanceof LivingEntity).count();
		boolean lamps = !from.lamps().isEmpty();
		//lit lamps carry the first traveller
		long cost = perEntity * Math.max(0, living - (lamps ? 1 : 0));
		long drain = lamps ? wakeCost(ideal) : 0;
		Result problem = lamps && lit < from.lamps().size() ? Result.NOT_LIT : null;
		return new Plan(target, wholePlatform, problem, from, to, name, here, there, lit, carried,
				perEntity, drain, cost);
	}

	public static Component gateName(ServerLevel level, BlockPos keyhole)
	{
		return generatedSite(level, keyhole)
				.map(OathgateTravel::siteName)
				.orElse(Component.translatable("gui.surgebinding.oathgate.hand_built"));
	}

	private static Component siteName(OathgateSites.Site site)
	{
		if (OathgateSites.isUrithiru(site))
		{
			String city = site.name().substring("urithiru_".length());
			return Component.translatable("gui.surgebinding.oathgate.urithiru_platform",
					Component.translatable("gui.surgebinding.oathgate.site." + city));
		}
		return Component.translatable("gui.surgebinding.oathgate.site." + site.name());
	}

	public static Result activate(Plan plan)
	{
		if (plan.problem() != null)
		{
			return plan.problem();
		}
		Frame from = plan.from();
		Frame to = plan.to();
		if (!pay(from.level(), from.lamps(), plan.travellers(), plan.drain(), plan.cost()))
		{
			return Result.NOT_ENOUGH_LIGHT;
		}
		move(plan.here(), from, to);
		move(plan.there(), to, from);
		flare(from);
		flare(to);
		return Result.SENT;
	}

	private static void flare(Frame frame)
	{
		ServerLevel level = frame.level();
		Vec3 c = Vec3.atBottomCenterOf(frame.centre().above());
		level.playSound(null, frame.centre(), SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 2f, 0.6f);
		level.sendParticles(ParticleTypes.END_ROD, c.x, c.y + 1, c.z, 120,
				frame.roomRadius() * 0.6, 2, frame.roomRadius() * 0.6, 0.05);
	}

	@Nullable
	private static ServerLevel otherRealm(ServerLevel level)
	{
		var server = level.getServer();
		if (level.dimension() == SurgebindingDimensions.ROSHAR_DIM_KEY)
		{
			return server.getLevel(SurgebindingDimensions.SHADESMAR_DIM_KEY);
		}
		if (level.dimension() == SurgebindingDimensions.SHADESMAR_DIM_KEY)
		{
			return server.getLevel(SurgebindingDimensions.ROSHAR_DIM_KEY);
		}
		return null;
	}

	private static Optional<OathgateSites.Site> generatedSite(ServerLevel level, BlockPos centre)
	{
		boolean realm = level.dimension() == SurgebindingDimensions.ROSHAR_DIM_KEY
				|| level.dimension() == SurgebindingDimensions.SHADESMAR_DIM_KEY;
		return realm ? OathgateSites.near(centre.getX(), centre.getZ(), SITE_REACH) : Optional.empty();
	}

	private static boolean isShadesmar(ServerLevel level)
	{
		return level.dimension() == SurgebindingDimensions.SHADESMAR_DIM_KEY;
	}

	@Nullable
	public static Frame frame(ServerLevel level, BlockPos keyhole, BlockState state)
	{
		if (!state.hasProperty(OathgateKeyholeBlock.FACING))
		{
			return null;
		}
		Direction facing = state.getValue(OathgateKeyholeBlock.FACING);
		if (isShadesmar(level))
		{
			//keyhole at the platform's rim
			BlockPos centre = generatedSite(level, keyhole)
					.map(s -> new BlockPos(s.x(), keyhole.getY() - 1, s.z()))
					.orElse(keyhole.relative(facing, SHADESMAR_ROOM - 1).below());
			int platform = platformRadius(level, centre, SHADESMAR_ROOM);
			return new Frame(level, centre, facing, Math.max(SHADESMAR_ROOM, platform), platform, List.of(), true);
		}
		List<BlockPos> lamps = new ArrayList<>();
		for (BlockPos p : BlockPos.betweenClosed(keyhole.offset(-ROOM_REACH, -LAMP_HEIGHT, -ROOM_REACH),
				keyhole.offset(ROOM_REACH, LAMP_HEIGHT, ROOM_REACH)))
		{
			if (level.getBlockState(p).is(SurgebindingBlocks.OATHGATE_LAMP.getBlock()))
			{
				lamps.add(p.immutable());
			}
		}
		if (lamps.size() < LAMPS)
		{
			return null;
		}
		double sx = 0;
		double sz = 0;
		for (BlockPos p : lamps)
		{
			sx += p.getX();
			sz += p.getZ();
		}
		int cx = (int) Math.round(sx / lamps.size());
		int cz = (int) Math.round(sz / lamps.size());
		int floor = keyhole.getY() - 1;
		while (floor > keyhole.getY() - ROOM_REACH && !level.getBlockState(new BlockPos(cx, floor, cz)).isSolid())
		{
			floor--;
		}
		BlockPos centre = new BlockPos(cx, floor, cz);
		int room = 0;
		for (BlockPos p : lamps)
		{
			room = Math.max(room, (int) Math.ceil(Math.hypot(p.getX() - cx, p.getZ() - cz)));
		}
		return new Frame(level, centre, facing, room, platformRadius(level, centre, room), lamps, true);
	}

	private static int platformRadius(ServerLevel level, BlockPos centre, int atLeast)
	{
		int[] reach = new int[16];
		for (int i = 0; i < reach.length; i++)
		{
			double a = i * Math.PI * 2 / reach.length;
			int r = 1;
			while (r < PLATFORM_REACH)
			{
				BlockPos p = BlockPos.containing(centre.getX() + 0.5 + Math.cos(a) * r, centre.getY(),
						centre.getZ() + 0.5 + Math.sin(a) * r);
				if (!level.getBlockState(p).isSolid())
				{
					break;
				}
				r++;
			}
			reach[i] = r;
		}
		Arrays.sort(reach);
		return Math.max(atLeast, reach[reach.length / 2]);
	}

	public static Frame destination(ServerLevel level, BlockPos spot)
	{
		int reach = ROOM_REACH;
		BlockPos keyhole = null;
		double best = Double.MAX_VALUE;
		for (int cx = SectionPos.blockToSectionCoord(spot.getX() - reach);
		     cx <= SectionPos.blockToSectionCoord(spot.getX() + reach); cx++)
		{
			for (int cz = SectionPos.blockToSectionCoord(spot.getZ() - reach);
			     cz <= SectionPos.blockToSectionCoord(spot.getZ() + reach); cz++)
			{
				LevelChunk chunk = level.getChunk(cx, cz);
				BlockPos found = findKeyhole(level, chunk, spot);
				if (found != null)
				{
					double d = Math.hypot(found.getX() - spot.getX(), found.getZ() - spot.getZ());
					if (d < best)
					{
						best = d;
						keyhole = found;
					}
				}
			}
		}
		if (keyhole != null)
		{
			Frame frame = frame(level, keyhole, level.getBlockState(keyhole));
			if (frame != null)
			{
				return frame;
			}
			Direction facing = level.getBlockState(keyhole).getValue(OathgateKeyholeBlock.FACING);
			return new Frame(level, new BlockPos(spot.getX(), keyhole.getY() - 1, spot.getZ()), facing,
					SHADESMAR_ROOM, SHADESMAR_ROOM, List.of(), false);
		}
		int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, spot.getX(), spot.getZ());
		return new Frame(level, new BlockPos(spot.getX(), top - 1, spot.getZ()), Direction.SOUTH,
				SHADESMAR_ROOM, SHADESMAR_ROOM, List.of(), false);
	}

	@Nullable
	private static BlockPos findKeyhole(ServerLevel level, LevelChunk chunk, BlockPos near)
	{
		var keyhole = SurgebindingBlocks.OATHGATE_KEYHOLE.getBlock();
		LevelChunkSection[] sections = chunk.getSections();
		ChunkPos pos = chunk.getPos();
		BlockPos best = null;
		double bestDist = Double.MAX_VALUE;
		for (int i = 0; i < sections.length; i++)
		{
			LevelChunkSection section = sections[i];
			if (section.hasOnlyAir() || !section.maybeHas(s -> s.is(keyhole)))
			{
				continue;
			}
			int baseY = level.getSectionYFromSectionIndex(i) << 4;
			for (int x = 0; x < 16; x++)
			{
				for (int y = 0; y < 16; y++)
				{
					for (int z = 0; z < 16; z++)
					{
						if (section.getBlockState(x, y, z).is(keyhole))
						{
							BlockPos p = new BlockPos(pos.getMinBlockX() + x, baseY + y, pos.getMinBlockZ() + z);
							double d = Math.hypot(p.getX() - near.getX(), p.getZ() - near.getZ());
							if (d < bestDist)
							{
								bestDist = d;
								best = p;
							}
						}
					}
				}
			}
		}
		return best;
	}

	public static List<Entity> gather(Frame from, int radius)
	{
		BlockPos c = from.centre();
		AABB box = new AABB(c.getX() - radius, c.getY() + 0.5, c.getZ() - radius,
				c.getX() + radius + 1, c.getY() + 1 + HEADROOM, c.getZ() + radius + 1);
		List<Entity> out = new ArrayList<>();
		for (Entity e : from.level().getEntities((Entity) null, box, e -> !e.isPassenger() && e.isAlive()))
		{
			double dx = e.getX() - (c.getX() + 0.5);
			double dz = e.getZ() - (c.getZ() + 0.5);
			if (dx * dx + dz * dz <= (radius + 0.5) * (radius + 0.5))
			{
				out.add(e);
			}
		}
		return out;
	}

	private static List<OathgateLampBlockEntity> lamps(ServerLevel level, List<BlockPos> lamps)
	{
		List<OathgateLampBlockEntity> out = new ArrayList<>();
		for (BlockPos p : lamps)
		{
			if (level.getBlockEntity(p) instanceof OathgateLampBlockEntity lamp)
			{
				out.add(lamp);
			}
		}
		return out;
	}

	private static List<SurgebindingSpiritwebSubmodule> holders(List<Entity> travellers)
	{
		List<SurgebindingSpiritwebSubmodule> out = new ArrayList<>();
		for (Entity e : travellers)
		{
			if (e instanceof LivingEntity living)
			{
				SpiritwebCapability.get(living)
						.map(SurgebindingSpiritwebSubmodule::getSubmodule)
						.ifPresent(out::add);
			}
		}
		return out;
	}

	//lit lamps give what they have
	public static boolean pay(ServerLevel level, List<BlockPos> lamps, List<Entity> travellers, long drain,
	                          long cost)
	{
		List<OathgateLampBlockEntity> gems = lamps(level, lamps);
		List<SurgebindingSpiritwebSubmodule> holders = holders(travellers);
		long share = gems.isEmpty() ? 0 : drain / gems.size();
		long carried = 0;
		for (SurgebindingSpiritwebSubmodule holder : holders)
		{
			carried += holder.getStormlight();
		}
		if (carried < cost || gems.stream().anyMatch(g -> !g.lit()))
		{
			return false;
		}
		for (OathgateLampBlockEntity lamp : gems)
		{
			lamp.extract(share, false);
		}
		long left = cost;
		for (SurgebindingSpiritwebSubmodule holder : holders)
		{
			if (left <= 0)
			{
				break;
			}
			long take = Math.min(left, holder.getStormlight());
			holder.adjustStormlight(-take, true);
			left -= take;
		}
		for (Entity e : travellers)
		{
			if (e instanceof LivingEntity living)
			{
				SpiritwebCapability.get(living).ifPresent(sw -> sw.syncToClients(null));
			}
		}
		return true;
	}

	public static void move(List<Entity> travellers, Frame from, Frame to)
	{
		int turns = 0;
		Direction d = from.facing();
		while (d != to.facing() && turns < 4)
		{
			d = d.getClockWise();
			turns++;
		}
		Vec3 a = Vec3.atBottomCenterOf(from.centre().above());
		Vec3 b = Vec3.atBottomCenterOf(to.centre().above());
		double limit = Math.max(1, (from.level() != to.level() ? to.roomRadius() : to.platformRadius()) - 1);
		for (Entity e : travellers)
		{
			double dx = e.getX() - a.x;
			double dz = e.getZ() - a.z;
			for (int i = 0; i < turns; i++)
			{
				double t = dx;
				dx = -dz;
				dz = t;
			}
			double out = Math.hypot(dx, dz);
			if (out > limit)
			{
				dx *= limit / out;
				dz *= limit / out;
			}
			float yaw = e.getYRot() + 90f * turns;
			double x = b.x + dx;
			double z = b.z + dz;
			double y = clearAbove(to.level(), e, x, b.y + (e.getY() - a.y), z);
			e.teleportTo(to.level(), x, y, z, Set.of(), yaw, e.getXRot());
			e.setDeltaMovement(Vec3.ZERO);
			e.resetFallDistance();
			if (e instanceof ServerPlayer player)
			{
				SurgebindingCriteria.OATHGATE_TRAVEL.get().trigger(player, from.level() != to.level());
			}
		}
	}

	private static double clearAbove(ServerLevel level, Entity e, double x, double y, double z)
	{
		for (int lift = 0; lift <= MAX_LIFT; lift++)
		{
			AABB box = e.getDimensions(e.getPose()).makeBoundingBox(x, y + lift, z);
			if (level.noBlockCollision(e, box))
			{
				return y + lift;
			}
		}
		return y;
	}
}
