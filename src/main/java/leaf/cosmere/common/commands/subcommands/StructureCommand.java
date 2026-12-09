package leaf.cosmere.common.commands.subcommands;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

// /cosmere structure save <id> <from> <to>: saves a region of any size as a structure template.
// Structure blocks cap saves at 48 per axis; worldgen and /place have no such cap.
// Output lands in <world>/generated/<namespace>/structures/<path>.nbt (copy it to data/<namespace>/structure/)
public class StructureCommand extends ModCommand
{
	public static ArgumentBuilder<CommandSourceStack, ?> register(CommandDispatcher<CommandSourceStack> dispatcher)
	{
		return Commands.literal("structure")
				.requires(context -> context.hasPermission(2))
				.then(Commands.literal("save")
						.then(Commands.argument("id", ResourceLocationArgument.id())
								.then(Commands.argument("from", BlockPosArgument.blockPos())
										.then(Commands.argument("to", BlockPosArgument.blockPos())
												.executes(StructureCommand::save)))));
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

	@Override
	public int run(CommandContext<CommandSourceStack> context)
	{
		return SINGLE_SUCCESS;
	}
}
