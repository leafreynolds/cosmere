/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.common.util;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.List;

//lines added from the tooltip event, placed where an item's own hover text would go
public final class TooltipLines
{
	private TooltipLines()
	{
	}

	//the event runs after vanilla adds the item id and component count, so go above them
	public static void add(ItemTooltipEvent event, List<Component> lines)
	{
		List<Component> tooltip = event.getToolTip();
		tooltip.addAll(insertAt(event, tooltip), lines);
	}

	private static int insertAt(ItemTooltipEvent event, List<Component> tooltip)
	{
		if (event.getFlags().isAdvanced())
		{
			String id = BuiltInRegistries.ITEM.getKey(event.getItemStack().getItem()).toString();
			for (int i = 1; i < tooltip.size(); i++)
			{
				if (tooltip.get(i).getString().equals(id))
				{
					return i;
				}
			}
		}
		return tooltip.size();
	}
}
