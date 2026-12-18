package leaf.cosmere.surgebinding.common.items;

import leaf.cosmere.api.Roshar;
import leaf.cosmere.api.helpers.CompoundNBTHelper;
import leaf.cosmere.common.cap.entity.SpiritwebCapability;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.config.SurgebindingConfigs;
import leaf.cosmere.surgebinding.common.network.packets.ShardbladeHeartbeatMessage;
import leaf.cosmere.surgebinding.common.registries.SurgebindingAttributes;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

//dismissing and summoning stored blades, a dead blade takes ten heartbeats to come
@EventBusSubscriber(modid = Surgebinding.MODID)
public final class ShardbladeSummons
{
	public static final int HEARTBEATS = 10;

	//a resting heart, ten beats in ten seconds
	public static final int RESTING_BPM = 60;
	//each adds up to this much, all health lost and fighting gives 180
	public static final int HURT_BPM = 60;
	public static final int COMBAT_BPM = 60;
	//vanilla's own combat window
	public static final int COMBAT_TICKS = 300;
	public static final float TICKS_PER_MINUTE = 1200f;

	private static final class Pending
	{
		final String key;
		float beatsLeft = HEARTBEATS;
		int bpm;

		Pending(String key, int bpm)
		{
			this.key = key;
			this.bpm = bpm;
		}
	}

	//server side only, nothing here needs saving
	private static final Map<UUID, Pending> PENDING = new HashMap<>();

	private ShardbladeSummons()
	{
	}

	//the summon key, stores the held blade or brings back the first stored one
	public static void press(Player player)
	{
		final CompoundTag shardblades = storedBlades(player);
		if (shardblades == null)
		{
			return;
		}

		//a summon already coming keeps coming, only letting go of the key stops it
		if (PENDING.containsKey(player.getUUID()))
		{
			return;
		}

		final ItemStack inHand = player.getItemInHand(InteractionHand.MAIN_HAND);
		if (inHand.isEmpty())
		{
			final String key = firstStored(shardblades, true);
			if (key == null)
			{
				return;
			}
			final ItemStack stored = ItemStack.parseOptional(player.registryAccess(), shardblades.getCompound(key));
			if (stored.getItem() instanceof ShardbladeItem blade && blade.summonHeartbeats(stored) > 0)
			{
				final int bpm = heartRate(player);
				PENDING.put(player.getUUID(), new Pending(key, bpm));
				send(player, new ShardbladeHeartbeatMessage(bpm, HEARTBEATS));
			}
			else
			{
				bringToHand(player, shardblades, key);
			}
		}
		else if (dismiss(player, inHand))
		{
			player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		}
	}

	//stores a blade its bearer can dismiss, false leaves it where it was
	public static boolean dismiss(Player player, ItemStack stack)
	{
		if (!(stack.getItem() instanceof ShardbladeItem blade) || !blade.canSummonDismiss(player, stack))
		{
			return false;
		}
		final CompoundTag shardblades = storedBlades(player);
		final String key = shardblades == null ? null : firstStored(shardblades, false);
		if (key == null)
		{
			return false;
		}
		shardblades.put(key, stack.save(player.registryAccess()));
		if (blade instanceof HonorbladeItem honorblade)
		{
			updateIntrinsicPowers(honorblade, player, true);
		}
		return true;
	}

	//letting go of a blade dismisses it rather than leaving it on the ground
	@SubscribeEvent
	public static void onToss(ItemTossEvent event)
	{
		final Player player = event.getPlayer();
		if (!player.level().isClientSide && dismiss(player, event.getEntity().getItem()))
		{
			event.setCanceled(true);
		}
	}

	//letting go of the key lets go of a summon still coming
	public static void release(Player player)
	{
		if (PENDING.containsKey(player.getUUID()))
		{
			cancel(player);
		}
	}

	public static boolean isSummoning(Player player)
	{
		return PENDING.containsKey(player.getUUID());
	}

	//resting at full health and out of a fight, racing when hurt or fighting
	public static int heartRate(Player player)
	{
		final float lost = 1f - Mth.clamp(player.getHealth() / player.getMaxHealth(), 0f, 1f);
		return RESTING_BPM + Math.round(lost * HURT_BPM) + (inCombat(player) ? COMBAT_BPM : 0);
	}

	//struck or striking within the window
	public static boolean inCombat(Player player)
	{
		return recent(player, player.getLastHurtByMobTimestamp())
				|| recent(player, player.getLastHurtMobTimestamp());
	}

	//timestamps start at zero, so zero means never
	private static boolean recent(Player player, int timestamp)
	{
		return timestamp > 0 && player.tickCount - timestamp < COMBAT_TICKS;
	}

