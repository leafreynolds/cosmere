/*
 * File updated ~ 29 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.feruchemy.client.utils;

import leaf.cosmere.api.CosmereAPI;
import leaf.cosmere.api.IHasMetalType;
import leaf.cosmere.api.Metals;
import leaf.cosmere.api.investiture.IInvestitureStore;
import leaf.cosmere.api.investiture.InvestitureUnits;
import leaf.cosmere.api.investiture.StoredInvestiture;
import leaf.cosmere.common.cap.item.CosmereItemCapabilities;
import leaf.cosmere.common.datamaps.CosmereDataMaps;
import leaf.cosmere.common.datamaps.MetalmindProperties;
import leaf.cosmere.common.investiture.FeruchemyCharge;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler;
import top.theillusivec4.curios.api.type.inventory.IDynamicStackHandler;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

public class FeruchemyChargeThread implements Runnable
{
	private static final Lock lock = new ReentrantLock();
	private static FeruchemyChargeThread INSTANCE;
	private static final EnumMap<Metals.MetalType, Double> feruchemyChargeMap = new EnumMap<>(Metals.MetalType.class);
	private static final EnumMap<Metals.MetalType, Double> feruchemyMaxChargeMap = new EnumMap<>(Metals.MetalType.class);
	static Thread t;
	static boolean isStopping = false;

	public static FeruchemyChargeThread getInstance()
	{
		if (INSTANCE == null)
		{
			INSTANCE = new FeruchemyChargeThread();
		}

		return INSTANCE;
	}

	public EnumMap<Metals.MetalType, Double> getCharges()
	{
		EnumMap<Metals.MetalType, Double> retVal = new EnumMap<>(Metals.MetalType.class);
		if (lock.tryLock())
		{
			try
			{
				retVal.putAll(feruchemyChargeMap);
			}
			finally
			{
				lock.unlock();
			}
		}
		return retVal;
	}

	public EnumMap<Metals.MetalType, Double> getMaximumCharges()
	{
		EnumMap<Metals.MetalType, Double> retVal = new EnumMap<>(Metals.MetalType.class);
		if (lock.tryLock())
		{
			try
			{
				retVal.putAll(feruchemyMaxChargeMap);
			}
			finally
			{
				lock.unlock();
			}
		}

		return retVal;
	}

	public void start()
	{
		if (t == null || isStopping)
		{
			CosmereAPI.logger.info("Feruchemy thread started");
			t = new Thread(this, "feruchemy_enumerator_thread");
			isStopping = false;
			t.start();
		}
	}

	public void stop()
	{
		if (t != null && !isStopping)
		{
			isStopping = true;
		}
	}

	@Override
	public void run()
	{
		Minecraft mc = Minecraft.getInstance();

		// hashmap to keep track of each metal's f-charge in the inventory
		final EnumMap<Metals.MetalType, Double> metalmindCharges = new EnumMap<>(Metals.MetalType.class);
		final EnumMap<Metals.MetalType, Double> metalmindMaxCharges = new EnumMap<>(Metals.MetalType.class);

		while (!isStopping)
		{
			try
			{
				// no serverside action, unloaded levels, or non-existent players allowed >:(
				if (mc.level == null || mc.player == null || !mc.level.isClientSide)
				{
					break;
				}

				if (mc.player.tickCount % 2 != 0)   // only run on even ticks
				{
					try
					{
						Thread.sleep(50);       // 20 ticks per 1000ms, 1000/20 = 50, rest for 1 tick
					}
					catch (Exception e)
					{
						e.printStackTrace();
					}
					continue;
				}

				metalmindCharges.clear();
				metalmindMaxCharges.clear();

				// all inventory and curio metalminds are counted
				for (ItemStack stack : mc.player.getInventory().items)
				{
					addCharge(stack, metalmindCharges, metalmindMaxCharges);
				}
				CuriosApi.getCuriosInventory(mc.player).ifPresent(handler ->
				{
					for (ICurioStacksHandler stacksHandler : handler.getCurios().values())
					{
						final IDynamicStackHandler stacks = stacksHandler.getStacks();
						for (int i = 0; i < stacks.getSlots(); i++)
						{
							addCharge(stacks.getStackInSlot(i), metalmindCharges, metalmindMaxCharges);
						}
					}
				});

				CuriosApi.getCuriosInventory(mc.player)
						.map(mapper ->
						{

							return true;
						});

				if (lock.tryLock())
				{
					try
					{
						feruchemyChargeMap.clear();
						feruchemyChargeMap.putAll(metalmindCharges);

						feruchemyMaxChargeMap.clear();
						feruchemyMaxChargeMap.putAll(metalmindMaxCharges);
					}
					finally
					{
						lock.unlock();
					}
				}
			}
			catch (Exception e)
			{
				CosmereAPI.logger.warn(Arrays.toString(e.getStackTrace()));
			}
		}
		stop();
	}

	//adds a store's feruchemical charge and capacity to its metal's total
	private static void addCharge(ItemStack stack, Map<Metals.MetalType, Double> metalmindCharges, Map<Metals.MetalType, Double> metalmindMaxCharges)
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
		metalmindCharges.merge(metalType, InvestitureUnits.toBeu(units), Double::sum);
		metalmindMaxCharges.merge(metalType, InvestitureUnits.toBeu(store.capacity()), Double::sum);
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
