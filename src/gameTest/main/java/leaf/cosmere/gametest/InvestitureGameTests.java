/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.gametest;

import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import leaf.cosmere.api.investiture.*;
import leaf.cosmere.common.Cosmere;
import leaf.cosmere.common.investiture.InvestiturePayments;
import leaf.cosmere.common.investiture.ItemInvestitureStore;
import leaf.cosmere.common.investiture.PlayerSpender;
import leaf.cosmere.common.registry.CosmereDataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

@GameTestHolder(Cosmere.MODID)
@PrefixGameTestTemplate(false)
public class InvestitureGameTests
{
	private static final InvestitureKey STORMLIGHT = InvestitureKey.of(ShardSet.of(Shard.HONOR), Planet.ROSHAR);
	private static final InvestitureKey TOWERLIGHT = InvestitureKey.of(ShardSet.of(Shard.HONOR, Shard.CULTIVATION), Planet.ROSHAR);

	@GameTest(template = HarnessGameTests.FLOOR)
	public static void efficiencyScalesWhatACostTakes(GameTestHelper helper)
	{
		IInvestitureStore wasteful = gem(100);
		helper.assertTrue(InvestiturePayments.pay(withEfficiency(spender(helper, rosharan(), wasteful), 0.5), 10, key -> true), "couldn't pay 10 at half efficiency");
		helper.assertTrue(wasteful.totalAmount() == 80, "half efficiency should take 20 for a cost of 10, took " + (100 - wasteful.totalAmount()));

		IInvestitureStore skilled = gem(100);
		helper.assertTrue(InvestiturePayments.pay(withEfficiency(spender(helper, rosharan(), skilled), 2), 10, key -> true), "couldn't pay 10 at double efficiency");
		helper.assertTrue(skilled.totalAmount() == 95, "double efficiency should take 5 for a cost of 10, took " + (100 - skilled.totalAmount()));

		//all or nothing still holds when efficiency makes the cost too big
		IInvestitureStore short_ = gem(15);
		helper.assertFalse(InvestiturePayments.pay(withEfficiency(spender(helper, rosharan(), short_), 0.5), 10, key -> true), "paid 20 from 15");
		helper.assertTrue(short_.totalAmount() == 15, "a failed payment took something");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR)
	public static void modulesSetAPlayersEfficiency(GameTestHelper helper)
	{
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		PlayerSpender spender = new PlayerSpender(player);
		helper.assertTrue(spender.efficiency(STORMLIGHT) == 1, "a player should start at full efficiency");

		Consumer<InvestitureEfficiencyEvent> radiant = event ->
		{
			if (event.getKey().equals(STORMLIGHT))
			{
				event.scale(1.5);
			}
		};
		NeoForge.EVENT_BUS.addListener(radiant);
		try
		{
			helper.assertTrue(spender.efficiency(STORMLIGHT) == 1.5, "a module's scale didn't reach the player");
			helper.assertTrue(spender.efficiency(TOWERLIGHT) == 1, "a stormlight scale changed towerlight");
		}
		finally
		{
			NeoForge.EVENT_BUS.unregister(radiant);
		}
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR)
	public static void adonalsiumIsEveryShard(GameTestHelper helper)
	{
		for (Shard shard : Shard.values())
		{
			helper.assertTrue(ShardSet.ADONALSIUM.containsAll(ShardSet.of(shard)), "adonalsium is missing " + shard.getSerializedName());
		}
		helper.assertTrue(ShardSet.ADONALSIUM.containsAll(ShardSet.HARMONY) && ShardSet.ADONALSIUM.containsAll(ShardSet.RETRIBUTION), "adonalsium is missing a merged shard");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR)
	public static void shardSetsSaveAsNames(GameTestHelper helper)
	{
		JsonElement saved = ShardSet.CODEC.encodeStart(JsonOps.INSTANCE, ShardSet.HARMONY).getOrThrow();
		helper.assertTrue(saved.toString().equals("[\"preservation\",\"ruin\"]"), "harmony should save as its shard names, saved " + saved);
		helper.assertTrue(ShardSet.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow().equals(ShardSet.HARMONY), "harmony didn't load back from its names");

		JsonElement none = ShardSet.CODEC.encodeStart(JsonOps.INSTANCE, ShardSet.NONE).getOrThrow();
		helper.assertTrue(ShardSet.CODEC.parse(JsonOps.INSTANCE, none).getOrThrow().isEmpty(), "no shards didn't load back empty");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR)
	public static void paymentIsAllOrNothing(GameTestHelper helper)
	{
		IInvestitureStore first = gem(30);
		IInvestitureStore second = gem(40);
		ISpender spender = spender(helper, rosharan(), first, second);

		//not enough across both stores, so nothing moves
		helper.assertFalse(InvestiturePayments.pay(spender, 100, key -> true), "paid 100 from 70");
		helper.assertTrue(first.totalAmount() == 30 && second.totalAmount() == 40, "a failed payment took something");

		//enough across both, paid in reach order
		helper.assertTrue(InvestiturePayments.pay(spender, 60, key -> true), "couldn't pay 60 from 70");
		helper.assertTrue(first.totalAmount() == 0 && second.totalAmount() == 10, "expected 0 and 10 left, got " + first.totalAmount() + " and " + second.totalAmount());
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR)
	public static void spenderMustBeAbleToAccess(GameTestHelper helper)
	{
		//someone else's charge, on a planet we aren't connected to
		IInvestitureStore keyed = gem(STORMLIGHT.withIdentity(UUID.randomUUID()), 50);
		helper.assertFalse(InvestiturePayments.pay(spender(helper, rosharan(), keyed), 10, key -> true), "paid from another person's charge");

		IInvestitureStore offworld = gem(STORMLIGHT, 50);
		helper.assertFalse(InvestiturePayments.pay(spender(helper, new AccessList(), offworld), 10, key -> true), "paid with no connection to Roshar");

		//purified investiture works for anyone, anywhere
		IInvestitureStore purified = gem(STORMLIGHT.purified(), 50);
		helper.assertTrue(InvestiturePayments.pay(spender(helper, new AccessList(), purified), 10, key -> true), "couldn't pay from purified investiture");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR)
	public static void blendsPayForTheirShards(GameTestHelper helper)
	{
		//a device built for honor runs on towerlight
		IInvestitureStore towerlight = gem(TOWERLIGHT, 50);
		ShardSet needs = ShardSet.of(Shard.HONOR);
		helper.assertTrue(InvestiturePayments.pay(spender(helper, rosharan(), towerlight), 10, key -> key.shards().containsAll(needs)), "honor device refused towerlight");

		ShardSet odium = ShardSet.of(Shard.ODIUM);
		helper.assertFalse(InvestiturePayments.pay(spender(helper, rosharan(), towerlight), 10, key -> key.shards().containsAll(odium)), "odium device ran on towerlight");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR)
	public static void paymentFiresSpentEvent(GameTestHelper helper)
	{
		AtomicLong heard = new AtomicLong();
		Consumer<InvestitureSpentEvent> listener = event -> heard.addAndGet(event.getTotalSpent());
		NeoForge.EVENT_BUS.addListener(listener);
		try
		{
			InvestiturePayments.pay(spender(helper, rosharan(), gem(50)), 20, key -> true);
		}
		finally
		{
			NeoForge.EVENT_BUS.unregister(listener);
		}
		helper.assertTrue(heard.get() == 20, "spent event heard " + heard.get() + ", expected 20");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR)
	public static void itemStoreKeepsItsLimits(GameTestHelper helper)
	{
		ItemStack stack = new ItemStack(Items.STICK);
		ItemInvestitureStore store = new ItemInvestitureStore(stack, rules(100, 1));

		helper.assertTrue(store.insert(STORMLIGHT, 150, false) == 100, "store went past its capacity");
		helper.assertTrue(store.insert(TOWERLIGHT, 1, false) == 0, "one-kind store took a second kind");

		helper.assertTrue(store.extract(STORMLIGHT, 100, false) == 100, "couldn't take everything back out");
		helper.assertFalse(stack.has(CosmereDataComponents.STORED_INVESTITURE.get()), "an empty store left its component behind");

		//once empty, the slot is free for another kind
		helper.assertTrue(store.insert(TOWERLIGHT, 10, false) == 10, "emptied store refused a new kind");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR)
	public static void smallBeuCostsSurviveRounding(GameTestHelper helper)
	{
		//the smallest costs on the balance sheet, a sand hover tick and an illumination tick
		helper.assertTrue(InvestitureUnits.fromBeu(0.002) == 20, "0.002 BEU should be 20 pieces, got " + InvestitureUnits.fromBeu(0.002));
		helper.assertTrue(InvestitureUnits.fromBeu(0.004) * 250 == InvestitureUnits.fromBeu(1), "250 illumination ticks should cost exactly 1 BEU");
		helper.assertTrue(InvestitureUnits.format(InvestitureUnits.fromBeu(80)).equals("80"), "80 BEU should show as 80, showed " + InvestitureUnits.format(InvestitureUnits.fromBeu(80)));
		helper.assertTrue(InvestitureUnits.format(InvestitureUnits.fromBeu(717.597)).equals("717"),
				"tooltips should round down to whole BEU");
		helper.assertTrue(InvestitureUnits.format(InvestitureUnits.fromBeu(0.05)).equals("<1"),
				"a sand layer should show as <1 BEU");
		helper.assertTrue(InvestitureUnits.format(0).equals("0"), "empty should show as 0");
		helper.succeed();
	}

