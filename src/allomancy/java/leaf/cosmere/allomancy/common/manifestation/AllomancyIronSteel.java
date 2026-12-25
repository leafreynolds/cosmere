/*
 * File updated ~ 30 - 4 - 2025 ~ Leaf
 */

package leaf.cosmere.allomancy.common.manifestation;

import dev.munebase.gravity_api.api.GravityChangerAPI;
import dev.munebase.gravity_api.util.RotationUtil;
import leaf.cosmere.allomancy.client.metalScanning.IronSteelLinesThread;
import leaf.cosmere.allomancy.common.Allomancy;
import leaf.cosmere.allomancy.common.capabilities.AllomancySpiritwebSubmodule;
import leaf.cosmere.allomancy.common.config.AllomancyConfigs;
import leaf.cosmere.allomancy.common.entities.CoinProjectile;
import leaf.cosmere.allomancy.common.items.CoinPouchItem;
import leaf.cosmere.allomancy.common.utils.SteelFlightHelper;
import leaf.cosmere.allomancy.mixin.ServerGamePacketListenerImplAccessor;
import leaf.cosmere.api.CosmereAPI;
import leaf.cosmere.api.CosmereTags;
import leaf.cosmere.api.Metals;
import leaf.cosmere.api.helpers.CodecHelper;
import leaf.cosmere.api.math.VectorHelper;
import leaf.cosmere.api.spiritweb.ISpiritweb;
import leaf.cosmere.client.PowerKeyMappings;
import leaf.cosmere.common.cap.entity.SpiritwebCapability;
import leaf.cosmere.common.network.packets.SyncPushPullMessage;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

public class AllomancyIronSteel extends AllomancyManifestation
{
	private static final double STRAIGHT_UP_DEADZONE = 0.5D;
	private static final double MIN_VERTICAL_OFFSET = 0.1D;
	public static final HashMap<TagKey<Block>, Double> materialResistanceMap = initHashMap();

	private final boolean isPush;

	public AllomancyIronSteel(Metals.MetalType metalType)
	{
		super(metalType);
		this.isPush = metalType == Metals.MetalType.STEEL;
	}

	private static HashMap<TagKey<Block>, Double> initHashMap()
	{
		HashMap<TagKey<Block>, Double> output = new HashMap<>();

		output.put(BlockTags.MINEABLE_WITH_PICKAXE, 0.5);
		output.put(BlockTags.MINEABLE_WITH_SHOVEL, 0.2);
		output.put(BlockTags.MINEABLE_WITH_AXE, 0.25);

		return output;
	}

	public static Double getResistance(BlockState blockState)
	{
		Double retValue = 0D;

		for (TagKey<Block> tagKey : materialResistanceMap.keySet())
		{
			if (blockState.is(tagKey))
			{
				retValue = materialResistanceMap.get(tagKey);
				break;
			}
		}

		return retValue;
	}

	@Override
	public void applyEffectTick(ISpiritweb data)
	{
		if (data.getLiving().level().isClientSide)
		{
			performEffectClient(data);
		}
		else
		{
			performEffectServer(data);
		}
	}

	@Override
	public void onModeChange(ISpiritweb cap, int lastMode)
	{
		if (cap.getLiving().level().isClientSide)
		{

			super.onModeChange(cap, lastMode);

			if (isPush && getMode(cap) <= 0)
			{
				deactivateSteelFlightClient();
			}

			if (getMode(cap) != 0)
			{
				if (getMode(cap) > 0)
				{
					IronSteelLinesThread.startThread();
				}
				else if (getMode(cap) <= 0)
				{
					IronSteelLinesThread.stopThread(false);
				}
				return;
			}

			SpiritwebCapability data = (SpiritwebCapability) cap;

			List<Vec3> blocks = isPush ? data.pushBlocks : data.pullBlocks;
			List<Integer> entities = isPush ? data.pushEntities : data.pullEntities;

			blocks.clear();
			entities.clear();
		}
		else
		{
			super.onModeChange(cap, lastMode);

			if (isPush && getMode(cap) <= 0)
			{
				AllomancySpiritwebSubmodule allo = AllomancySpiritwebSubmodule.getSubmodule(cap);
				if (allo != null)
				{
					allo.clearSteelFlight();
				}
			}
		}
	}

