package leaf.cosmere.surgebinding.common.entity.bridge;

import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.config.SurgebindingConfigs;
import leaf.cosmere.surgebinding.common.registries.SurgebindingItems;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.entity.PartEntity;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public class BridgeEntity extends Entity
{
	public static final int MAX_CARRIERS = 3;
	public static final float LENGTH = 14f;
	public static final float WIDTH = 3f;
	public static final float DECK_HEIGHT = 0.5f;
	public static final double PUSH_STEP = 0.5;

	//deck bottom just under head height
	public static final double CARRY_HEIGHT = 1.75;

	//carrier ground up or down from the leader
	private static final double CREW_STEP = 1.5;

	//full crew runs at sprint speed
	public static final double RUN_SPEED = 0.26;
	private static final double BACKWARD = 0.5;
	private static final float TURN_PER_TICK = 4f;

	//outer carrier's pace when turning
	private static final double TURN_WALK = 0.15;
	private static final double SPEED_UP = 0.3;

	//one box can't turn with the deck
	private static final int ROWS = 8;
	private static final int COLUMNS = 2;
	private static final float SEGMENT_SIZE = WIDTH / COLUMNS;

	//handle spots, x across and z along
	private static final double HANDLE_SIDE = 34 / 16.0;
	private static final List<List<Vec3>> HANDLE_LAYOUTS = List.of(
			List.of(Vec3.ZERO),
			List.of(handle(-1, 5.5), handle(1, -5.5)),
			List.of(handle(-1, 5.5), handle(1, 1), handle(-1, -5.5))
	);
	private static final float BREAK_DAMAGE = 40f;

	//far ledge height limit either way
	public static final double MAX_RISE = 3;

	//exact climb per block, pitch is too coarse
	private static final EntityDataAccessor<Float> RISE =
			SynchedEntityData.defineId(BridgeEntity.class, EntityDataSerializers.FLOAT);

	//players step up onto a floating end
	private static final AttributeModifier STEP_BOOST = new AttributeModifier(
			Surgebinding.rl("bridge_step"), 0.35, AttributeModifier.Operation.ADD_VALUE);

	//floating end stays under the boosted step
	private static final double MAX_END_GAP = 0.45;
	private static final double STEP_REACH = 1.5;

	private final BridgeSegment[] segments;
	private final Set<UUID> boosted = new HashSet<>();

	private float damage;
	private double turning;
	private int lerpSteps;
	private double lerpX;
	private double lerpY;
	private double lerpZ;
	private float lerpYRot;
	private float lerpXRot;

	//where the deck was last tick
	private Vec3 lastTickPos;
	private float lastTickYRot;
	private double lastTickLift;
	private double lastTickRise;

	//carried deck on its carriers' shoulders
	private double carriedLift = CARRY_HEIGHT;
	private double carriedRise;

	public BridgeEntity(EntityType<? extends BridgeEntity> type, Level level)
	{
		super(type, level);
		segments = new BridgeSegment[ROWS * COLUMNS];
		for (int i = 0; i < segments.length; i++)
		{
			segments[i] = new BridgeSegment(this, SEGMENT_SIZE, DECK_HEIGHT);
		}
		//part ids follow the bridge id
		setId(ENTITY_COUNTER.getAndAdd(segments.length + 1) + 1);
		blocksBuilding = true;
	}

	@Override
	public void setId(int id)
	{
		super.setId(id);
		if (segments == null)
		{
			return;
		}
		for (int i = 0; i < segments.length; i++)
		{
			segments[i].setId(id + i + 1);
		}
	}

	@Override
	public void setPos(double x, double y, double z)
	{
		super.setPos(x, y, z);
		if (segments != null)
		{
			placeSegments();
		}
	}

	@Override
	public void setYRot(float yRot)
	{
		super.setYRot(yRot);
		if (segments != null)
		{
			placeSegments();
		}
	}

	@Override
	public void setXRot(float xRot)
	{
		super.setXRot(xRot);
		if (segments != null)
		{
			placeSegments();
		}
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder)
	{
		builder.define(RISE, 0f);
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> key)
	{
		super.onSyncedDataUpdated(key);
		if (segments != null && key == RISE)
		{
			placeSegments();
		}
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag tag)
	{
		setRise(tag.getFloat("Rise"));
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag)
	{
		tag.putFloat("Rise", (float) rise());
	}

	private void setRise(float rise)
	{
		setXRot(pitchFor(rise));
		entityData.set(RISE, rise);
		placeSegments();
	}

	@Override
	public boolean isMultipartEntity()
	{
		return true;
	}

	@Override
	public PartEntity<?>[] getParts()
	{
		return segments;
	}

	public BridgeSegment[] getSegments()
	{
		return segments;
	}

	//along the deck
	public Vec3 axis()
	{
		float yaw = getYRot() * Mth.DEG_TO_RAD;
		return new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
	}

	//deck height above the carriers' feet
	public double deckLift()
	{
		return isCarried() ? carriedLift : 0;
	}

	public boolean isCarried()
	{
		return isVehicle();
	}

	public boolean isCarriedBy(Player player)
	{
		return hasPassenger(player);
	}

	public static BridgeEntity carriedBy(Player player)
	{
		return player.getVehicle() instanceof BridgeEntity bridge ? bridge : null;
	}

	@Override
	public void tick()
	{
		super.tick();
		boolean client = level().isClientSide;
		//fake players have no client to steer from
		if (getControllingPassenger() instanceof Player driver
				&& (isControlledByLocalInstance() || driver.isFakePlayer()))
		{
			drive(driver);
		}
		else if (client)
		{
			tickLerp();
		}
		else if (!isCarried())
		{
			settle();
		}
		if (!client && damage > 0)
		{
			damage = Math.max(0, damage - 1);
		}
		fitDeckToCrew();
		placeSegments();
		carryStanders();
		if (!client)
		{
			boostSteps();
		}
	}

	//line through the end carriers' shoulders
	private void fitDeckToCrew()
	{
		List<Entity> crew = getPassengers();
		if (crew.isEmpty())
		{
			carriedLift = CARRY_HEIGHT;
			carriedRise = 0;
			return;
		}
		List<Vec3> layout = HANDLE_LAYOUTS.get(Math.min(crew.size(), MAX_CARRIERS) - 1);
		Vec3 front = layout.get(0);
		Vec3 back = layout.get(0);
		for (Vec3 handle : layout)
		{
			front = handle.z > front.z ? handle : front;
			back = handle.z < back.z ? handle : back;
		}
		double frontGround = groundUnder(position().add(toWorld(front))) - getY();
		double backGround = groundUnder(position().add(toWorld(back))) - getY();
		double span = front.z - back.z;
		carriedRise = span > 0 ? (frontGround - backGround) / span : 0;
		carriedLift = CARRY_HEIGHT + frontGround - front.z * carriedRise;
	}

	//whoever stands on the deck moves with it
	private void carryStanders()
	{
		Vec3 was = lastTickPos;
		float turned = Mth.wrapDegrees(getYRot() - lastTickYRot);
		double wasLift = lastTickLift;
		double wasRise = lastTickRise;
		lastTickPos = position();
		lastTickYRot = getYRot();
		lastTickLift = deckLift();
		lastTickRise = rise();
		if (was == null)
		{
			return;
		}
		Vec3 moved = position().subtract(was);
		boolean still = moved.lengthSqr() < 1e-12 && turned == 0
				&& wasLift == deckLift() && wasRise == rise();
		if (still)
		{
			return;
		}
		//a teleport, not a stride
		if (moved.lengthSqr() > 16)
		{
			return;
		}
		double reach = LENGTH / 2 + 1;
		double wasTop = was.y + wasLift + DECK_HEIGHT;
		double slope = Math.abs(wasRise) * reach + 0.3;
		AABB around = new AABB(was.x - reach, wasTop - slope, was.z - reach,
				was.x + reach, wasTop + slope, was.z + reach);
		Vec3 along = Vec3.directionFromRotation(0, lastTickYRot - turned);
		double turn = Math.toRadians(turned);
		for (Entity rider : level().getEntities(this, around, this::movesHere))
		{
			Vec3 offset = rider.position().subtract(was);
			double forward = offset.x * along.x + offset.z * along.z;
			double side = offset.x * -along.z + offset.z * along.x;
			double edge = rider.getBbWidth() / 2;
			boolean over = Math.abs(forward) <= LENGTH / 2 + edge && Math.abs(side) <= WIDTH / 2 + edge;
			double top = wasTop + Mth.clamp(forward, -LENGTH / 2, LENGTH / 2) * wasRise;
			if (!over || Math.abs(rider.getY() - top) > 0.15)
			{
				continue;
			}
			//move drops tiny steps
			Vec3 swung = offset.yRot((float) -turn);
			Vec3 to = was.add(moved).add(swung);
			double newTop = deckTopAt(to.x, to.z, edge);
			rider.setPos(to.x, Double.isNaN(newTop) ? rider.getY() + moved.y : newTop, to.z);
			rider.setYRot(rider.getYRot() + turned);
			rider.yRotO += turned;
			rider.setYHeadRot(rider.getYHeadRot() + turned);
		}
	}

	//clients move their own player, the server the rest
	private boolean movesHere(Entity entity)
	{
		if (entity instanceof BridgeSegment || entity.isPassenger() || entity.noPhysics)
		{
			return false;
		}
		if (entity instanceof Player player)
		{
			return level().isClientSide ? player.isLocalPlayer() : player.isFakePlayer();
		}
		return !level().isClientSide;
	}

	//players step onto a resting deck
	private void boostSteps()
	{
		Set<UUID> near = new HashSet<>();
		if (!isCarried())
		{
			AABB deck = segments[0].getBoundingBox();
			for (BridgeSegment segment : segments)
			{
				deck = deck.minmax(segment.getBoundingBox());
			}
			for (Player player : level().getEntitiesOfClass(Player.class, deck.inflate(STEP_REACH, 2, STEP_REACH)))
			{
				AttributeInstance step = player.getAttribute(Attributes.STEP_HEIGHT);
				if (step != null && !player.isPassenger())
				{
					step.addOrUpdateTransientModifier(STEP_BOOST);
					near.add(player.getUUID());
				}
			}
		}
		for (UUID id : boosted)
		{
			if (!near.contains(id))
			{
				unboost(id);
			}
		}
		boosted.clear();
		boosted.addAll(near);
	}

	private void unboost(UUID id)
	{
		Player player = level().getServer() == null
				? level().getPlayerByUUID(id)
				: level().getServer().getPlayerList().getPlayer(id);
		if (player == null)
		{
			player = level().getPlayerByUUID(id);
		}
		AttributeInstance step = player == null ? null : player.getAttribute(Attributes.STEP_HEIGHT);
		if (step != null)
		{
			step.removeModifier(STEP_BOOST.id());
		}
	}

	@Override
	public void onRemovedFromLevel()
	{
		super.onRemovedFromLevel();
		if (!level().isClientSide)
		{
			boosted.forEach(this::unboost);
			boosted.clear();
		}
	}

	//steered like a boat
	private void drive(Player driver)
	{
		turning = Mth.lerp(SPEED_UP, turning, -driver.xxa * turnLimit());
		setYRot(getYRot() + (float) turning);

		double forward = driver.zza > 0 ? driver.zza : driver.zza * BACKWARD;
		Vec3 wanted = axis().scale(forward * crewSpeed());
		Vec3 moving = getDeltaMovement();
		double fall = onGround() ? 0 : moving.y - 0.08;
		setDeltaMovement(
				Mth.lerp(SPEED_UP, moving.x, wanted.x),
				fall,
				Mth.lerp(SPEED_UP, moving.z, wanted.z));
		move(MoverType.SELF, getDeltaMovement());
	}

	//degrees a tick, slower with a crew
	public float turnLimit()
	{
		List<Entity> crew = getPassengers();
		if (crew.isEmpty())
		{
			return TURN_PER_TICK;
		}
		double farthest = 0;
		for (Vec3 handle : HANDLE_LAYOUTS.get(Math.min(crew.size(), MAX_CARRIERS) - 1))
		{
			farthest = Math.max(farthest, handle.horizontalDistance());
		}
		if (farthest < 1)
		{
			return TURN_PER_TICK;
		}
		float walked = (float) Math.toDegrees(TURN_WALK / farthest);
		return Math.min(TURN_PER_TICK, walked);
	}

	//too few hands slows the crew
	public double crewSpeed()
	{
		boolean enough = getPassengers().size() >= SurgebindingConfigs.SERVER.BRIDGE_CARRIERS_FOR_FULL_SPEED.get();
		return RUN_SPEED * (enough ? 1 : SurgebindingConfigs.SERVER.BRIDGE_UNDERMANNED_SPEED.get());
	}

	@Override
	public float maxUpStep()
	{
		return 1f;
	}

	@Override
	public LivingEntity getControllingPassenger()
	{
		return getFirstPassenger() instanceof Player player ? player : null;
	}

	@Override
	protected boolean canAddPassenger(Entity passenger)
	{
		return passenger instanceof Player && getPassengers().size() < MAX_CARRIERS;
	}

	@Override
	public boolean shouldRiderSit()
	{
		return false;
	}

	@Override
	protected void addPassenger(Entity passenger)
	{
		boolean wasCarried = isCarried();
		super.addPassenger(passenger);
		if (!wasCarried)
		{
			refreshDimensions();
			setDeltaMovement(Vec3.ZERO);
			turning = 0;
			setRise(0);
		}
	}

	@Override
	protected void removePassenger(Entity passenger)
	{
		boolean drove = level().isClientSide && isControlledByLocalInstance();
		super.removePassenger(passenger);
		//a driver's client ignored the server's delta base
		if (drove && !isControlledByLocalInstance())
		{
			syncPacketPositionCodec(getX(), getY(), getZ());
		}
		if (!isCarried())
		{
			refreshDimensions();
			setDeltaMovement(Vec3.ZERO);
			setOnGround(false);
		}
	}

	//tall while held overhead
	@Override
	public EntityDimensions getDimensions(Pose pose)
	{
		float height = isCarried() ? (float) CARRY_HEIGHT + DECK_HEIGHT : DECK_HEIGHT;
		return EntityDimensions.fixed(WIDTH, height);
	}

	//each carrier stands at their handle
	@Override
	protected void positionRider(Entity passenger, MoveFunction callback)
	{
		Vec3 spot = handleFor(passenger);
		if (spot == null)
		{
			return;
		}
		callback.accept(passenger, spot.x, spot.y, spot.z);
		clampRotation(passenger);
		if (passenger instanceof LivingEntity carrier)
		{
			float moved = (float) new Vec3(getX() - xo, 0, getZ() - zo).length();
			carrier.walkAnimation.update(Math.min(moved * 4f, 1f), 0.4f);
		}
	}

	@Override
	public void onPassengerTurned(Entity passenger)
	{
		clampRotation(passenger);
	}

	//carriers look no further than a shoulder
	private void clampRotation(Entity passenger)
	{
		passenger.setYBodyRot(getYRot());
		float turned = Mth.wrapDegrees(passenger.getYRot() - getYRot());
		float clamped = Mth.clamp(turned, -105f, 105f);
		passenger.yRotO += clamped - turned;
		passenger.setYRot(passenger.getYRot() + clamped - turned);
		passenger.setYHeadRot(passenger.getYRot());
	}

	//deck top at x z, NaN off the deck
	public double deckTopAt(double x, double z)
	{
		return deckTopAt(x, z, 0);
	}

	//margin for a body overhanging an end
	public double deckTopAt(double x, double z, double margin)
	{
		Vec3 along = axis();
		double dx = x - getX();
		double dz = z - getZ();
		double forward = dx * along.x + dz * along.z;
		double side = dx * -along.z + dz * along.x;
		double reach = rowForward(ROWS - 1) + SEGMENT_SIZE / 2;
		if (Math.abs(forward) > reach + margin || Math.abs(side) > WIDTH / 2 + margin)
		{
			return Double.NaN;
		}
		forward = Mth.clamp(forward, -reach, reach);
		return getY() + deckLift() + DECK_HEIGHT + forward * rise();
	}

	//where this carrier stands
	public Vec3 handleFor(Entity passenger)
	{
		List<Entity> crew = getPassengers();
		int index = crew.indexOf(passenger);
		if (index < 0)
		{
			return null;
		}
		Vec3 local = HANDLE_LAYOUTS.get(crew.size() - 1).get(index);
		Vec3 spot = position().add(toWorld(local));
		return new Vec3(spot.x, groundUnder(spot), spot.z);
	}

	//carriers walk their own ground
	private double groundUnder(Vec3 spot)
	{
		double highest = getY() + CREW_STEP;
		AABB column = new AABB(spot.x - 0.3, getY() - CREW_STEP, spot.z - 0.3,
				spot.x + 0.3, highest, spot.z + 0.3);
		double ground = Double.NEGATIVE_INFINITY;
		for (VoxelShape shape : level().getBlockCollisions(null, column))
		{
			ground = Math.max(ground, Math.min(shape.max(Direction.Axis.Y), highest));
		}
		return ground == Double.NEGATIVE_INFINITY ? getY() : ground;
	}

	//ground under every handle, the new one too
	public boolean groundForCrew()
	{
		List<Vec3> layout = HANDLE_LAYOUTS.get(Math.min(getPassengers().size(), MAX_CARRIERS - 1));
		for (Vec3 handle : layout)
		{
			Vec3 spot = position().add(toWorld(handle));
			AABB below = new AABB(spot.x - 0.3, getY() - 1.5, spot.z - 0.3, spot.x + 0.3, getY() + 0.5, spot.z + 0.3);
			if (!level().getBlockCollisions(null, below).iterator().hasNext())
			{
				return false;
			}
		}
		return true;
	}

	//on top if they were under the deck
	@Override
	public Vec3 getDismountLocationForPassenger(LivingEntity passenger)
	{
		Vec3 at = passenger.position();
		Vec3 offset = at.subtract(position());
		Vec3 along = axis();
		double forward = offset.x * along.x + offset.z * along.z;
		double side = offset.x * -along.z + offset.z * along.x;
		boolean underDeck = Math.abs(forward) < LENGTH / 2
				&& Math.abs(side) < WIDTH / 2 + passenger.getBbWidth() / 2;
		return underDeck ? new Vec3(at.x, getY() + DECK_HEIGHT, at.z) : at;
	}

	private Vec3 toWorld(Vec3 local)
	{
		Vec3 along = axis();
		return new Vec3(
				-along.z * local.x + along.x * local.z,
				0,
				along.x * local.x + along.z * local.z);
	}

	private static Vec3 handle(int side, double along)
	{
		return new Vec3(side * HANDLE_SIDE, 0, along);
	}

	public boolean standingOn(Entity entity)
	{
		AABB feet = entity.getBoundingBox();
		AABB under = new AABB(feet.minX, feet.minY - 0.1, feet.minZ, feet.maxX, feet.minY + 0.1, feet.maxZ);
		for (BridgeSegment segment : segments)
		{
			AABB box = segment.getBoundingBox();
			if (box.intersects(under) && Math.abs(feet.minY - box.maxY) < 0.1)
			{
				return true;
			}
		}
		return false;
	}

	private boolean overDeck(AABB box)
	{
		for (BridgeSegment segment : segments)
		{
			if (segment.getBoundingBox().intersects(box))
			{
				return true;
			}
		}
		return false;
	}

	//slides the way the player looks
	public boolean push(Player player)
	{
		return slide(player, 1);
	}

	//slides back towards the player
	public boolean pull(Player player)
	{
		return slide(player, -1);
	}

	private boolean slide(Player player, int away)
	{
		if (isCarried() || standingOn(player))
		{
			return false;
		}
		Vec3 axis = axis();
		Vec3 look = player.getLookAngle();
		double sign = axis.x * look.x + axis.z * look.z < 0 ? -away : away;
		Vec3 step = axis.scale(sign * PUSH_STEP);
		double x = getX() + step.x;
		double z = getZ() + step.z;

		Rest rest = findRest(x, z);
		if (rest == null)
		{
			return false;
		}
		setRise(rest.rise());
		setPos(x, rest.y(), z);
		return true;
	}

	//tilts to reach nearby ledges
	private void settle()
	{
		if (onGround() && tickCount % 10 != 0)
		{
			return;
		}
		Rest rest = findRest(getX(), getZ());
		if (rest != null && rest.supported())
		{
			setRise(rest.rise());
			setPos(getX(), rest.y(), getZ());
			setOnGround(true);
			setDeltaMovement(Vec3.ZERO);
			return;
		}
		if (resting())
		{
			setOnGround(true);
			setDeltaMovement(Vec3.ZERO);
			return;
		}

		//falls level with nothing under it
		setRise(0);
		setOnGround(false);
		double fall = Math.max(getDeltaMovement().y - 0.08, -2);
		double allowed = fall;
		for (BridgeSegment segment : segments)
		{
			AABB box = segment.getBoundingBox();
			Iterable<VoxelShape> shapes = level().getBlockCollisions(null, box.expandTowards(0, fall, 0));
			allowed = Math.max(allowed, Shapes.collide(Direction.Axis.Y, box, shapes, fall));
		}
		setPos(getX(), getY() + allowed, getZ());
		setDeltaMovement(0, allowed == fall ? fall : 0, 0);
	}

	//where the deck lies at x z, null if blocked
	private Rest findRest(double x, double z)
	{
		double[] ground = new double[ROWS];
		int front = -1;
		for (int row = 0; row < ROWS; row++)
		{
			ground[row] = landing(x, z, row, rowHeight(row));
			if (Double.isNaN(ground[row]))
			{
				return null;
			}
			if (ground[row] != Double.NEGATIVE_INFINITY)
			{
				front = row;
			}
		}
		if (front < 0)
		{
			Rest hanging = new Rest(getY(), (float) rise(), false);
			return fits(x, z, hanging) ? hanging : null;
		}

		//lowest line clearing every row, steppable ends first
		Rest rest = null;
		boolean restSteppable = false;
		for (int back = 0; back <= front; back++)
		{
			for (int ahead = back; ahead <= front; ahead++)
			{
				if (ground[back] == Double.NEGATIVE_INFINITY || ground[ahead] == Double.NEGATIVE_INFINITY)
				{
					continue;
				}
				double rise = back == ahead
						? 0
						: (ground[ahead] - ground[back]) / (rowForward(ahead) - rowForward(back));
				if (Math.abs(rise) * span() > MAX_RISE || !clears(ground, ahead, rise))
				{
					continue;
				}
				double middle = ground[ahead] - rowForward(ahead) * rise;
				boolean steppable = endsSteppable(ground, middle, rise);
				if (rest == null || (steppable && !restSteppable)
						|| (steppable == restSteppable && middle < rest.y()))
				{
					rest = new Rest(middle, (float) rise, true);
					restSteppable = steppable;
				}
			}
		}
		if (rest == null)
		{
			double highest = Double.NEGATIVE_INFINITY;
			for (double height : ground)
			{
				highest = Math.max(highest, height);
			}
			rest = new Rest(highest, 0, true);
		}
		return fits(x, z, rest) ? rest : null;
	}

	//ends within a boosted step
	private static boolean endsSteppable(double[] ground, double middle, double rise)
	{
		for (int row : new int[] {0, ROWS - 1})
		{
			double gap = middle + rowForward(row) * rise - ground[row];
			if (ground[row] != Double.NEGATIVE_INFINITY && gap > MAX_END_GAP)
			{
				return false;
			}
		}
		return true;
	}

	//no row's ground pokes up through the deck line
	private static boolean clears(double[] ground, int through, double rise)
	{
		for (int row = 0; row < ROWS; row++)
		{
			double line = ground[through] + (rowForward(row) - rowForward(through)) * rise;
			if (ground[row] > line + 1e-3)
			{
				return false;
			}
		}
		return true;
	}

	//ground top under one row
	//NaN for a wall, negative infinity over air
	private double landing(double x, double z, int row, double height)
	{
		double drop = -(MAX_RISE * 2 + 0.5);
		double highest = Double.NEGATIVE_INFINITY;
		for (AABB box : rowBoxes(x, z, row, height + MAX_RISE))
		{
			if (level().getBlockCollisions(null, box.deflate(1e-3)).iterator().hasNext())
			{
				return Double.NaN;
			}
			Iterable<VoxelShape> shapes = level().getBlockCollisions(null, box.expandTowards(0, drop, 0));
			double allowed = Shapes.collide(Direction.Axis.Y, box, shapes, drop);
			if (allowed > drop)
			{
				highest = Math.max(highest, box.minY + allowed);
			}
		}
		return highest;
	}

	private boolean fits(double x, double z, Rest rest)
	{
		double rise = rest.rise();
		for (int row = 0; row < ROWS; row++)
		{
			double height = rest.y() + rowForward(row) * rise;
			for (AABB box : rowBoxes(x, z, row, height))
			{
				if (level().getBlockCollisions(null, box.deflate(1e-3)).iterator().hasNext())
				{
					return false;
				}
			}
		}
		return true;
	}

	private AABB[] rowBoxes(double x, double z, int row, double height)
	{
		Vec3 along = axis();
		Vec3 across = new Vec3(-along.z, 0, along.x);
		double forward = rowForward(row);
		double half = SEGMENT_SIZE / 2;
		AABB[] boxes = new AABB[COLUMNS];
		for (int column = 0; column < COLUMNS; column++)
		{
			double side = (column - (COLUMNS - 1) / 2.0) * SEGMENT_SIZE;
			double cx = x + along.x * forward + across.x * side;
			double cz = z + along.z * forward + across.z * side;
			boxes[column] = new AABB(cx - half, height, cz - half, cx + half, height + DECK_HEIGHT, cz + half);
		}
		return boxes;
	}

	private static double rowForward(int row)
	{
		return (row - (ROWS - 1) / 2.0) * (LENGTH / ROWS);
	}

	private static double span()
	{
		return rowForward(ROWS - 1) - rowForward(0);
	}

	//climb per block towards the front
	public double rise()
	{
		return isCarried() ? carriedRise : entityData.get(RISE);
	}

	private double rowHeight(int row)
	{
		return getY() + rowForward(row) * rise();
	}

	private static float pitchFor(double rise)
	{
		return (float) (-Math.atan(rise) * Mth.RAD_TO_DEG);
	}

	private record Rest(double y, float rise, boolean supported)
	{
	}

	public boolean resting()
	{
		for (BridgeSegment segment : segments)
		{
			AABB below = segment.getBoundingBox().move(0, -0.05, 0).deflate(1e-4, 0, 1e-4);
			if (level().getBlockCollisions(null, below).iterator().hasNext())
			{
				return true;
			}
		}
		return false;
	}

	private void placeSegments()
	{
		Vec3 along = axis();
		Vec3 across = new Vec3(-along.z, 0, along.x);
		double lift = deckLift();
		double rise = rise();
		for (int row = 0; row < ROWS; row++)
		{
			double forward = rowForward(row);
			for (int column = 0; column < COLUMNS; column++)
			{
				double side = (column - (COLUMNS - 1) / 2.0) * SEGMENT_SIZE;
				BridgeSegment segment = segments[row * COLUMNS + column];
				segment.setOldPosAndRot();
				segment.setPos(
						getX() + along.x * forward + across.x * side,
						getY() + lift + forward * rise,
						getZ() + along.z * forward + across.z * side);
			}
		}
	}

	@Override
	public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps)
	{
		lerpX = x;
		lerpY = y;
		lerpZ = z;
		lerpYRot = yRot;
		lerpXRot = xRot;
		lerpSteps = steps;
	}

	private void tickLerp()
	{
		if (lerpSteps <= 0)
		{
			return;
		}
		double step = 1.0 / lerpSteps;
		setPos(
				Mth.lerp(step, getX(), lerpX),
				Mth.lerp(step, getY(), lerpY),
				Mth.lerp(step, getZ(), lerpZ));
		setYRot(Mth.rotLerp((float) step, getYRot(), lerpYRot));
		setXRot((float) Mth.lerp(step, getXRot(), lerpXRot));
		lerpSteps--;
	}

	@Override
	public double lerpTargetX()
	{
		return lerpSteps > 0 ? lerpX : getX();
	}

	@Override
	public double lerpTargetY()
	{
		return lerpSteps > 0 ? lerpY : getY();
	}

	@Override
	public double lerpTargetZ()
	{
		return lerpSteps > 0 ? lerpZ : getZ();
	}

	@Override
	public float lerpTargetYRot()
	{
		return lerpSteps > 0 ? lerpYRot : getYRot();
	}

	@Override
	public float lerpTargetXRot()
	{
		return lerpSteps > 0 ? lerpXRot : getXRot();
	}

	@Override
	public InteractionResult interact(Player player, InteractionHand hand)
	{
		if (hand != InteractionHand.MAIN_HAND)
		{
			return InteractionResult.PASS;
		}
		boolean client = level().isClientSide;
		if (isCarriedBy(player))
		{
			if (!client)
			{
				player.stopRiding();
			}
			return InteractionResult.sidedSuccess(client);
		}
		if (player.isSecondaryUseActive())
		{
			if (isCarried())
			{
				return InteractionResult.PASS;
			}
			if (!client)
			{
				push(player);
			}
			return InteractionResult.sidedSuccess(client);
		}
		if (!canAddPassenger(player) || !groundForCrew())
		{
			return InteractionResult.PASS;
		}
		if (client)
		{
			return InteractionResult.SUCCESS;
		}
		return player.startRiding(this) ? InteractionResult.CONSUME : InteractionResult.PASS;
	}

	//crouching players pull it
	@Override
	public boolean skipAttackInteraction(Entity attacker)
	{
		if (!(attacker instanceof Player player) || !player.isShiftKeyDown() || isCarried())
		{
			return false;
		}
		if (!level().isClientSide)
		{
			pull(player);
		}
		return true;
	}

	@Override
	public boolean hurt(DamageSource source, float amount)
	{
		if (isInvulnerableTo(source))
		{
			return false;
		}
		if (level().isClientSide || isRemoved())
		{
			return true;
		}
		damage += amount * 10;
		markHurt();
		gameEvent(GameEvent.ENTITY_DAMAGE, source.getEntity());
		boolean creative = source.getEntity() instanceof Player player && player.getAbilities().instabuild;
		if (creative || damage > BREAK_DAMAGE)
		{
			if (!creative && level().getGameRules().getBoolean(GameRules.RULE_DOENTITYDROPS))
			{
				spawnAtLocation(getPickResult());
			}
			discard();
		}
		return true;
	}

	@Override
	public ItemStack getPickResult()
	{
		return new ItemStack(SurgebindingItems.BRIDGE.get());
	}

	@Override
	public boolean canBeCollidedWith()
	{
		return false;
	}

	@Override
	public boolean isPickable()
	{
		return false;
	}

	@Override
	public boolean isPushable()
	{
		return false;
	}

	@Override
	public boolean isPushedByFluid()
	{
		return false;
	}

	@Override
	public AABB getBoundingBoxForCulling()
	{
		return getBoundingBox().inflate(LENGTH / 2, 0.5, LENGTH / 2);
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance)
	{
		double range = 128 * getViewScale();
		return distance < range * range;
	}
}
