package leaf.cosmere.surgebinding.client.gui;

import leaf.cosmere.surgebinding.common.capabilities.world.IRoshar;
import leaf.cosmere.surgebinding.common.capabilities.world.RosharCapability;
import leaf.cosmere.surgebinding.common.highstorm.HighstormSchedule;
import leaf.cosmere.surgebinding.common.highstorm.LedgerForecast;
import leaf.cosmere.surgebinding.common.highstorm.RosharTime;
import leaf.cosmere.surgebinding.common.highstorm.StormLog;
import leaf.cosmere.surgebinding.common.items.StormLedgerItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.Optional;

//date, season, logged gaps and a guessed window
public class StormLedgerScreen extends Screen
{
	private static final String KEY = StormLedgerItem.KEY;
	private static final int WIDTH = 220;
	private static final int HEIGHT = 196;
	private static final int PAPER = 0xFFE8DDC0;
	private static final int EDGE = 0xFF6B5636;
	private static final int INK = 0xFF3A2E1E;
	private static final int FADED = 0xFF7D6A4C;
	private static final int BAR = 0xFF4E6E8E;
	private static final int CHART_HEIGHT = 48;
	private static final int MAX_BARS = 32;
	private static final double CHART_DAYS = 14;

	private final StormLog log;

	public StormLedgerScreen(ItemStack stack)
	{
		super(stack.getHoverName());
		this.log = StormLedgerItem.log(stack);
	}

	public static void open(ItemStack stack)
	{
		Minecraft.getInstance().setScreen(new StormLedgerScreen(stack));
	}

	@Override
	public boolean isPauseScreen()
	{
		return false;
	}

	@Nullable
	private IRoshar roshar()
	{
		final Minecraft mc = Minecraft.getInstance();
		return mc.level == null ? null : RosharCapability.get(mc.level).orElse(null);
	}

	private static int dayOfYear(double day)
	{
		return (int) Math.floorMod((long) Math.floor(day), RosharTime.DAYS_PER_YEAR);
	}

	private static int year(double day)
	{
		return (int) Math.floorDiv((long) Math.floor(day), RosharTime.DAYS_PER_YEAR) + 1;
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick)
	{
		super.render(graphics, mouseX, mouseY, partialTick);
		final int left = (width - WIDTH) / 2;
		final int top = (height - HEIGHT) / 2;
		graphics.fill(left - 2, top - 2, left + WIDTH + 2, top + HEIGHT + 2, EDGE);
		graphics.fill(left, top, left + WIDTH, top + HEIGHT, PAPER);

		final int x = left + 10;
		int y = top + 8;
		graphics.drawString(font, title, left + (WIDTH - font.width(title)) / 2, y, INK, false);
		y += 16;

		final IRoshar roshar = roshar();
		final HighstormSchedule schedule = roshar == null ? null : roshar.schedule();
		final Double now = schedule == null ? null : roshar.rosharDay();
		if (now != null)
		{
			graphics.drawString(font, Component.translatable(KEY + "date", year(now), dayOfYear(now)),
					x, y, INK, false);
			y += 11;
			graphics.drawString(font, Component.translatable(KEY + "season." + schedule.seasonKey(now)),
					x, y, FADED, false);
		}
		else
		{
			graphics.drawWordWrap(font, Component.translatable(KEY + "no_calendar"), x, y, WIDTH - 20, FADED);
			y += 11;
		}
		y += 16;

		graphics.drawString(font, Component.translatable(KEY + "gaps"), x, y, INK, false);
		y += 11;
		drawChart(graphics, x, y, WIDTH - 20);
		y += CHART_HEIGHT + 6;
		graphics.drawString(font, Component.translatable(KEY + "logged", log.size()), x, y, FADED, false);
		y += 16;

		graphics.drawWordWrap(font, forecast(now), x, y, WIDTH - 20, INK);
	}

	private Component forecast(@Nullable Double now)
	{
		if (log.size() < LedgerForecast.MIN_ENTRIES)
		{
			return Component.translatable(KEY + "not_enough");
		}
		final Minecraft mc = Minecraft.getInstance();
		final boolean here = now != null && mc.player != null;
		final int blockX = here ? mc.player.getBlockX() : log.last().x();
		final double from = now != null ? now : log.last().day();
		final Optional<double[]> window = LedgerForecast.window(log, from, blockX);
		if (window.isEmpty())
		{
			return Component.translatable(KEY + "not_enough");
		}
		final double[] w = window.get();
		final int first = dayOfYear(w[0]);
		final int last = dayOfYear(w[1]);
		return Component.translatable(KEY + (here ? "window" : "window_last"), first, last);
	}

	private void drawChart(GuiGraphics graphics, int x, int y, int chartWidth)
	{
		graphics.fill(x, y + CHART_HEIGHT, x + chartWidth, y + CHART_HEIGHT + 1, FADED);
		final double[] gaps = LedgerForecast.gaps(log);
		if (gaps.length == 0)
		{
			return;
		}
		final int count = Math.min(MAX_BARS, gaps.length);
		final int step = chartWidth / MAX_BARS;
		final int bar = Math.max(2, step - 2);
		for (int i = 0; i < count; i++)
		{
			final double gap = gaps[gaps.length - count + i];
			final int h = (int) Math.round(Math.min(1, Math.max(0, gap) / CHART_DAYS) * CHART_HEIGHT);
			final int bx = x + i * step;
			graphics.fill(bx, y + CHART_HEIGHT - h, bx + bar, y + CHART_HEIGHT, BAR);
		}
		//a guide line every two days
		for (int d = 2; d < CHART_DAYS; d += 2)
		{
			final int gy = y + CHART_HEIGHT - (int) Math.round(d / CHART_DAYS * CHART_HEIGHT);
			for (int gx = x; gx < x + chartWidth; gx += 4)
			{
				graphics.fill(gx, gy, gx + 1, gy + 1, 0x40000000);
			}
		}
	}
}