	@OnlyIn(Dist.CLIENT)
	private void deactivateSteelFlightClient()
	{
		SteelFlightHelper.deactivateClient(true);
	}

	@OnlyIn(Dist.CLIENT)
	private void performEffectClient(ISpiritweb cap)
	{
		boolean hasChanged = false;
		SpiritwebCapability data = (SpiritwebCapability) cap;
		List<Vec3> blocks = isPush ? data.pushBlocks : data.pullBlocks;
		List<Integer> entities = isPush ? data.pushEntities : data.pullEntities;

		// in Steelflight mode, SteelFlightHelper owns targeting and syncing
		// clear any leftover default look-target state
		if (isPush && SteelFlightHelper.isClientActive())
		{
			if (!blocks.isEmpty())
			{
				blocks.clear();
				hasChanged = true;
			}
			if (!entities.isEmpty())
			{
				entities.clear();
				hasChanged = true;
			}
			if (hasChanged)
			{
				sendDefaultPushPullSync(blocks, entities);
			}
			return;
		}

		//Pushes/Pulls on Nearby Metals
		if (PowerKeyMappings.isDown(getKeyBinding()))
		{
			final Minecraft mc = Minecraft.getInstance();
			Player player = mc.player;
			Level level = mc.level;

			boolean hitEntity = false;
			Entity entityHitResult = null;

			Vec3 closestMetalObject = IronSteelLinesThread.getInstance().getClosestMetalObject();

			if (closestMetalObject != null)
			{
				BlockPos closestBlockPos = BlockPos.containing(closestMetalObject);
				BlockState blockAtPos = level.getBlockState(closestBlockPos);

				if (blockAtPos.isAir())
				{
					try
					{
						AABB aabb = new AABB(closestBlockPos);
						Entity firstMetalEntity = null;
						for (Entity ent : level.getEntities(player, aabb, potentialEntityHit -> !potentialEntityHit.isSpectator()))
						{
							if (entityContainsMetal(ent))
							{
								firstMetalEntity = ent;
								break;
							}
						}
						hitEntity = firstMetalEntity != null && entityContainsMetal(firstMetalEntity);
						if (hitEntity)
						{
							entityHitResult = firstMetalEntity;
						}
					}
					catch (Exception e)
					{
						e.printStackTrace();
						hitEntity = false;
					}
				}

				if (hitEntity)
				{
					//tracks entity if it meets requirements
					//eg must contain metal
					hasChanged = trackValidEntity(data, entityHitResult);
				}
				else
				{
					blocks.add(closestMetalObject);

					if (blocks.size() > 5)
					{
						blocks.remove(0);
					}
					hasChanged = true;
				}
			}
		}
		else
		{
			//clear list
			if (!blocks.isEmpty())
			{
				blocks.clear();
				hasChanged = true;
			}
			if (!entities.isEmpty())
			{
				entities.clear();
				hasChanged = true;
			}

		}

		//sync the move things.
		//we don't let the spirit web sync from client back to server, so this is needed.
		if (hasChanged)
		{
			sendDefaultPushPullSync(blocks, entities);
		}
	}

	@OnlyIn(Dist.CLIENT)
	private void sendDefaultPushPullSync(List<Vec3> blocks, List<Integer> entities)
	{
		CompoundTag nbt = new CompoundTag();
		CodecHelper.Vec3ListCodec.encodeStart(NbtOps.INSTANCE, blocks)
				.resultOrPartial(CosmereAPI.logger::error)
				.ifPresent(inbt1 -> nbt.put(isPush ? "pushBlocks" : "pullBlocks", inbt1));
		nbt.putIntArray(isPush ? "pushEntities" : "pullEntities", entities);
		nbt.putInt("weight", IronSteelLinesThread.getInstance().getWeight());
		Allomancy.packetHandler().sendToServer(new SyncPushPullMessage(nbt));
	}


