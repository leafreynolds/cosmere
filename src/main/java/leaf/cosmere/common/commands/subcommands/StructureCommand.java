package leaf.cosmere.common.commands.subcommands;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import leaf.cosmere.common.structure.StructureBuildData;
import leaf.cosmere.common.structure.StructureBuildData.Build;
import leaf.cosmere.common.structure.StructureBuilds;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

import java.util.Optional;
import java.util.stream.Stream;

//structure blocks cap saves at 48 a side, worldgen and /place don't
public class StructureCommand extends ModCommand
{
	private static final String KEY = "command.cosmere.structure.";
	private static final String EXPORT = "/cosmere debug shared structure export";
	//how far export looks for a box
	private static final int REACH = 16;

	private static final SuggestionProvider<CommandSourceStack> TEMPLATES = (c, b) ->
	{
		ServerLevel level = c.getSource().getLevel();
		Stream<String> presets = StructureBuilds.presets().keySet().stream();
		Stream<String> templates = level.getStructureManager().listTemplates()
				.filter(id -> !id.getNamespace().equals(ResourceLocation.DEFAULT_NAMESPACE))
				.map(ResourceLocation::toString);
		return SharedSuggestionProvider.suggest(Stream.concat(presets, templates).distinct(), b);
	};

	private static final SuggestionProvider<CommandSourceStack> BUILDS = (c, b) ->
			SharedSuggestionProvider.suggestResource(StructureBuildData.get(c.getSource().getServer()).all()
					.stream().map(Build::id), b);

	public static ArgumentBuilder<CommandSourceStack, ?> register(CommandDispatcher<CommandSourceStack> dispatcher)
	{
		return Commands.literal("structure")
				.then(Commands.literal("save")
						.then(Commands.argument("id", ResourceLocationArgument.id())
								.then(Commands.argument("from", BlockPosArgument.blockPos())
										.then(Commands.argument("to", BlockPosArgument.blockPos())
												.executes(StructureCommand::save)))))
				.then(Commands.literal("setup")
						.then(Commands.argument("id", ResourceLocationArgument.id())
								.suggests(TEMPLATES)
								.executes(c -> setup(c, null))
								.then(Commands.argument("x", IntegerArgumentType.integer(1, 256))
										.then(Commands.argument("y", IntegerArgumentType.integer(1, 384))
												.then(Commands.argument("z", IntegerArgumentType.integer(1, 256))
														.executes(c -> setup(c, new Vec3i(
																IntegerArgumentType.getInteger(c, "x"),
																IntegerArgumentType.getInteger(c, "y"),
																IntegerArgumentType.getInteger(c, "z")))))))))
				.then(Commands.literal("export")
						.executes(c -> export(c, null))
						.then(Commands.argument("id", ResourceLocationArgument.id())
								.suggests(BUILDS)
								.executes(c -> export(c, ResourceLocationArgument.getId(c, "id")))))
				.then(Commands.literal("list")
						.executes(StructureCommand::list));
	}

	private static int save(CommandContext<CommandSourceStack> context)
	{
		ServerLevel level = context.getSource().getLevel();
		ResourceLocation id = ResourceLocationArgument.getId(context, "id");
		BoundingBox box = BoundingBox.fromCorners(
				BlockPosArgument.getBlockPos(context, "from"),
				BlockPosArgument.getBlockPos(context, "to"));
		Vec3i size = new Vec3i(box.getXSpan(), box.getYSpan(), box.getZSpan());

		StructureTemplateManager manager = level.getStructureManager();
		StructureTemplate template = manager.getOrCreate(id);
		template.fillFromWorld(level, new BlockPos(box.minX(), box.minY(), box.minZ()), size, true, Blocks.STRUCTURE_VOID);
		template.setAuthor(context.getSource().getTextName());

		if (!manager.save(id))
		{
			context.getSource().sendFailure(Component.literal("Failed to save structure " + id));
			return 0;
		}

		context.getSource().sendSuccess(() -> Component.literal(String.format("Saved %s (%dx%dx%d)", id, size.getX(), size.getY(), size.getZ())), true);
		return SINGLE_SUCCESS;
	}

