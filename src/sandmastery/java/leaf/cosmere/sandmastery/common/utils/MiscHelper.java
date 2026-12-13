/*
 * File updated ~ 29 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.sandmastery.common.utils;

import dev.munebase.gravity_api.api.GravityChangerAPI;
import dev.munebase.gravity_api.util.RotationUtil;
import leaf.cosmere.api.CosmereAPI;
import leaf.cosmere.api.EnumUtils;
import leaf.cosmere.api.Manifestations;
import leaf.cosmere.api.investiture.IInvestitureStore;
import leaf.cosmere.api.manifestation.Manifestation;
import leaf.cosmere.api.spiritweb.ISpiritweb;
import leaf.cosmere.common.cap.entity.SpiritwebCapability;
import leaf.cosmere.common.registry.AttributesRegistry;
import leaf.cosmere.sandmastery.common.investiture.SandCharge;
import leaf.cosmere.sandmastery.common.items.SandJarItem;
import leaf.cosmere.sandmastery.common.registries.SandmasteryBlocks;
import leaf.cosmere.sandmastery.common.registries.SandmasteryDimensions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.SectionPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeMap;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicBoolean;

public class MiscHelper
{
	public static boolean checkIfNearbyInvestiture(ServerLevel pLevel, BlockPos pPos, boolean includeMobs)
	{
		int range = 6;
		AABB areaOfEffect = new AABB(pPos).inflate(range, range, range);
		List<LivingEntity> entitiesToCheckForInvesiture = pLevel.getEntitiesOfClass(LivingEntity.class, areaOfEffect, e -> true);

		AtomicBoolean foundSomething = new AtomicBoolean(false);

		for (LivingEntity target : entitiesToCheckForInvesiture)
		{
			SpiritwebCapability.get(target).ifPresent(targetSpiritweb ->
			{
				boolean concealed = false;
				final AttributeMap targetAttributes = target.getAttributes();
				final Holder<Attribute> cognitiveConcealmentAttr = AttributesRegistry.COGNITIVE_CONCEALMENT.getHolder();
				if (targetAttributes.hasAttribute(cognitiveConcealmentAttr))
				{
					concealed = targetAttributes.getValue(cognitiveConcealmentAttr) > 0;
				}
				for (Manifestation manifestation : CosmereAPI.manifestationRegistry())
				{
					if (concealed)
					{
						foundSomething.set(false);
						break;
					}

					final boolean targetIsPlayer = target instanceof Player;

					if (manifestation.getManifestationType() == Manifestations.ManifestationTypes.SANDMASTERY)
					{
						continue; //sandmastery uses charged sand, and as such won't charge it either
					}

					// boolean test = targetSpiritweb.hasManifestation(manifestation);
					// boolean test2 = manifestation.isActive(targetSpiritweb);
					// Manifestation test3 = manifestation;

					//if target is not a player and has any manifestations at all
					if (!targetIsPlayer && targetSpiritweb.hasManifestation(manifestation) && includeMobs)
					{
						foundSomething.set(true);
						break;
					}
					//if target is player and has any active manifestations,
					else if (targetIsPlayer && manifestation.isActive(targetSpiritweb))
					{
						foundSomething.set(true);
						break;
					}
				}
			});
		}
		return foundSomething.get();
	}

	public static void chargeFromNearbyInvestiture(IInvestitureStore store, Level level, Entity pEntity, long amount)
	{
		//a full store skips the entity scan
		if (level.isClientSide() || store == null || store.totalAmount() >= store.capacity())
		{
			return;
		}
		if (checkIfNearbyInvestiture((ServerLevel) level, pEntity.blockPosition(), false))
		{
			store.insert(SandCharge.KEY, amount, false);
		}
	}

	public static boolean onTaldain(Level pLevel)
	{
		return pLevel.dimension().equals(SandmasteryDimensions.DAYSIDE_TALDAIN_DIM_KEY);
	}

	/**
	 * @param e Living Entity
	 * @return the distance between the entity and the first block below it. Returns -1 if above void
	 */
	public static int distanceFromGround(LivingEntity e)
	{
		BlockPos ground = findGround(e);
		if (ground == null)
		{
			return -1;
		}
		Direction.Axis axis = GravityChangerAPI.getGravityDirection(e).getAxis();
		return Math.abs(feetBlock(e).get(axis) - ground.get(axis));
	}

	/**
	 * @param e Living Entity
	 * @return If above ground, returns the block position of the first block directly below entity, otherwise returns eye position
	 */
	public static BlockPos blockPosAtGround(LivingEntity e)
	{
		BlockPos ground = findGround(e);
		return ground != null ? ground : BlockPos.containing(e.getEyePosition());
	}

	/**
	 * @param e Living Entity
	 * @return from the feet to the top of whatever is below, slabs and sand layers included. "Below" and "top" follow the entity's gravity
	 */
	public static double heightAboveGround(LivingEntity e)
	{
		Direction gravity = GravityChangerAPI.getGravityDirection(e);
		Direction.Axis axis = gravity.getAxis();
		BlockPos ground = blockPosAtGround(e);
		VoxelShape shape = e.level().getBlockState(ground).getCollisionShape(e.level(), ground);
		double feet = e.position().get(axis);
		//the ground's top is its face toward the entity: the high side of the shape when up is a positive direction, the low side otherwise
		if (gravity.getOpposite().getAxisDirection() == Direction.AxisDirection.POSITIVE)
		{
			return feet - (ground.get(axis) + (shape.isEmpty() ? 1 : shape.max(axis)));
		}
		return (ground.get(axis) + (shape.isEmpty() ? 0 : shape.min(axis))) - feet;
	}

	//the first solid block below the entity along its gravity, or null over the void or the edge of the loaded world.
	//Temporary sand doesn't count as ground
	@Nullable
	private static BlockPos findGround(LivingEntity e)
	{
		Level level = e.level();
		Direction gravity = GravityChangerAPI.getGravityDirection(e);
		for (BlockPos pos = feetBlock(e); withinSearch(level, pos, gravity); pos = pos.relative(gravity))
		{
			BlockState block = level.getBlockState(pos);
			if (!block.isAir() && !block.is(SandmasteryBlocks.TEMPORARY_SAND_BLOCK.getBlock()))
			{
				return pos;
			}
		}
		return null;
	}

	//the block the feet are in. A hair up the body from the feet, so under any gravity it lands in the block the entity stands in, not the one it stands on.
	//Matches blockPosition() under normal gravity. relative(gravity) from it is the block stood on
	public static BlockPos feetBlock(LivingEntity e)
	{
		return BlockPos.containing(e.position().add(RotationUtil.vecPlayerToWorld(0, 1.0E-3, 0, GravityChangerAPI.getGravityDirection(e))));
	}

	//stop at the end of the world in the search direction, and never look into chunks that aren't loaded (getBlockState would load them)
	private static boolean withinSearch(Level level, BlockPos pos, Direction gravity)
	{
		if (!level.getChunkSource().hasChunk(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ())))
		{
			return false;
		}
		return switch (gravity)
		{
			case DOWN -> pos.getY() >= level.getMinBuildHeight();
			case UP -> pos.getY() < level.getMaxBuildHeight();
			default -> true;
		};
	}

	public static int getChargeFromItemStack(ItemStack stack)
	{
		if (stack.isEmpty())
		{
			return 0;
		}

		if (stack.getItem() == SandmasteryBlocks.TALDAIN_WHITE_SAND_LAYER.asItem())
		{
			return stack.getCount() * SandmasteryConstants.CHARGE_PER_SAND_LAYER;
		}
		if (stack.getItem() == SandmasteryBlocks.TALDAIN_WHITE_SAND.asItem())
		{
			return stack.getCount() * SandmasteryConstants.CHARGE_PER_SAND_LAYER * 8;
		}
		if (stack.getItem() instanceof SandJarItem jar)
		{
			return SandCharge.toLayerTenths(jar.getStored(stack));
		}
		else
		{
			return 0;
		}
	}


	public static boolean isSandBlock(ItemStack stack)
	{
		return stack.getItem() == SandmasteryBlocks.TALDAIN_BLACK_SAND.asItem()
				|| stack.getItem() == SandmasteryBlocks.TALDAIN_WHITE_SAND.asItem();
	}

	public static boolean isSandLayer(ItemStack stack)
	{
		return stack.getItem() == SandmasteryBlocks.TALDAIN_BLACK_SAND_LAYER.asItem()
				|| stack.getItem() == SandmasteryBlocks.TALDAIN_WHITE_SAND_LAYER.asItem();
	}

	public static boolean isSandCharged(ItemStack stack)
	{
		return stack.getItem() == SandmasteryBlocks.TALDAIN_WHITE_SAND.asItem()
				|| stack.getItem() == SandmasteryBlocks.TALDAIN_WHITE_SAND_LAYER.asItem();
	}

	public static String intToAbbreviatedStr(int num)
	{
		if (num < 1e3)
		{
			return String.valueOf(num);
		}
		if (num < 1e6)
		{
			return String.valueOf(num / 1000) + "k";
		}
		if (num < 1e9)
		{
			return String.valueOf(num / 1000000) + "m";
		}
		if (num < 1e12)
		{
			return String.valueOf(num / 1000000000) + "b";
		}
		return "";
	}

	public static void logToChat(ISpiritweb data, String msg)
	{
		if (data.getLiving() instanceof Player player)
		{
			player.sendSystemMessage(Component.literal(msg));
		}
	}

	public static boolean isClient(ISpiritweb data)
	{
		return data.getLiving().level().isClientSide;
	}

	public static int randomSlot(ItemStackHandler itemStackHandler)
	{
		return ThreadLocalRandom.current().nextInt(0, itemStackHandler.getSlots());
	}

	public static boolean touchesLiquid(BlockGetter pLevel, BlockPos pPos, BlockState state)
	{
		boolean touching = false;
		BlockPos.MutableBlockPos blockpos$mutableblockpos = pPos.mutable();
		for (Direction direction : EnumUtils.DIRECTIONS)
		{
			BlockState blockstate = pLevel.getBlockState(blockpos$mutableblockpos);
			if (direction != Direction.DOWN || state.canBeHydrated(pLevel, pPos, blockstate.getFluidState(), blockpos$mutableblockpos))
			{
				blockpos$mutableblockpos.setWithOffset(pPos, direction);
				blockstate = pLevel.getBlockState(blockpos$mutableblockpos);
				if (state.canBeHydrated(pLevel, pPos, blockstate.getFluidState(), blockpos$mutableblockpos) && !blockstate.isFaceSturdy(pLevel, pPos, direction.getOpposite()))
				{
					touching = true;
					break;
				}
			}
		}
		return touching;
	}

	//whether something is in front of a shield raised along look: within about 70 degrees either side
	public static boolean inShieldCone(Vec3 look, Vec3 toSource)
	{
		return toSource.lengthSqr() > 1.0e-8 && look.normalize().dot(toSource.normalize()) > 0.3;
	}

	//a wall standing on centre, running across facing, rows listed bottom first so it can rise
	public static List<BlockPos> wallBlocks(BlockPos centre, Direction facing, int width, int height)
	{
		return wallBlocks(centre, facing.getClockWise(), Direction.UP, width, height);
	}

	//the same, for any way up: rows run along across and rise toward up
	public static List<BlockPos> wallBlocks(BlockPos centre, Direction across, Direction up, int width, int height)
	{
		final List<BlockPos> blocks = new ArrayList<>();
		for (int y = 0; y < height; y++)
		{
			for (int i = 0; i < width; i++)
			{
				blocks.add(centre.relative(across, i - width / 2).relative(up, y));
			}
		}
		return blocks;
	}
}