	public boolean trackValidEntity(ISpiritweb cap, Entity entity)
	{
		//perform the entity move thing.
		SpiritwebCapability data = (SpiritwebCapability) cap;
		List<Integer> entities = isPush ? data.pushEntities : data.pullEntities;

		if (!entities.contains(entity.getId()) && entityContainsMetal(entity))
		{
			entities.add(entity.getId());
			if (entities.size() > 5)
			{
				entities.remove(0);
			}
			return true;
		}

		return false;
	}

	private void performEffectServer(ISpiritweb cap)
	{
		SpiritwebCapability data = (SpiritwebCapability) cap;

		if (isPush)
		{
			AllomancySpiritwebSubmodule allo = AllomancySpiritwebSubmodule.getSubmodule(cap);
			if (allo != null && allo.isSteelFlightActive())
			{
				if (allo.isSteelFlightPushing())
				{
					applySteelFlight(data, allo);
				}
				return;
			}
		}

		if (cap.getLiving().tickCount % 3 == 0)
		{
			return;
		}

		//perform the entity move thing.
		//todo change this. We shouldn't be setting data on the manifestation base
		List<Vec3> blocks = isPush ? data.pushBlocks : data.pullBlocks;
		List<Integer> entities = isPush ? data.pushEntities : data.pullEntities;

		if (!blocks.isEmpty())
		{
			pushpullBlocks(data);
		}
		if (!entities.isEmpty())
		{
			pushpullEntities(data);
		}
	}

	private void applySteelFlight(SpiritwebCapability data, AllomancySpiritwebSubmodule allo)
	{
		LivingEntity living = data.getLiving();
		Vec3 desiredDir = allo.getSteelFlightDesiredDir();
		if (!SteelFlightHelper.isFinite(desiredDir) || desiredDir.lengthSqr() <= 1.0E-8D)
		{
			return;
		}

		double maxRange = getRange(data);
		if (maxRange <= 0D)
		{
			return;
		}

		double cosHalfAngle = SteelFlightHelper.cosConeHalfAngle(AllomancyConfigs.SERVER.STEEL_FLIGHT_CONE_ANGLE.get());
		Vec3 playerCenter = living.getBoundingBox().getCenter();

		List<Vec3> validAnchors = new ArrayList<>();
		List<LivingEntity> livingAnchors = new ArrayList<>();

		for (Vec3 blockAnchor : allo.getSteelFlightBlockAnchors())
		{
			if (SteelFlightHelper.isInPushCone(playerCenter, blockAnchor, desiredDir, maxRange, cosHalfAngle))
			{
				validAnchors.add(blockAnchor);
			}
		}

		for (int entityId : allo.getSteelFlightEntityAnchors())
		{
			Entity target = living.level().getEntity(entityId);
			if (target != null && target != living && SteelFlightHelper.isFlightAnchorEntity(target))
			{
				Vec3 targetCenter = target.getBoundingBox().getCenter();
				if (SteelFlightHelper.isInPushCone(playerCenter, targetCenter, desiredDir, maxRange, cosHalfAngle))
				{
					validAnchors.add(targetCenter);
					if (target instanceof LivingEntity targetLiving)
					{
						livingAnchors.add(targetLiving);
					}
				}
			}
		}

		if (validAnchors.isEmpty())
		{
			return;
		}

		Direction gravity = GravityChangerAPI.getGravityDirection(living);
		Vec3 thrustDir = SteelFlightHelper.computeThrustDirection(
				playerCenter,
				desiredDir,
				gravity,
				validAnchors,
				maxRange);

		if (thrustDir.lengthSqr() <= 1.0E-8D)
		{
			return;
		}

		int weight = allo.getSteelFlightWeight();

		// real ServerPlayers apply flight velocity locally on the client
		// non-player entities apply it here
		if (!(living instanceof ServerPlayer) || living instanceof FakePlayer)
		{
			SteelFlightHelper.applyFlightVelocity(living, thrustDir, weight);
			living.hurtMarked = true;
		}
		else
		{
			living.stopRiding();
		}

		for (LivingEntity targetLiving : livingAnchors)
		{
			moveEntityTowards(targetLiving, living.position(), weight);
		}

		if (living instanceof Player player)
		{
			player.fallDistance = Math.min(player.fallDistance, 1);
			if (player instanceof ServerPlayer serverPlayer && serverPlayer.connection != null)
			{
				((ServerGamePacketListenerImplAccessor) serverPlayer.connection).cosmere$setAboveGroundTickCount(0);
			}
		}
	}

