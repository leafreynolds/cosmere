package leaf.cosmere.sandmastery.client.gui;

import leaf.cosmere.api.Taldain;
import leaf.cosmere.common.cap.entity.SpiritwebCapability;
import leaf.cosmere.sandmastery.common.Sandmastery;
import leaf.cosmere.sandmastery.common.capabilities.SandmasterySpiritwebSubmodule;
import leaf.cosmere.sandmastery.common.network.packets.SetBuildGuideMessage;
import leaf.cosmere.sandmastery.common.utils.BuildGuide;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.UnaryOperator;

//the Building power's guide: its parts on the left, the selected part's shape and sizes on the right
public class BuildGuideScreen extends Screen
{
	private static final int BUTTON_HEIGHT = 18;
	private static final int ROW = 21;

	private BuildGuide.Guide guide = BuildGuide.Guide.EMPTY;
	//the server may clamp what we send, so its copy wins whenever it changes
	private BuildGuide.Guide lastFromServer = null;

	public BuildGuideScreen()
	{
		super(Component.translatable("gui.sandmastery.build_guide.title"));
		final SandmasterySpiritwebSubmodule ribbons = ribbons();
		if (ribbons != null)
		{
			guide = lastFromServer = ribbons.getBuildGuide();
		}
	}

	//called from common code, which mustn't construct a screen itself or dedicated servers fail to load it
	public static void open()
	{
		if (Minecraft.getInstance().screen == null)
		{
			Minecraft.getInstance().setScreen(new BuildGuideScreen());
		}
	}

	private static SandmasterySpiritwebSubmodule ribbons()
	{
		final Player player = Minecraft.getInstance().player;
		return player == null ? null : SpiritwebCapability.get(player).map(SandmasterySpiritwebSubmodule::get).orElse(null);
	}

	// which sizes a shape uses: an index into a, b, c, sides, rotation and the label for it
	private record Size(int index, String label)
	{
	}

	private static List<Size> sizes(BuildGuide.Part part)
	{
		return switch (part.shape())
		{
			case CIRCLE -> List.of(new Size(0, "radius_x"), new Size(1, part.upright() ? "radius_up" : "radius_z"));
			case SPHERE, DOME -> List.of(new Size(0, "radius"));
			case LINE -> List.of(new Size(0, "length"));
			case RECTANGLE -> List.of(new Size(0, "width"), new Size(1, part.upright() ? "height" : "depth"));
			case BOX -> List.of(new Size(0, "width"), new Size(1, "depth"), new Size(2, "height"));
			case CYLINDER -> List.of(new Size(0, "radius"), new Size(2, "height"));
			case POLYGON -> List.of(new Size(0, "radius"), new Size(3, "sides"), new Size(4, "rotation"));
		};
	}

	private static int value(BuildGuide.Part part, int index)
	{
		return new int[]{part.a(), part.b(), part.c(), part.sides(), part.rotation()}[index];
	}

	private static BuildGuide.Part withValue(BuildGuide.Part part, int index, int value)
	{
		final int[] v = {part.a(), part.b(), part.c(), part.sides(), part.rotation()};
		v[index] = index == 4 ? Math.floorMod(value, 360) : Math.max(index == 3 ? 3 : 1, value);
		return part.withSizes(v[0], v[1], v[2], v[3], v[4]);
	}