	public static void tick(Player player)
	{
		final Pending pending = PENDING.get(player.getUUID());
		if (pending == null)
		{
			return;
		}
		//the blade needs an empty hand and a living holder
		if (!player.isAlive() || !player.getItemInHand(InteractionHand.MAIN_HAND).isEmpty())
		{
			cancel(player);
			return;
		}
		//the pace follows the heart, getting hit mid summon speeds it up
		final int bpm = heartRate(player);
		if (bpm != pending.bpm)
		{
			pending.bpm = bpm;
			send(player, new ShardbladeHeartbeatMessage(bpm, pending.beatsLeft));
		}
		pending.beatsLeft -= bpm / TICKS_PER_MINUTE;
		if (pending.beatsLeft > 0)
		{
			return;
		}
		PENDING.remove(player.getUUID());
		final CompoundTag shardblades = storedBlades(player);
		if (shardblades != null && shardblades.contains(pending.key))
		{
			bringToHand(player, shardblades, pending.key);
		}
	}

	private static void cancel(Player player)
	{
		PENDING.remove(player.getUUID());
		send(player, new ShardbladeHeartbeatMessage(0, 0));
	}

	//by default a bearer's death leaves the blade for someone to claim, the config can send it home instead
	@SubscribeEvent
	public static void onDeathDrops(LivingDropsEvent event)
	{
		if (!(event.getEntity() instanceof Player player) || player.level().isClientSide
				|| !SurgebindingConfigs.SERVER.DEATH_DISMISSES_SHARDBLADES.get())
		{
			return;
		}
		event.getDrops().removeIf(drop -> dismiss(player, drop.getItem()));
	}

	@SubscribeEvent
	public static void onPlayerTick(PlayerTickEvent.Post event)
	{
		if (!event.getEntity().level().isClientSide)
		{
			tick(event.getEntity());
		}
	}

	@SubscribeEvent
	public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event)
	{
		PENDING.remove(event.getEntity().getUUID());
	}

	private static CompoundTag storedBlades(Player player)
	{
		//the tag is null until the spiritweb first saves, nothing can be stored before then
		return SpiritwebCapability.get(player)
				.filter(cap -> cap.getCompoundTag() != null)
				.map(cap -> CompoundNBTHelper.getOrCreate(cap.getCompoundTag(), "shardblades"))
				.orElse(null);
	}

	//first filled slot, or first empty one
	private static String firstStored(CompoundTag shardblades, boolean filled)
	{
		final int max = SurgebindingConfigs.SERVER.MAX_SHARDBLADES.get();
		for (int i = 0; i < max; i++)
		{
			final String key = String.valueOf(i);
			if (shardblades.contains(key) == filled)
			{
				return key;
			}
		}
		return null;
	}

	private static void bringToHand(Player player, CompoundTag shardblades, String key)
	{
		final ItemStack stack = ItemStack.parseOptional(player.registryAccess(), shardblades.getCompound(key));
		player.setItemInHand(InteractionHand.MAIN_HAND, stack);
		shardblades.remove(key);
		if (stack.getItem() instanceof HonorbladeItem honorblade)
		{
			updateIntrinsicPowers(honorblade, player, false);
		}
	}

	private static void send(Player player, ShardbladeHeartbeatMessage message)
	{
		if (player instanceof ServerPlayer serverPlayer)
		{
			Surgebinding.packetHandler().sendTo(message, serverPlayer);
		}
	}

	private static void updateIntrinsicPowers(HonorbladeItem honorblade, Player player, boolean isStoringHonorblade)
	{
		final Roshar.RadiantOrder radiantOrder = honorblade.radiantOrder;
		//modifier ids are ResourceLocations now, not UUIDs
		final ResourceLocation primaryId = Surgebinding.rl(radiantOrder.getName() + "_primary_honorblade_surge");
		final ResourceLocation secondaryId = Surgebinding.rl(radiantOrder.getName() + "_secondary_honorblade_surge");
		Holder<Attribute> firstSurge = SurgebindingAttributes.SURGEBINDING_ATTRIBUTES.get(radiantOrder.getFirstSurge()).getHolder();
		Holder<Attribute> secondSurge = SurgebindingAttributes.SURGEBINDING_ATTRIBUTES.get(radiantOrder.getSecondSurge()).getHolder();

		if (isStoringHonorblade)
		{
			//then add the power to the spiritweb
			player.getAttribute(firstSurge).addPermanentModifier(new AttributeModifier(primaryId, 5, AttributeModifier.Operation.ADD_VALUE));
			player.getAttribute(secondSurge).addPermanentModifier(new AttributeModifier(secondaryId, 5, AttributeModifier.Operation.ADD_VALUE));
		}
		else
		{
			//otherwise remove, the power will be granted by having the item in hand
			player.getAttribute(firstSurge).removeModifier(primaryId);
			player.getAttribute(secondSurge).removeModifier(secondaryId);
		}
	}
}