	private void pushpullEntities(SpiritwebCapability data)
	{
		List<Integer> entities = isPush ? data.pushEntities : data.pullEntities;
		int weight = data.pushPullWeight;
		for (int i = entities.size() - 1; i >= 0; i--)
		{
			int entityID = entities.get(i);
			final LivingEntity dataLiving = data.getLiving();
			Entity targetEntity = dataLiving.level().getEntity(entityID);
			if (targetEntity != null)
			{
				if (targetEntity.blockPosition().closerThan(dataLiving.blockPosition(), getRange(data)))
				{
					//move small things
					if (targetEntity instanceof ItemEntity itemEntity)
					{
						// pick up item if pulling
						if (dataLiving instanceof Player player && !isPush)
						{
							itemEntity.playerTouch(player);
						}
						else
						{
							moveEntityTowards(itemEntity, dataLiving.position(), weight);
						}
					}
					//affect both entities
					else if (targetEntity instanceof LivingEntity livingEntity)
					{
						moveEntityTowards(livingEntity, dataLiving.position(), weight);
						moveEntityTowards(dataLiving, livingEntity.position(), weight);
						dataLiving.hurtMarked = true;
					}
					//affect entity who is doing the push/pull
					else
					{
						if (isPush)
						{
							moveEntityTowards(dataLiving, targetEntity.position(), weight);
						}
						//if not push, then check if we should pull coin projectiles back to player
						else if (dataLiving instanceof Player player && targetEntity instanceof CoinProjectile coinProjectile)
						{
							CoinPouchItem.onPickupItem(coinProjectile, player);
						}
					}
				}
			}
			else
			{
				//remove entities the level couldn't find
				entities.remove(i);
			}
		}
	}

	public static double getAdjustedWeight(int weight)
	{
		return 1.0D + Math.min(
				AllomancyConfigs.SERVER.MAX_PUSH_PULL_WEIGHT.get(),
				(Math.max(1, weight) - 1) * AllomancyConfigs.SERVER.PUSH_PULL_WEIGHT.get());
	}

	private void moveEntityTowards(Entity entity, Vec3 toMoveTo, int weight)
	{
		Vec3 entityCenter = entity.getBoundingBox().getCenter();
		Vec3 delta = toMoveTo.subtract(entityCenter);

		Direction gravity = GravityChangerAPI.getGravityDirection(entity);
		Vec3 localDelta = RotationUtil.vecWorldToPlayer(delta, gravity);

		// if in .5 blocks of center of target, go straight up
		if (Math.abs(localDelta.y) > MIN_VERTICAL_OFFSET // prevent going straight up when in a non-full block
			&& Math.abs(localDelta.x) < STRAIGHT_UP_DEADZONE
			&& Math.abs(localDelta.z) < STRAIGHT_UP_DEADZONE)
		{
			delta = RotationUtil.vecPlayerToWorld(new Vec3(0, localDelta.y, 0), gravity);
		}

		Vec3 direction = delta.scale(isPush ? -1D : 2D);
		//todo, clean up all the unnecessary calculations once we find what feels good at run time
		Vec3 normalize = direction.normalize();

		double shortenFactor = isPush ? AllomancyConfigs.SERVER.STEEL_PUSH_ACCELERATION.get() : 0.4;
		//the push is along a world-space line to the anchor, but velocity is stored relative to the entity's gravity, so work in world velocity
		Vec3 add = GravityChangerAPI.getWorldVelocity(entity).add(normalize.multiply(shortenFactor, shortenFactor, shortenFactor));

		// cannot have flat multiplier; can get ridiculous
		double adjustedWeight = getAdjustedWeight(weight);

		//get flung off rides
		entity.stopRiding();
		//don't let the motion go crazy large
		GravityChangerAPI.setWorldVelocity(entity, VectorHelper.ClampMagnitude(add, 1).multiply(adjustedWeight, adjustedWeight, adjustedWeight));
		//hurt marked true means it will tell clients that they are moving.
		entity.hurtMarked = true;

		//let people get damaged but not too much?
		//todo check what a good max fall distance would be
		//todo add to config
		if (entity instanceof Player player)
		{
			//doesn't really work, because entity may not be pushing anymore and so this wont get hit.
			player.fallDistance = Math.min(player.fallDistance, 1);
		}
	}

