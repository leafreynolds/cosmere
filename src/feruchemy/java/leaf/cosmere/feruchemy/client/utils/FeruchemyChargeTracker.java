package leaf.cosmere.feruchemy.client.utils;

import leaf.cosmere.api.IHasMetalType;
import leaf.cosmere.api.Metals;
import leaf.cosmere.api.investiture.IInvestitureStore;
import leaf.cosmere.api.investiture.InvestitureUnits;
import leaf.cosmere.api.investiture.StoredInvestiture;
import leaf.cosmere.common.cap.item.CosmereItemCapabilities;
import leaf.cosmere.common.datamaps.CosmereDataMaps;
import leaf.cosmere.common.datamaps.MetalmindProperties;
import leaf.cosmere.common.investiture.FeruchemyCharge;
import leaf.cosmere.feruchemy.common.Feruchemy;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler;
import top.theillusivec4.curios.api.type.inventory.IDynamicStackHandler;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

//totals metalmind charge across inventory and curios, rescanning only when a stack changes
@EventBusSubscriber(modid = Feruchemy.MODID, value = Dist.CLIENT)
public final class FeruchemyChargeTracker
{
	//rescan anyway in case a stack changed in place
	private static final int SAFETY_RESCAN_TICKS = 20;

	private static final EnumMap<Metals.MetalType, Double> charges = new EnumMap<>(Metals.MetalType.class);
	private static final EnumMap<Metals.MetalType, Double> maxCharges = new EnumMap<>(Metals.MetalType.class);
	//stacks seen last tick, compared by reference
	private static final List<ItemStack> seen = new ArrayList<>();
	private static final List<ItemStack> current = new ArrayList<>();
	private static int sinceScan;

	private FeruchemyChargeTracker()
	{
	}

	public static Map<Metals.MetalType, Double> getCharges()
	{
		return charges;
	}

	public static Map<Metals.MetalType, Double> getMaximumCharges()
	{
		return maxCharges;
	}

	@SubscribeEvent
	public static void onClientTick(ClientTickEvent.Post event)
	{
		final LocalPlayer player = Minecraft.getInstance().player;
		if (player == null)
		{
			if (!seen.isEmpty() || !charges.isEmpty())
			{
				seen.clear();
				charges.clear();
				maxCharges.clear();
			}
			return;
		}

		current.clear();
		current.addAll(player.getInventory().items);
		CuriosApi.getCuriosInventory(player).ifPresent(handler ->
		{
			for (ICurioStacksHandler stacksHandler : handler.getCurios().values())
			{
				final IDynamicStackHandler stacks = stacksHandler.getStacks();
				for (int i = 0; i < stacks.getSlots(); i++)
				{
					current.add(stacks.getStackInSlot(i));
				}
			}
		});

		if (++sinceScan < SAFETY_RESCAN_TICKS && sameStacks())
		{
			return;
		}
		sinceScan = 0;
		seen.clear();
		seen.addAll(current);
		charges.clear();
		maxCharges.clear();
		for (ItemStack stack : current)
		{
			addCharge(stack);
		}
	}

	//server updates always arrive as new stack objects
	private static boolean sameStacks()
	{
		if (seen.size() != current.size())
		{
			return false;
		}
		for (int i = 0; i < current.size(); i++)
		{
			if (seen.get(i) != current.get(i))
			{
				return false;
			}
		}
		return true;
	}

	//adds a store's feruchemical charge and capacity to its metal's total
	private static void addCharge(ItemStack stack)
	{
		final IInvestitureStore store = CosmereItemCapabilities.getInvestitureStore(stack);
		final Metals.MetalType metalType = metalOf(stack);
		if (store == null || metalType == null)
		{
			return;
		}

		long units = 0;
		for (StoredInvestiture stored : store.contents())
		{
			if (FeruchemyCharge.isChargeFor(stored.key(), metalType))
			{
				units += stored.amount();
			}
		}
		charges.merge(metalType, InvestitureUnits.toBeu(units), Double::sum);
		maxCharges.merge(metalType, InvestitureUnits.toBeu(store.capacity()), Double::sum);
	}

	private static Metals.MetalType metalOf(ItemStack stack)
	{
		if (stack.getItem() instanceof IHasMetalType hasMetalType)
		{
			return hasMetalType.getMetalType();
		}
		MetalmindProperties properties = CosmereDataMaps.getMetalmindProperties(stack.getItem());
		return properties != null ? properties.metal() : null;
	}
}
