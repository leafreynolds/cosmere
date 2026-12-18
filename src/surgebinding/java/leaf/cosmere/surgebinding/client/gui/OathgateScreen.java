package leaf.cosmere.surgebinding.client.gui;

import com.mojang.math.Axis;
import leaf.cosmere.api.Roshar;
import leaf.cosmere.api.investiture.InvestitureUnits;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.network.packets.OpenOathgateScreenMessage;
import leaf.cosmere.surgebinding.common.network.packets.OpenOathgateScreenMessage.Lamp;
import leaf.cosmere.surgebinding.common.network.packets.OpenOathgateScreenMessage.Option;
import leaf.cosmere.surgebinding.common.network.packets.ActivateOathgateMessage;
import leaf.cosmere.surgebinding.common.oathgate.OathgateTravel;
import leaf.cosmere.surgebinding.common.worldgen.oathgate.OathgateSites;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.List;

public class OathgateScreen extends Screen
{
	private static final String KEY = "gui.surgebinding.oathgate.";
	private static final List<String> WALL = OathgateSites.LOCATIONS;
	//colors in wall order
	private static final int[] HUES = {
			0xFF3C50B4,
			0xFF7A34AE,
			0xFF3D9FD6,
			0xFFB0302B,
			0xFFD9781E,
			0xFF178A96,
			0xFFD2B11C,
			0xFF6FAE24,
			0xFFB54AAB,
			0xFF4F7A1E,
			0xFFEEF1F4
	};
	private static final int PANEL = 64;
	private static final int BAND_HEIGHT = 96;
	private static final int TRAVEL_WIDTH = 120;
	private static final int TRAVEL_HEIGHT = 24;
	private static final int LAMP = 12;
	private static final int HOLD_MS = 1000;
	private static final int DRAIN_MS = 250;
	private static final int SHAKE_MS = 380;

	private final OpenOathgateScreenMessage info;
	private final int home;
	private int turn;
	private float shown;
	private float progress;
	private boolean holding;
	private boolean sent;
	private long last = Util.getMillis();
	private long shakeUntil;

	public OathgateScreen(OpenOathgateScreenMessage info)
	{
		super(Component.translatable(KEY + "title", info.gate()));
		this.info = info;
		this.home = Math.max(0, WALL.indexOf(info.here()));
		this.shown = home;
	}

	public static void open(OpenOathgateScreenMessage info)
	{
		Minecraft.getInstance().setScreen(new OathgateScreen(info));
	}

	private int index()
	{
		return Math.floorMod(home + turn, WALL.size());
	}

	private Option selected()
	{
		return info.option(WALL.get(index()));
	}

	private int bandWidth()
	{
		return Math.min(width - 40, PANEL * 7);
	}

	private int top()
	{
		return Math.max(4, (height - 206) / 2);
	}

	private int bandTop()
	{
		return top() + 38;
	}

	private int travelX()
	{
		return (width - TRAVEL_WIDTH) / 2;
	}

	private int travelY()
	{
		return bandTop() + BAND_HEIGHT + 18;
	}

	@Override
	protected void init()
	{
		int y = travelY() + 2;
		addRenderableWidget(Button.builder(Component.literal("<"), b -> step(-1))
				.bounds(travelX() - 28, y, 20, 20).build());
		addRenderableWidget(Button.builder(Component.literal(">"), b -> step(1))
				.bounds(travelX() + TRAVEL_WIDTH + 8, y, 20, 20).build());
	}

	private void step(int by)
	{
		if (sent)
		{
			return;
		}
		turn += by;
		holding = false;
		progress = 0;
	}

	private void press()
	{
		if (selected().canGo())
		{
			holding = true;
		}
		else
		{
			shakeUntil = Util.getMillis() + SHAKE_MS;
		}
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button)
	{
		if (button == 0 && mouseX >= travelX() && mouseX < travelX() + TRAVEL_WIDTH
				&& mouseY >= travelY() && mouseY < travelY() + TRAVEL_HEIGHT)
		{
			press();
			return true;
		}
		return super.mouseClicked(mouseX, mouseY, button);
	}

	@Override
	public boolean mouseReleased(double mouseX, double mouseY, int button)
	{
		holding = false;
		return super.mouseReleased(mouseX, mouseY, button);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY)
	{
		if (scrollY != 0)
		{
			step(scrollY > 0 ? -1 : 1);
			return true;
		}
		return false;
	}

	@Override
	public boolean keyPressed(int key, int scanCode, int modifiers)
	{
		switch (key)
		{
			case GLFW.GLFW_KEY_A, GLFW.GLFW_KEY_LEFT ->
			{
				step(-1);
				return true;
			}
			case GLFW.GLFW_KEY_D, GLFW.GLFW_KEY_RIGHT ->
			{
				step(1);
				return true;
			}
			case GLFW.GLFW_KEY_SPACE ->
			{
				if (!holding)
				{
					press();
				}
				return true;
			}
			default ->
			{
				return super.keyPressed(key, scanCode, modifiers);
			}
		}
	}