	private void pushpullBlocks(SpiritwebCapability data)
	{
		List<Vec3> blocks = isPush ? data.pushBlocks : data.pullBlocks;
		int weight = data.pushPullWeight;
		int blockListCount = blocks.size();

		if (blockListCount == 0)
		{
			return;
		}

		LivingEntity living = data.getLiving();
		Vec3 livingCenter = living.getBoundingBox().getCenter();
		double maxDistance = getRange(data);
		double maxDistanceSq = maxDistance * maxDistance;
		double minPullDistanceSq = 1.5D * 1.5D;

		for (int i = blockListCount - 1; i >= 0; i--)
		{
			Vec3 targetPos = blocks.get(i);
			double distSqr = targetPos.distanceToSqr(livingCenter);

			if (!isPush && distSqr < minPullDistanceSq)
			{
				//stop shoving the user into the block
				continue;
			}
			//if the entity is in range of being able to push or pull from
			if (distSqr <= maxDistanceSq)
			{
				moveEntityTowards(living, targetPos, weight);
			}
			else
			{
				//we don't want to remove blocks that are out of distance
				//in case we are still holding the button down and get back into range
				//blocks.remove(i);
			}
		}
		living.hurtMarked = true;
	}

	public static boolean entityContainsMetal(Entity entity)
	{
		if (containsMetal(entity))
		{
			return true;
		}

		if (entity instanceof LivingEntity livingEntity)
		{
			if (containsMetal(livingEntity.getMainHandItem()) || containsMetal(livingEntity.getOffhandItem()))
			{
				return true;
			}

			for (ItemStack itemStack : livingEntity.getArmorSlots())
			{
				if (containsMetal(itemStack.getItem()))
				{
					return true;
				}
			}

			/* //probably overkill, todo decide if we want this.
			if (livingEntity instanceof Player)
			{
				Player player = ((Player) livingEntity);
				for (ItemStack itemStack : player.getInventory().items)
				{
					if (containsMetal(itemStack.getItem().getRegistryName().getPath()))
					{
						return true;
					}
				}
			}*/
			return false;
		}
		else if (entity instanceof ItemEntity itemEntity)
		{
			ItemStack stack = (itemEntity).getItem();
			Item item = stack.getItem();

			if (item instanceof BlockItem blockItem && containsMetal(blockItem.getBlock()))
			{
				return true;
			}

			final boolean validMetalItem = containsMetal(item);
			return validMetalItem;
		}
		else if (entity instanceof CoinProjectile coinProjectile)
		{
			return true;
		}

		return false;
	}

	public static boolean containsMetal(ItemStack itemStack)
	{
		return containsMetal(itemStack.getItem());
	}

	public static boolean containsMetal(Item item)
	{
		return BuiltInRegistries.ITEM.wrapAsHolder(item).is(CosmereTags.Items.CONTAINS_METAL);
	}

	public static boolean containsMetal(Block block)
	{
		return block.defaultBlockState().is(CosmereTags.Blocks.CONTAINS_METAL);
	}

	public static boolean containsMetal(Entity entity)
	{
		if (entity.getType().is(CosmereTags.EntityTypes.CONTAINS_METAL))
		{
			return true;
		}
		// minecarts, boats etc. resolve to their item
		final ItemStack pickResult = entity.getPickResult();
		return pickResult != null && containsMetal(pickResult);
	}

	@Override
	public int getRange(ISpiritweb data)
	{
		if (!isActive(data))
		{
			return 0;
		}

		//get allomantic strength
		double allomanticStrength = getStrength(data, false);

		//no range if compounding.
		final double potentialRange = Math.max(getMode(data), 0) * allomanticStrength;
		return Mth.floor(potentialRange * AllomancyConfigs.SERVER.IRON_STEEL_RANGE.get());
	}
}

