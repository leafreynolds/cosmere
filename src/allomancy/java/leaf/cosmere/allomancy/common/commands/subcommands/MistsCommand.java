package leaf.cosmere.allomancy.common.commands.subcommands;

import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import leaf.cosmere.allomancy.common.capabilities.world.IScadrial;
import leaf.cosmere.allomancy.common.capabilities.world.ScadrialCapability;
import leaf.cosmere.allomancy.common.config.AllomancyConfigs;
import leaf.cosmere.allomancy.common.mists.MistOverride;
import leaf.cosmere.allomancy.common.mists.MistSchedule;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

public class MistsCommand
{
	private static final int NEXT_NIGHTS = 5;
	//nights to search
	private static final int SEARCH_LIMIT = 2000;

	public static ArgumentBuilder<CommandSourceStack, ?> register()
	{
		return Commands.literal("mists")
				.requires(source -> source.hasPermission(2))
				.then(Commands.literal("status").executes(MistsCommand::status))
				.then(Commands.literal("on").executes(context -> set(context, MistOverride.ON)))
				.then(Commands.literal("off").executes(context -> set(context, MistOverride.OFF)))
				.then(Commands.literal("clear").executes(context -> set(context, MistOverride.NONE)));
	}

	private static IScadrial scadrial(CommandContext<CommandSourceStack> context)
	{
		return ScadrialCapability.get(context.getSource().getServer().overworld()).orElse(null);
	}

	private static int set(CommandContext<CommandSourceStack> context, MistOverride override)
	{
		IScadrial scadrial = scadrial(context);
		if (scadrial == null)
		{
			context.getSource().sendFailure(Component.translatable("command.allomancy.mists.unavailable"));
			return 0;
		}
		scadrial.setOverride(override);
		context.getSource().sendSuccess(
				() -> Component.translatable("command.allomancy.mists.set." + override.name().toLowerCase()),
				true);
		return 1;
	}

	private static int status(CommandContext<CommandSourceStack> context)
	{
		CommandSourceStack source = context.getSource();
		IScadrial scadrial = scadrial(context);
		MistSchedule schedule = scadrial == null ? null : scadrial.schedule();
		if (schedule == null)
		{
			source.sendFailure(Component.translatable("command.allomancy.mists.unavailable"));
			return 0;
		}

		long dayTime = source.getServer().overworld().getDayTime();
		long tonight = MistSchedule.nightOf(dayTime);
		boolean enabled = AllomancyConfigs.SERVER.MISTS_ENABLED.get();
		float now = scadrial.strengthNow();
		//sight follows the night only
		float strength = enabled ? schedule.nightStrength(tonight, scadrial.override()) : 0F;
		float sight = MistSchedule.sightBlocks(
				strength,
				AllomancyConfigs.SERVER.SIGHT_THICKEST.get(),
				AllomancyConfigs.SERVER.SIGHT_THINNEST.get());

		source.sendSuccess(() -> Component.translatable(
				"command.allomancy.mists.status.enabled",
				Component.translatable("command.allomancy.mists.state."
						+ AllomancyConfigs.SERVER.MISTS_ENABLED.get())), false);
		source.sendSuccess(() -> Component.translatable(
				"command.allomancy.mists.status.now",
				String.format("%.2f", strength),
				strength > 0F ? String.format("%.0f", sight) : "-"), false);
		source.sendSuccess(() -> Component.translatable(
				"command.allomancy.mists.status.current",
				String.format("%.2f", now)), false);
		source.sendSuccess(() -> Component.translatable(
				"command.allomancy.mists.status.override", scadrial.override().name()), false);

		int listed = 0;
		for (long night = tonight; night < tonight + SEARCH_LIMIT && listed < NEXT_NIGHTS; night++)
		{
			float nightStrength = schedule.nightStrength(night);
			if (nightStrength > 0F)
			{
				final long daysAhead = night - tonight;
				source.sendSuccess(() -> Component.translatable(
						"command.allomancy.mists.status.night",
						daysAhead, String.format("%.2f", nightStrength)), false);
				listed++;
			}
		}
		if (listed == 0)
		{
			source.sendSuccess(() -> Component.translatable("command.allomancy.mists.status.none"), false);
		}
		return 1;
	}
}