	@Override
	protected void init()
	{
		final int left = width / 2 - 210;
		final int right = width / 2 - 40;
		int y = 40;

		//parts
		for (int i = 0; i < guide.parts().size(); i++)
		{
			final int index = i;
			final BuildGuide.Part part = guide.parts().get(i);
			final String marker = index == guide.selected() ? "> " : "";
			final Component name = Component.literal(marker + (i + 1) + ". ").append(shapeName(part.shape()))
					.append(part.placed() ? Component.empty() : Component.translatable("gui.sandmastery.build_guide.unplaced"));
			addRenderableWidget(Button.builder(name, b -> send(guide.withParts(guide.parts(), index)))
					.bounds(left, y, 150, BUTTON_HEIGHT).build());
			y += ROW;
		}
		final int allowed = BuildGuide.maxParts(allocatedRibbons());
		final Button add = Button.builder(Component.translatable("gui.sandmastery.build_guide.add"), b ->
		{
			final List<BuildGuide.Part> parts = new ArrayList<>(guide.parts());
			parts.add(BuildGuide.Part.DEFAULT);
			send(guide.withParts(parts, parts.size() - 1));
		}).bounds(left, y, 48, BUTTON_HEIGHT).build();
		add.active = guide.parts().size() < allowed;
		addRenderableWidget(add);
		final Button remove = Button.builder(Component.translatable("gui.sandmastery.build_guide.remove"), b ->
		{
			final List<BuildGuide.Part> parts = new ArrayList<>(guide.parts());
			parts.remove(guide.selected());
			send(guide.withParts(parts, Math.max(0, guide.selected() - 1)));
		}).bounds(left + 51, y, 48, BUTTON_HEIGHT).build();
		remove.active = guide.selectedPart() != null;
		addRenderableWidget(remove);
		addRenderableWidget(Button.builder(Component.translatable("gui.sandmastery.build_guide.clear"), b -> send(guide.withParts(List.of(), 0)))
				.bounds(left + 102, y, 48, BUTTON_HEIGHT).build());

		//the selected part
		final BuildGuide.Part part = guide.selectedPart();
		y = 40;
		if (part != null)
		{
			addRenderableWidget(Button.builder(Component.translatable("gui.sandmastery.build_guide.shape", shapeName(part.shape())), b ->
			{
				final BuildGuide.Shape[] shapes = BuildGuide.Shape.values();
				edit(p -> p.withShape(shapes[(p.shape().ordinal() + 1) % shapes.length]));
			}).bounds(right, y, 180, BUTTON_HEIGHT).build());
			y += ROW;

			for (Size size : sizes(part))
			{
				final int step = size.index() == 4 ? 15 : 1;
				addRenderableWidget(Button.builder(Component.literal("-"), b -> edit(p -> withValue(p, size.index(), value(p, size.index()) - step * multiplier())))
						.bounds(right + 110, y, 20, BUTTON_HEIGHT).build());
				addRenderableWidget(Button.builder(Component.literal("+"), b -> edit(p -> withValue(p, size.index(), value(p, size.index()) + step * multiplier())))
						.bounds(right + 160, y, 20, BUTTON_HEIGHT).build());
				y += ROW;
			}

			if (part.shape().isFlat())
			{
				addRenderableWidget(Button.builder(Component.translatable(part.upright() ? "gui.sandmastery.build_guide.upright" : "gui.sandmastery.build_guide.flat"),
						b -> edit(p -> p.withUpright(!p.upright()))).bounds(right, y, 88, BUTTON_HEIGHT).build());
			}
			addRenderableWidget(Button.builder(Component.translatable("gui.sandmastery.build_guide.rotate"),
					b -> edit(p -> p.placedAt(p.anchor(), p.facing().getClockWise()))).bounds(right + 92, y, 88, BUTTON_HEIGHT).build());
			y += ROW;

			//nudges move a placed part a block at a time, to line parts up
			if (part.placed())
			{
				final int[][] steps = {{-1, 0, 0}, {1, 0, 0}, {0, -1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}};
				final String[] labels = {"X-", "X+", "Y-", "Y+", "Z-", "Z+"};
				for (int i = 0; i < steps.length; i++)
				{
					final int[] d = steps[i];
					addRenderableWidget(Button.builder(Component.literal(labels[i]), b -> edit(p -> p.placedAt(p.anchor().offset(d[0], d[1], d[2]), p.facing())))
							.bounds(right + i * 30, y, 28, BUTTON_HEIGHT).build());
				}
				y += ROW;
			}
		}

		//how holding the key solidifies the whole guide
		addRenderableWidget(Button.builder(Component.translatable(guide.mode() == BuildGuide.Mode.SCAFFOLD ? "gui.sandmastery.build_guide.mode.scaffold" : "gui.sandmastery.build_guide.mode.offhand"),
				b -> send(guide.withMode(guide.mode() == BuildGuide.Mode.SCAFFOLD ? BuildGuide.Mode.OFFHAND : BuildGuide.Mode.SCAFFOLD)))
				.bounds(right, Math.max(y + 8, 40 + ROW * 7), 180, BUTTON_HEIGHT).build());
		addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
				.bounds(width / 2 - 50, height - 30, 100, 20).build());
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick)
	{
		super.render(graphics, mouseX, mouseY, partialTick);
		graphics.drawCenteredString(font, title, width / 2, 14, 0xFFFFFF);
		graphics.drawString(font, Component.translatable("gui.sandmastery.build_guide.parts", guide.parts().size(), BuildGuide.maxParts(allocatedRibbons())), width / 2 - 210, 28, 0xBBBBBB);

		final BuildGuide.Part part = guide.selectedPart();
		if (part != null)
		{
			int y = 40 + ROW;
			final int right = width / 2 - 40;
			for (Size size : sizes(part))
			{
				graphics.drawString(font, Component.translatable("gui.sandmastery.build_guide.size." + size.label()), right, y + 5, 0xFFFFFF);
				graphics.drawCenteredString(font, String.valueOf(value(part, size.index())), right + 145, y + 5, 0xFFFFFF);
				y += ROW;
			}
		}
		graphics.drawCenteredString(font, Component.translatable("gui.sandmastery.build_guide.hint"), width / 2, height - 46, 0x999999);
	}

	@Override
	public void tick()
	{
		final SandmasterySpiritwebSubmodule ribbons = ribbons();
		if (ribbons != null && ribbons.getBuildGuide() != lastFromServer)
		{
			guide = lastFromServer = ribbons.getBuildGuide();
			rebuildWidgets();
		}
	}

	private void edit(UnaryOperator<BuildGuide.Part> change)
	{
		final BuildGuide.Part part = guide.selectedPart();
		if (part == null)
		{
			return;
		}
		final List<BuildGuide.Part> parts = new ArrayList<>(guide.parts());
		parts.set(guide.selected(), change.apply(part));
		send(guide.withParts(parts, guide.selected()));
	}

	private void send(BuildGuide.Guide changed)
	{
		guide = changed;
		Sandmastery.packetHandler().sendToServer(new SetBuildGuideMessage(changed.save()));
		rebuildWidgets();
	}

	private static int multiplier()
	{
		return hasShiftDown() ? 5 : 1;
	}

	private static int allocatedRibbons()
	{
		final SandmasterySpiritwebSubmodule ribbons = ribbons();
		return ribbons == null ? 0 : ribbons.getAllocated(Taldain.Mastery.BUILDING);
	}

	private static Component shapeName(BuildGuide.Shape shape)
	{
		return Component.translatable("gui.sandmastery.build_guide.shape." + shape.name().toLowerCase(Locale.ROOT));
	}

	@Override
	public boolean isPauseScreen()
	{
		return false;
	}
}