	@Override
	public boolean keyReleased(int key, int scanCode, int modifiers)
	{
		if (key == GLFW.GLFW_KEY_SPACE)
		{
			holding = false;
			return true;
		}
		return super.keyReleased(key, scanCode, modifiers);
	}

	private void tickHold()
	{
		long now = Util.getMillis();
		float dt = Math.min(100, now - last);
		last = now;
		float target = home + turn;
		shown += (target - shown) * (1 - (float) Math.exp(-dt / 90f));
		if (sent)
		{
			return;
		}
		if (holding && selected().canGo())
		{
			progress = Math.min(1, progress + dt / HOLD_MS);
			if (progress >= 1)
			{
				sent = true;
				Surgebinding.packetHandler().sendToServer(new ActivateOathgateMessage(info.keyhole(), WALL.get(index())));
				onClose();
			}
		}
		else
		{
			progress = Math.max(0, progress - dt / DRAIN_MS);
		}
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick)
	{
		tickHold();
		super.render(g, mouseX, mouseY, partialTick);
		int cx = width / 2;
		int top = top();
		g.drawCenteredString(font, title, cx, top, 0xFFF3DFA2);
		renderLamps(g, cx, top + 16);
		renderWall(g, cx);
		renderFloor(g, cx, bandTop() + BAND_HEIGHT + 6);
		renderTravel(g);
		renderCost(g, cx, travelY() + TRAVEL_HEIGHT + 8);
	}

	private void renderLamps(GuiGraphics g, int cx, int y)
	{
		List<Lamp> lamps = info.lamps();
		int gap = 10;
		int x = cx - (lamps.size() * (LAMP + gap) - gap) / 2;
		for (Lamp lamp : lamps)
		{
			int colour = Roshar.Gemstone.valueOf(lamp.gem()).map(s -> s.getColor().getRGB()).orElse(0xFFFFFFFF);
			int alpha = 0x20 + lamp.light() * 0xDF / 15;
			g.fill(x + 2, y + 2, x + LAMP - 2, y + LAMP - 2, (alpha << 24) | (colour & 0xFFFFFF));
			g.renderOutline(x, y, LAMP, LAMP, 0xFF9AA3AE);
			x += LAMP + gap;
		}
	}

	private void renderWall(GuiGraphics g, int cx)
	{
		int w = bandWidth();
		int x0 = cx - w / 2;
		int y0 = bandTop();
		g.fill(x0 - 2, y0 - 2, x0 + w + 2, y0 + BAND_HEIGHT + 2, 0xFF3B424D);
		g.enableScissor(x0, y0, x0 + w, y0 + BAND_HEIGHT);
		g.fill(x0, y0, x0 + w, y0 + BAND_HEIGHT, 0xFF0B0E13);
		int first = (int) Math.floor(shown) - (w / PANEL) / 2 - 2;
		int last = (int) Math.ceil(shown) + (w / PANEL) / 2 + 2;
		for (int j = first; j <= last; j++)
		{
			int px = Math.round(cx + (j - shown) * PANEL - PANEL / 2f);
			renderPanel(g, Math.floorMod(j, WALL.size()), px, y0);
		}
		renderLock(g, cx, y0);
		g.disableScissor();
	}

	private void renderPanel(GuiGraphics g, int i, int x, int y)
	{
		String id = WALL.get(i);
		Option option = info.option(id);
		boolean isHome = i == home;
		boolean beads = isHome != info.shadesmar();
		if (beads)
		{
			g.fillGradient(x, y, x + PANEL, y + BAND_HEIGHT, 0xFF05060A, 0xFF2B2448);
			for (int dx = 4; dx < PANEL; dx += 9)
			{
				for (int dy = 4 + (dx / 9 % 2) * 4; dy < BAND_HEIGHT; dy += 9)
				{
					g.fill(x + dx, y + dy, x + dx + 2, y + dy + 2, 0x998F7FD6);
				}
			}
		}
		else
		{
			int split = y + BAND_HEIGHT * 2 / 5;
			g.fillGradient(x, y, x + PANEL, split, 0xFF2A3A6A, HUES[i]);
			g.fill(x, split, x + PANEL, y + BAND_HEIGHT, HUES[i]);
		}
		boolean dim = !option.reachable();
		if (dim)
		{
			g.fill(x, y, x + PANEL, y + BAND_HEIGHT, 0x99000000);
		}
		g.fill(x + PANEL - 2, y, x + PANEL, y + BAND_HEIGHT, 0xFF0B0E13);

		Component name = isHome
		                 ? Component.translatable(KEY + (info.shadesmar() ? "physical" : "shadesmar"))
		                 : OathgateTravel.locationName(id);

		//dark colour on urithiru's white panel
		boolean light = !beads && !dim && id.equals(OathgateSites.URITHIRU);
		int ink = light ? 0xFF1B1F27 : (dim ? 0xFFB8BEC6 : 0xFFFFFFFF);
		int mid = x + PANEL / 2;
		int nameY = y + BAND_HEIGHT - 24;
		drawCentred(g, name, mid, nameY, ink, !light, 1f);
		if (option.problem() == OathgateTravel.Result.LOCKED.ordinal())
		{
			drawCentred(g, Component.translatable(KEY + "locked"), mid, nameY + 11, ink, !light, 0.75f);
		}
	}

