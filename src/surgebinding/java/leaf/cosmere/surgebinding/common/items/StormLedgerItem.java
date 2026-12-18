package leaf.cosmere.surgebinding.common.items;

import leaf.cosmere.common.properties.PropTypes;
import leaf.cosmere.surgebinding.client.gui.StormLedgerScreen;
import leaf.cosmere.surgebinding.common.capabilities.world.IRoshar;
import leaf.cosmere.surgebinding.common.capabilities.world.RosharCapability;
import leaf.cosmere.surgebinding.common.highstorm.HighstormSchedule;
import leaf.cosmere.surgebinding.common.highstorm.Lap;
import leaf.cosmere.surgebinding.common.highstorm.StormLog;
import leaf.cosmere.surgebinding.common.highstorm.StormSample;
import leaf.cosmere.surgebinding.common.registries.SurgebindingDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Optional;

//players can shift-use to log a storm,
// getting more accurate over time the more they log
public class StormLedgerItem extends Item
{
	public static final String KEY = "gui.surgebinding.storm_ledger.";

	//loggable while a storm is visible on the client hopefully.
	public static final double SIGHT = 12000;

	public StormLedgerItem()
	{
		super(PropTypes.Items.ONE.get());
	}

	public static StormLog log(ItemStack stack)
	{
		return stack.getOrDefault(SurgebindingDataComponents.STORM_LOG.get(), StormLog.EMPTY);
	}

	public static Optional<Sighting> sighting(HighstormSchedule schedule, double day, int x, int z)
	{
		final StormSample sample = schedule.sample(day, x);
		Lap lap = sample.lap();
		if (lap == null)
		{
			final double wallX = schedule.wallX(day);
			final double ahead = wallX - x;
			if (Double.isNaN(wallX) || ahead < 0 || ahead > SIGHT)
			{
				return Optional.empty();
			}
			lap = schedule.lapAt(day);
		}
		final double arrival = schedule.stormArrival(lap, x);
		if (arrival == Double.POSITIVE_INFINITY)
		{
			return Optional.empty();
		}
		return Optional.of(new Sighting(lap, new StormLog.Entry(arrival, x, z)));
	}

	public record Sighting(Lap lap, StormLog.Entry entry)
	{
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand)
	{
		final ItemStack stack = player.getItemInHand(hand);
		if (!player.isShiftKeyDown())
		{
			if (level.isClientSide)
			{
				StormLedgerScreen.open(stack);
			}
			return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
		}
		if (!level.isClientSide)
		{
			player.displayClientMessage(Component.translatable(KEY + logStorm(level, player, stack)), true);
		}
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}

	private static String logStorm(Level level, Player player, ItemStack stack)
	{
		final IRoshar roshar = RosharCapability.get(level).orElse(null);
		final HighstormSchedule schedule = roshar == null ? null : roshar.schedule();
		if (schedule == null)
		{
			return "no_storm";
		}
		final BlockPos pos = player.blockPosition();
		final Optional<Sighting> seen = sighting(schedule, roshar.rosharDay(), pos.getX(), pos.getZ());
		if (seen.isEmpty())
		{
			return "no_storm";
		}
		final StormLog log = log(stack);
		if (log.hasSince(seen.get().lap().start()))
		{
			return "already_logged";
		}
		stack.set(SurgebindingDataComponents.STORM_LOG.get(), log.with(seen.get().entry()));
		return "storm_logged";
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag)
	{
		tooltip.add(Component.translatable(KEY + "logged", log(stack).size())
				.withStyle(ChatFormatting.GRAY));
		tooltip.add(Component.translatable(KEY + "how_to_log").withStyle(ChatFormatting.DARK_GRAY));
	}
}
