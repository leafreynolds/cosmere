/*
 * File created ~ 22 - 8 - 2026 ~ Leaf
 */

package leaf.cosmere.hemalurgy.client;

import leaf.cosmere.api.Metals;
import leaf.cosmere.api.text.TextHelper;
import leaf.cosmere.hemalurgy.common.Hemalurgy;
import leaf.cosmere.hemalurgy.common.capabilities.HemalurgyItemCapabilities;
import leaf.cosmere.hemalurgy.common.items.HemalurgicSpikeItem;
import leaf.cosmere.hemalurgy.common.items.IHemalurgicInfo;
import leaf.cosmere.common.util.TooltipLines;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.ArrayList;
import java.util.List;

//an event, not appendHoverText, so data-map spikes get the tooltip too
@EventBusSubscriber(modid = Hemalurgy.MODID, value = Dist.CLIENT)
public class HemalurgySpikeTooltipHandler
{
	@SubscribeEvent
	public static void onItemTooltip(ItemTooltipEvent event)
	{
		final ItemStack stack = event.getItemStack();
		final IHemalurgicInfo spike = HemalurgyItemCapabilities.getSpike(stack);
		if (spike == null)
		{
			return;
		}

		final List<Component> lines = new ArrayList<>();

		//name the spike type on items that aren't spike items
		if (!(stack.getItem() instanceof HemalurgicSpikeItem))
		{
			final Metals.MetalType metalType = spike.getSpikeMetalType(stack);
			if (metalType != null)
			{
				String spikeName = "item." + Hemalurgy.MODID + "." + metalType.getName() + "_spike";
				lines.add(TextHelper.createTranslatedText(spikeName).withStyle(ChatFormatting.DARK_RED));
			}
		}

		//stolen powers show their strength, not BEU
		spike.addInvestitureInformation(stack, lines);
		TooltipLines.add(event, lines);
	}
}
