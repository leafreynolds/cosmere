package leaf.cosmere.surgebinding.common.commands.subcommands;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import leaf.cosmere.surgebinding.common.capabilities.world.IRoshar;
import leaf.cosmere.surgebinding.common.capabilities.world.RosharCapability;
import leaf.cosmere.surgebinding.common.highstorm.HighstormSchedule;
import leaf.cosmere.surgebinding.common.highstorm.Lap;
import leaf.cosmere.surgebinding.common.highstorm.RosharTime;
import leaf.cosmere.surgebinding.common.highstorm.StormSample;
import leaf.cosmere.surgebinding.common.network.packets.SyncHighstormMessage;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.OptionalDouble;

public class StormCommand
{
	//time to watch it arrive
	private static final double LEAD_DAYS = 600.0 / RosharTime.TICKS_PER_DAY;
	private static final int UPCOMING = 5;
	//the tail is just leaving you, one tick so rounding can't leave you inside
	public static final double AFTER_DAYS = 1.0 / RosharTime.TICKS_PER_DAY;
	//a third of the way through, deep in the body behind the wall
	private static final double MIDDLE = 1.0 / 3.0;
	//a hundred roshar years
	private static final double MAX_SHIFT = 50000;

	public static ArgumentBuilder<CommandSourceStack, ?> register(CommandDispatcher<CommandSourceStack> dispatcher)
	{
		return Commands.literal("storm")
				.requires(context -> context.hasPermission(2))
				.then(Commands.literal("info")
						.executes(StormCommand::info))
				.then(Commands.literal("now")
						.executes(StormCommand::now))
				.then(Commands.literal("middle")
						.executes(context -> into(context, MIDDLE, 0, "middle")))
				.then(Commands.literal("after")
						.executes(context -> into(context, 1, AFTER_DAYS, "after")))
				.then(Commands.literal("shift")
						.then(Commands.argument("days", DoubleArgumentType.doubleArg(-MAX_SHIFT, MAX_SHIFT))
								.executes(StormCommand::shift)));
	}

	private static String day(double t)
	{
		return String.format("%.2f", t);
	}

	private static int info(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
	{
		final ServerPlayer player = context.getSource().getPlayerOrException();
		final IRoshar roshar = RosharCapability.get(player.serverLevel()).orElse(null);
		final HighstormSchedule schedule = roshar == null ? null : roshar.schedule();
		if (schedule == null)
		{
			context.getSource().sendFailure(Component.translatable("command.surgebinding.storm.not_roshar"));
			return 0;
		}
		final double t = roshar.rosharDay();
		final double dayOfYear = ((t % RosharTime.DAYS_PER_YEAR) + RosharTime.DAYS_PER_YEAR) % RosharTime.DAYS_PER_YEAR;
		final int year = (int) Math.floor(t / RosharTime.DAYS_PER_YEAR) + 1;
		final StormSample here = roshar.stormAt(player.blockPosition());
		context.getSource().sendSuccess(() -> Component.translatable("command.surgebinding.storm.info",
				year,
				day(dayOfYear),
				Component.translatable("gui.surgebinding.storm_ledger.season." + schedule.seasonKey(t)),
				here.phase().name().toLowerCase(),
				String.format("%.2f", roshar.intensity(player.blockPosition()))), false);

		//next arrivals at the player's x
		double from = t;
		for (int i = 0; i < UPCOMING; i++)
		{
			final OptionalDouble next = schedule.nextArrival(from, player.getBlockX());
			if (next.isEmpty())
			{
				break;
			}
			final double at = next.getAsDouble();
			final Lap lap = schedule.lapAt(at);
			context.getSource().sendSuccess(() -> Component.translatable("command.surgebinding.storm.arrival",
					day(at),
					day(at - t),
					String.format("%.1f", lap.hours())), false);
			from = at + 1e-6;
		}
		return 1;
	}

	private static int now(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
	{
		final ServerPlayer player = context.getSource().getPlayerOrException();
		final ServerLevel level = player.serverLevel();
		final IRoshar roshar = RosharCapability.get(level).orElse(null);
		final HighstormSchedule schedule = roshar == null ? null : roshar.schedule();
		if (schedule == null)
		{
			context.getSource().sendFailure(Component.translatable("command.surgebinding.storm.not_roshar"));
			return 0;
		}
		final double t = roshar.rosharDay();
		final OptionalDouble next = schedule.nextArrival(t + LEAD_DAYS, player.getBlockX());
		if (next.isEmpty())
		{
			context.getSource().sendFailure(Component.translatable("command.surgebinding.storm.none"));
			return 0;
		}
		roshar.shiftStorm(next.getAsDouble() - t - LEAD_DAYS);
		SyncHighstormMessage.sendToAll(level);
		context.getSource().sendSuccess(() -> Component.translatable("command.surgebinding.storm.now"), true);
		return 1;
	}

	//moves the next storm so the player stands this far through it, plus some days
	private static int into(CommandContext<CommandSourceStack> context, double through, double extraDays, String key)
			throws CommandSyntaxException
	{
		final ServerPlayer player = context.getSource().getPlayerOrException();
		final ServerLevel level = player.serverLevel();
		final IRoshar roshar = RosharCapability.get(level).orElse(null);
		final HighstormSchedule schedule = roshar == null ? null : roshar.schedule();
		if (schedule == null)
		{
			context.getSource().sendFailure(Component.translatable("command.surgebinding.storm.not_roshar"));
			return 0;
		}
		final OptionalDouble shift = shiftInto(schedule, roshar.rosharDay(), player.getBlockX(), through, extraDays);
		if (shift.isEmpty())
		{
			context.getSource().sendFailure(Component.translatable("command.surgebinding.storm.none"));
			return 0;
		}
		roshar.shiftStorm(shift.getAsDouble());
		SyncHighstormMessage.sendToAll(level);
		context.getSource().sendSuccess(() -> Component.translatable("command.surgebinding.storm." + key), true);
		return 1;
	}

	//days to shift so the next storm at x is this far through passing, plus some days
	public static OptionalDouble shiftInto(HighstormSchedule schedule, double t, int x, double through, double extraDays)
	{
		final OptionalDouble next = schedule.nextArrival(t, x);
		if (next.isEmpty())
		{
			return OptionalDouble.empty();
		}
		final double arrival = next.getAsDouble();
		return OptionalDouble.of(arrival + schedule.lapAt(arrival).days() * through + extraDays - t);
	}

	private static int shift(CommandContext<CommandSourceStack> context)
	{
		final ServerLevel level = context.getSource().getLevel();
		final IRoshar roshar = RosharCapability.get(level).orElse(null);
		if (roshar == null)
		{
			context.getSource().sendFailure(Component.translatable("command.surgebinding.storm.not_roshar"));
			return 0;
		}
		final double days = DoubleArgumentType.getDouble(context, "days");
		roshar.shiftStorm(days);
		SyncHighstormMessage.sendToAll(level);
		context.getSource().sendSuccess(() -> Component.translatable("command.surgebinding.storm.shift", days), true);
		return 1;
	}
}