	private static ISpender withEfficiency(ISpender inner, double efficiency)
	{
		return new ISpender()
		{
			@Override
			public AccessList access()
			{
				return inner.access();
			}

			@Override
			public List<IInvestitureStore> reachableStores()
			{
				return inner.reachableStores();
			}

			@Override
			public Level level()
			{
				return inner.level();
			}

			@Override
			public Vec3 position()
			{
				return inner.position();
			}

			@Override
			public double efficiency(InvestitureKey key)
			{
				return efficiency;
			}
		};
	}

	private static AccessList rosharan()
	{
		return new AccessList().addPlanet(Planet.ROSHAR);
	}

	private static IInvestitureStore gem(long amount)
	{
		return gem(STORMLIGHT, amount);
	}

	private static IInvestitureStore gem(InvestitureKey key, long amount)
	{
		ItemInvestitureStore store = new ItemInvestitureStore(new ItemStack(Items.STICK), rules(1000, 1));
		store.insert(key, amount, false);
		return store;
	}

	private static IInvestitureBehavior rules(long capacity, int kinds)
	{
		return new IInvestitureBehavior()
		{
			@Override
			public long getInvestitureCapacity(ItemStack stack)
			{
				return capacity;
			}

			@Override
			public boolean acceptsInvestiture(ItemStack stack, InvestitureKey key)
			{
				return true;
			}

			@Override
			public int getMaxInvestitureKinds(ItemStack stack)
			{
				return kinds;
			}
		};
	}

	private static ISpender spender(GameTestHelper helper, AccessList access, IInvestitureStore... stores)
	{
		return new ISpender()
		{
			@Override
			public AccessList access()
			{
				return access;
			}

			@Override
			public List<IInvestitureStore> reachableStores()
			{
				return List.of(stores);
			}

			@Override
			public Level level()
			{
				return helper.getLevel();
			}

			@Override
			public Vec3 position()
			{
				return Vec3.atCenterOf(helper.absolutePos(new net.minecraft.core.BlockPos(3, 2, 3)));
			}
		};
	}
}
