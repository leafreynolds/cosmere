/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.common.cap.item;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.ItemCapability;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;

//data maps can turn any item into a metalmind, spike or gem, but caps register before datapacks load
//so modules add a factory here, and each item gets one provider per capability that asks them in turn.
//item caps aren't cached, so /reload is picked up straight away
public final class DataMapItemCapabilities
{
	private record Factory<T>(Predicate<Item> appliesTo, Function<ItemStack, T> make)
	{
	}

	private static final Map<ItemCapability<?, Void>, List<Factory<?>>> FACTORIES = new LinkedHashMap<>();
	private static boolean registered;

	private DataMapItemCapabilities()
	{
	}

	//call from a module's constructor, the capability event runs after every mod is built
	//make returns null for stacks that aren't in the data map
	//synchronized since neoforge builds mods on parallel threads
	public static synchronized <T> void add(ItemCapability<T, Void> capability, Predicate<Item> appliesTo, Function<ItemStack, T> make)
	{
		if (registered)
		{
			throw new IllegalStateException("data map capability added after capabilities were registered: " + capability.name());
		}
		FACTORIES.computeIfAbsent(capability, c -> new ArrayList<>()).add(new Factory<>(appliesTo, make));
	}

	public static synchronized void register(RegisterCapabilitiesEvent event)
	{
		registered = true;
		FACTORIES.forEach((capability, factories) -> registerFor(event, capability, factories));
	}

	@SuppressWarnings("unchecked")
	private static <T> void registerFor(RegisterCapabilitiesEvent event, ItemCapability<?, Void> capability, List<Factory<?>> factories)
	{
		ItemCapability<T, Void> typed = (ItemCapability<T, Void>) capability;
		for (Item item : BuiltInRegistries.ITEM)
		{
			List<Function<ItemStack, T>> makers = new ArrayList<>();
			for (Factory<?> factory : factories)
			{
				if (factory.appliesTo().test(item))
				{
					makers.add(((Factory<T>) factory).make());
				}
			}
			if (makers.isEmpty())
			{
				continue;
			}

			event.registerItem(typed, (stack, context) -> firstMade(makers, stack), item);
		}
	}

	@Nullable
	private static <T> T firstMade(List<Function<ItemStack, T>> makers, ItemStack stack)
	{
		for (Function<ItemStack, T> make : makers)
		{
			T made = make.apply(stack);
			if (made != null)
			{
				return made;
			}
		}
		return null;
	}
}
