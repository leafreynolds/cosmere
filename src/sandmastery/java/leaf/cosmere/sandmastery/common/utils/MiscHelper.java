/*
 * File updated ~ 29 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.sandmastery.common.utils;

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
import net.neoforged.neoforge.items.ItemStackHandler;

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
		BlockPos pos = e.blockPosition();
		double y = pos.getY();
		int dist = 0;
		for (double i = y; i >= e.level().getMinBuildHeight(); i--)
		{
			BlockState block = e.level().getBlockState(pos.offset(0, -dist, 0));
			if (!block.isAir() && !block.is(SandmasteryBlocks.TEMPORARY_SAND_BLOCK.getBlock()))
			{
				return dist;
			}
			dist++;
		}

		return -1;
	}

	/**
	 * @param e Living Entity
	 * @return If above ground, returns the block position of the first block directly below entity, otherwise returns eye position
	 */
	public static BlockPos blockPosAtGround(LivingEntity e)
	{
		BlockPos pos = e.blockPosition();
		double y = pos.getY();
		int dist = 0;
		for (double i = y; i >= e.level().getMinBuildHeight(); i--)
		{
			BlockState block = e.level().getBlockState(pos.offset(0, -dist, 0));
			if (!block.isAir() && !block.is(SandmasteryBlocks.TEMPORARY_SAND_BLOCK.getBlock()))
			{
				return pos.offset(0, -dist, 0);
			}
			dist++;
		}

		Vec3 eyePos = e.getEyePosition();
		return BlockPos.containing(eyePos);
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
		final Direction across = facing.getClockWise();
		final List<BlockPos> blocks = new ArrayList<>();
		for (int y = 0; y < height; y++)
		{
			for (int i = 0; i < width; i++)
			{
				blocks.add(centre.relative(across, i - width / 2).above(y));
			}
		}
		return blocks;
	}
}
