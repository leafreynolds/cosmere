/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.surgebinding.common.eventHandlers;

import leaf.cosmere.api.Manifestations;
import leaf.cosmere.api.investiture.IInvestitureStore;
import leaf.cosmere.api.investiture.InvestitureUnits;
import leaf.cosmere.common.cap.entity.SpiritwebCapability;
import leaf.cosmere.common.items.InvestitureItemBase;
import leaf.cosmere.common.util.TooltipLines;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.capabilities.SurgebindingSpiritwebSubmodule;
import leaf.cosmere.surgebinding.common.gems.Gems;
import leaf.cosmere.surgebinding.common.investiture.Stormlight;
import leaf.cosmere.surgebinding.common.registries.SurgebindingManifestations;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.List;

//gem behaviour lives here rather than on the item,
// so a data map gem from another mod acts the same as ours
@EventBusSubscriber(modid = Surgebinding.MODID)
public class GemEventHandler
{
	@SubscribeEvent
	public static void onPlayerTick(PlayerTickEvent.Post event)
	{
		Player player = event.getEntity();
		if (player.level().isClientSide || !SurgebindingSpiritwebSubmodule.isInHighstorm(player))
		{
			return;
		}
		Inventory inventory = player.getInventory();
		for (int slot = 0; slot < inventory.getContainerSize(); slot++)
		{
			ItemStack stack = inventory.getItem(slot);
			if (Stormlight.chargesInHighstorm(stack))
			{
				Stormlight.fillInHighstorm(stack);
			}
		}
	}

	//get charged when left out in a storm
	@SubscribeEvent
	public static void onEntityTick(EntityTickEvent.Post event)
	{
		if (event.getEntity() instanceof ItemEntity itemEntity
				&& !itemEntity.level().isClientSide
				&& Stormlight.chargesInHighstorm(itemEntity.getItem())
				&& SurgebindingSpiritwebSubmodule.isInHighstorm(itemEntity))
		{
			Stormlight.fillInHighstorm(itemEntity.getItem());
		}
	}

	//a surgebinder draws light from a gem, or puts it back in while crouching
	@SubscribeEvent
	public static void onRightClickItem(PlayerInteractEvent.RightClickItem event)
	{
		ItemStack stack = event.getItemStack();
		Player player = event.getEntity();
		if (!Gems.isGem(stack) || !isSurgebinder(player))
		{
			return;
		}
		event.setCanceled(true);
		event.setCancellationResult(InteractionResult.CONSUME);
		if (player.level().isClientSide)
		{
			return;
		}

		SpiritwebCapability.get(player).ifPresent(spiritweb ->
		{
			SpiritwebCapability data = (SpiritwebCapability) spiritweb;
			SurgebindingSpiritwebSubmodule sb =
					(SurgebindingSpiritwebSubmodule) data.getSubmodule(Manifestations.ManifestationTypes.SURGEBINDING);
			final long held = sb.getStormlight();
			if (!player.isCrouching())
			{
				sb.adjustStormlight(Stormlight.extract(stack, sb.space(), false), true);
			}
			else if (held > 0)
			{
				sb.adjustStormlight(-Stormlight.insert(stack, held, false), true);
			}
		});
	}

	//our gem items show their own charge,
	//this covers other mods' gems
	@SubscribeEvent
	public static void onTooltip(ItemTooltipEvent event)
	{
		ItemStack stack = event.getItemStack();
		if (stack.getItem() instanceof InvestitureItemBase || Gems.fromDataMap(stack) == null)
		{
			return;
		}
		//an empty gem looks like any other stone, same as our own gems
		IInvestitureStore store = Stormlight.store(stack);
		if (store == null || Stormlight.stored(stack) <= 0)
		{
			return;
		}
		String stored = InvestitureUnits.format(Stormlight.stored(stack));
		String capacity = InvestitureUnits.format(store.capacity());
		Component line = Component.translatable("tooltip.surgebinding.gem_stormlight", stored, capacity);
		TooltipLines.add(event, List.of(line.copy().withStyle(ChatFormatting.GRAY)));
	}

	private static boolean isSurgebinder(Player player)
	{
		return SpiritwebCapability.get(player)
				.map(spiritweb -> SurgebindingManifestations.SURGEBINDING_POWERS.values()
						.stream()
						.anyMatch(power -> spiritweb.hasManifestation(power.getManifestation())))
				.orElse(false);
	}
}