	private void drawCentred(GuiGraphics g, Component text, int x, int y, int colour, boolean shadow, float scale)
	{
		g.pose().pushPose();
		g.pose().translate(x, y, 0);
		g.pose().scale(scale, scale, 1);
		g.drawString(font, text, -font.width(text) / 2, 0, colour, shadow);
		g.pose().popPose();
	}

	private float shake()
	{
		long left = shakeUntil - Util.getMillis();
		return left > 0 ? (float) Math.sin(left / 20.0) * 3 * left / SHAKE_MS : 0;
	}

	private void renderLock(GuiGraphics g, int cx, int y)
	{
		float sx = cx + shake();
		g.pose().pushPose();
		g.pose().translate(sx, y + 30, 0);
		g.fill(-2, -30, 2, 10, 0xFFD5DBE3);
		for (int k = 0; k < 2; k++)
		{
			g.pose().pushPose();
			g.pose().mulPose(Axis.ZP.rotationDegrees(45 * k));
			g.fill(-7, -7, 7, 7, 0xFFB8C0CA);
			g.renderOutline(-7, -7, 14, 14, 0xFF4B525D);
			g.pose().popPose();
		}
		g.fill(-1, -5, 1, 5, 0xFF0B0E13);
		g.pose().popPose();
	}

	private void renderFloor(GuiGraphics g, int cx, int y)
	{
		int w = bandWidth();
		int x0 = cx - w / 2;
		float glow = progress;
		int alpha = (int) (0x26 + glow * 0xD9);
		for (int i = 0; i < HUES.length - 1; i++)
		{
			int a = x0 + w * i / (HUES.length - 1);
			int b = x0 + w * (i + 1) / (HUES.length - 1);
			g.fill(a, y, b, y + 6, (alpha << 24) | (HUES[i] & 0xFFFFFF));
		}
	}

	private void renderTravel(GuiGraphics g)
	{
		int x = travelX() + Math.round(shake());
		int y = travelY();
		boolean go = selected().canGo();
		g.fill(x, y, x + TRAVEL_WIDTH, y + TRAVEL_HEIGHT, 0xFF151A22);
		g.fill(x, y, x + Math.round(TRAVEL_WIDTH * progress), y + TRAVEL_HEIGHT, go ? 0xFF284A66 : 0xFF5A2A2A);
		g.renderOutline(x, y, TRAVEL_WIDTH, TRAVEL_HEIGHT, go ? 0xFF8FB8D8 : 0xFF6B7280);
		int mid = x + TRAVEL_WIDTH / 2;
		drawCentred(g, Component.translatable(KEY + "travel"), mid, y + 4, go ? 0xFFFFFFFF : 0xFF9AA3AE, true, 1f);
		drawCentred(g, Component.translatable(KEY + "hold"), mid, y + 14, 0xFFA9B4C4, false, 0.75f);
	}

	private void renderCost(GuiGraphics g, int cx, int y)
	{
		Option o = selected();
		if (!o.reachable())
		{
			if (o.problem() != OathgateTravel.Result.LOCKED.ordinal())
			{
				g.drawCenteredString(font, Component.translatable(OathgateTravel.Result.values()[o.problem()].key()),
						cx, y, 0xFFFF8A80);
			}
			return;
		}
		boolean cantAfford = o.available() < o.cost();

		g.drawCenteredString(
				font,
				Component.translatable(KEY + "drain", beu(o.drain())),
				cx,
				y,
				0xFFB8F0C8);

		g.drawCenteredString(
				font,
				Component.translatable(KEY + "cost", beu(o.cost()), beu(o.available())),
				cx,
				y + 12,
				cantAfford
				? 0xFFFF8A80
				: 0xFFB8F0C8);

		if (cantAfford)
		{
			g.drawCenteredString(font, Component.translatable(KEY + "short"), cx, y + 24, 0xFFFF8A80);
		}
	}

	private static String beu(long units)
	{
		return InvestitureUnits.format(units);
	}

	@Override
	public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick)
	{
		super.renderBackground(g, mouseX, mouseY, partialTick);
		int w = bandWidth() + 24;
		int x = (width - w) / 2;
		int top = top() - 8;
		int bottom = travelY() + TRAVEL_HEIGHT + 34;
		g.fill(x, top, x + w, bottom, info.shadesmar() ? 0xE00A0812 : 0xE0101420);
		g.renderOutline(x, top, w, bottom - top, 0xFF8FB8D8);
	}

	@Override
	public boolean isPauseScreen()
	{
		return false;
	}
}
