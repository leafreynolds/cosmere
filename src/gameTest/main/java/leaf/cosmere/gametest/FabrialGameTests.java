/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.gametest;

import leaf.cosmere.api.fabrial.IInvestedDevice;
import leaf.cosmere.api.investiture.*;
import leaf.cosmere.common.Cosmere;
import leaf.cosmere.common.datamaps.CosmereDataMaps;
import leaf.cosmere.common.investiture.DeviceSpender;
import leaf.cosmere.common.investiture.ItemInvestitureStore;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Set;
import java.util.UUID;

@GameTestHolder(Cosmere.MODID)
@PrefixGameTestTemplate(false)
public class FabrialGameTests
{
	private static final InvestitureKey STORMLIGHT = InvestitureKey.of(ShardSet.of(Shard.HONOR), Planet.ROSHAR);
	private static final InvestitureKey PRESERVATION = InvestitureKey.of(ShardSet.of(Shard.PRESERVATION), Planet.SCADRIAL);

	//a rosharan device that runs on honor's light, or on anything purified
	private static final IInvestedDevice HONOR_DEVICE = new IInvestedDevice()
	{
		@Override
		public boolean accepts(InvestitureKey key)
		{
			return key.shards().contains(Shard.HONOR) || key.isPurified();
		}

		@Override
		public Set<Planet> planets()
		{
			return Set.of(Planet.ROSHAR);
		}
	};

	@GameTest(template = HarnessGameTests.FLOOR)
	public static void overworldIsScadrial(GameTestHelper helper)
	{
		helper.assertTrue(CosmereDataMaps.getPlanet(helper.getLevel()) == Planet.SCADRIAL, "the overworld should be scadrial, is " + CosmereDataMaps.getPlanet(helper.getLevel()));
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR)
	public static void devicePaysFromWhatItCanUse(GameTestHelper helper)
	{
		IInvestitureStore stormlight = store(STORMLIGHT, 30);
		IInvestitureStore scadrian = store(PRESERVATION, 100);
		IInvestitureStore purified = store(PRESERVATION.purified(), 100);
		IInvestitureStore keyed = store(STORMLIGHT.withIdentity(UUID.randomUUID()), 100);
		DeviceSpender device = new DeviceSpender(helper.getLevel(), helper.absolutePos(new BlockPos(3, 2, 3)), HONOR_DEVICE, List.of(keyed, scadrian, stormlight, purified));

		//a BEU is a BEU, so 30 from the stormlight and 20 from the purified store
		helper.assertTrue(device.pay(50), "device couldn't pay 50");
		helper.assertTrue(stormlight.totalAmount() == 0, "stormlight should be spent first");
		helper.assertTrue(purified.totalAmount() == 80, "expected 20 purified spent, " + (100 - purified.totalAmount()) + " spent");

		//off planet and keyed investiture never move
		helper.assertTrue(scadrian.totalAmount() == 100, "a rosharan device drew scadrian investiture");
		helper.assertTrue(keyed.totalAmount() == 100, "a device with no identity drew keyed investiture");

		//81 is more than the 80 it can use, even with 200 more sitting in stores it can't
		helper.assertFalse(device.pay(81), "paid 81 from 80 usable");
		helper.assertTrue(purified.totalAmount() == 80, "a failed device payment took something");
		helper.succeed();
	}

	private static IInvestitureStore store(InvestitureKey key, long amount)
	{
		ItemInvestitureStore store = new ItemInvestitureStore(new ItemStack(Items.STICK), new IInvestitureBehavior()
		{
			@Override
			public long getInvestitureCapacity(ItemStack stack)
			{
				return 1000;
			}

			@Override
			public boolean acceptsInvestiture(ItemStack stack, InvestitureKey k)
			{
				return true;
			}
		});
		store.insert(key, amount, false);
		return store;
	}
}