	private static int setup(CommandContext<CommandSourceStack> c, Vec3i given)
	{
		CommandSourceStack source = c.getSource();
		ResourceLocation id = ResourceLocationArgument.getId(c, "id");
		Optional<Vec3i> size = Optional.ofNullable(given).or(() -> StructureBuilds.defaultSize(source.getLevel(), id));
		if (size.isEmpty())
		{
			source.sendFailure(Component.translatableWithFallback(KEY + "no_size",
					"%s has no preset or template yet, give a size", id.toString()));
			return 0;
		}
		//layer 0 is the block under your feet
		BlockPos floor = BlockPos.containing(source.getPosition()).below();
		Build build = StructureBuilds.setup(source.getLevel(), id, floor, size.get());
		Vec3i s = build.size();
		source.sendSuccess(() -> Component.translatableWithFallback(KEY + "setup",
				"Build space for %s is ready, %s by %s by %s", id.toString(), s.getX(), s.getY(), s.getZ()), true);
		source.sendSuccess(() -> Component.translatableWithFallback(KEY + "setup.hint",
				"Untouched void keeps the world, air clears it. Run %s when done",
				command(EXPORT)), false);
		return 1;
	}

	private static int export(CommandContext<CommandSourceStack> c, ResourceLocation id)
	{
		CommandSourceStack source = c.getSource();
		StructureBuildData data = StructureBuildData.get(source.getServer());
		BlockPos at = BlockPos.containing(source.getPosition());
		Optional<Build> found = id != null ? data.get(id) : data.near(source.getLevel().dimension(), at, REACH);
		if (found.isEmpty())
		{
			source.sendFailure(Component.translatableWithFallback(KEY + "none",
					"No build space here, run setup first"));
			return 0;
		}
		Build build = found.get();
		ServerLevel level = source.getServer().getLevel(build.dimension());
		if (level == null)
		{
			return 0;
		}
		String author = source.getTextName();
		StructureBuilds.Export result = StructureBuilds.export(level, build, author);
		for (Component problem : result.problems())
		{
			source.sendSuccess(() -> Component.translatableWithFallback(KEY + "problem", "Check: %s", problem)
					.withStyle(ChatFormatting.GOLD), false);
		}
		if (!result.saved())
		{
			source.sendFailure(Component.translatableWithFallback(KEY + "export.failed",
					"Could not save %s", build.id().toString()));
			return 0;
		}
		MutableComponent path = Component.literal(result.path().toString())
				.withStyle(s -> s.withUnderlined(true)
						.withClickEvent(new ClickEvent(ClickEvent.Action.OPEN_FILE,
								result.path().getParent().toString())));
		source.sendSuccess(() -> Component.translatableWithFallback(KEY + "export",
				"Saved %s to %s", build.id().toString(), path), true);
		return 1;
	}

	private static int list(CommandContext<CommandSourceStack> c)
	{
		CommandSourceStack source = c.getSource();
		var builds = StructureBuildData.get(source.getServer()).all();
		if (builds.isEmpty())
		{
			source.sendSuccess(() -> Component.translatableWithFallback(KEY + "list.empty", "No build spaces"), false);
			return 0;
		}
		for (Build b : builds)
		{
			BlockPos f = b.floor();
			Component where = command("/execute in " + b.dimension().location() + " run tp @s "
					+ f.getX() + " " + (f.getY() + 1) + " " + f.getZ());
			source.sendSuccess(() -> Component.translatableWithFallback(KEY + "list",
					"%s at %s", b.id().toString(), where), false);
		}
		return builds.size();
	}

	//click to put it in chat
	private static Component command(String text)
	{
		return Component.literal(text).withStyle(s -> s.withColor(ChatFormatting.AQUA)
				.withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, text))
				.withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal(text))));
	}

	@Override
	public int run(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
	{
		return SINGLE_SUCCESS;
	}
}
