package leaf.cosmere.sandmastery.client.gui;

import leaf.cosmere.api.Taldain;
import leaf.cosmere.client.gui.CosmereScreen;
import leaf.cosmere.client.gui.SpiritwebMenu;
import leaf.cosmere.common.cap.entity.SpiritwebCapability;
import leaf.cosmere.sandmastery.client.SandmasteryKeybindings;
import leaf.cosmere.sandmastery.common.Sandmastery;
import leaf.cosmere.sandmastery.common.capabilities.SandmasterySpiritwebSubmodule;
import leaf.cosmere.sandmastery.common.config.SandmasteryConfigs;
import leaf.cosmere.sandmastery.common.network.packets.AllocateRibbonsMessage;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import org.lwjgl.glfw.GLFW;

//ribbons as banners hanging from a rod: one for the reserve, one per power, each a segment longer per ribbon on it
public class SandmasteryRibbonScreen extends CosmereScreen
{
	private static final ResourceLocation ICON = Sandmastery.rl("textures/icon/sandmastery/.png");
	private static final int MAX_BANNER_WIDTH = 46;
	private static final int MIN_BANNER_WIDTH = 30;
	private static final int GAP = 8;
	private static final int ROD_Y = 44;
	private static final int HEADER_HEIGHT = 30;
	private static final int SEGMENT_HEIGHT = 8;
	private static final int TAIL_HEIGHT = 6;
	private static final int ROD_COLOUR = 0xFF7A5C3A;
	private static final int TEXT_COLOUR = 0xFFFFFFFF;
	//holding a click repeats it: a pause first, then faster the longer it's held
	private static final long HOLD_DELAY_MS = 350;
	private static final long FIRST_REPEAT_MS = 120;
	private static final long FASTEST_REPEAT_MS = 40;

	private int heldBanner = -1;
	private int heldButton;
	private int repeats;
	private long nextRepeatAt;

	public SandmasteryRibbonScreen()
	{
		super(Component.translatable("gui.sandmastery.ribbons"), SpiritwebMenu::selectManiCallback);
	}

	//banner 0 is the reserve, the rest follow the power order
	private static int target(int banner)
	{
		return banner == 0 ? SandmasterySpiritwebSubmodule.RESERVE : SandmasterySpiritwebSubmodule.POWERS[banner - 1].ordinal();
	}

	private static int bannerCount()
	{
		return SandmasterySpiritwebSubmodule.POWERS.length + 1;
	}

	//every banner across the screen, narrower when there are many
	private int bannerWidth()
	{
		return Math.clamp((width - 16) / bannerCount() - GAP, MIN_BANNER_WIDTH, MAX_BANNER_WIDTH);
	}

	private int bannerLeft(int banner)
	{
		final int total = bannerCount() * bannerWidth() + (bannerCount() - 1) * GAP;
		return width / 2 - total / 2 + banner * (bannerWidth() + GAP);
	}

	//keeps the longest banner clear of the bars at the bottom
	private int maxSegments()
	{
		return Math.max(1, (height - 80 - ROD_Y - HEADER_HEIGHT - TAIL_HEIGHT) / SEGMENT_HEIGHT);
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick)
	{
		super.render(graphics, mouseX, mouseY, partialTick);
		final Player player = Minecraft.getInstance().player;
		if (player == null)
		{
			return;
		}
		SpiritwebCapability.get(player).ifPresent(spiritweb ->
		{
			final SandmasterySpiritwebSubmodule ribbons = SandmasterySpiritwebSubmodule.get(spiritweb);
			final int total = SandmasterySpiritwebSubmodule.getTotalRibbons(player);
			repeatHeldClick(ribbons, mouseX, mouseY);

			graphics.fill(bannerLeft(0) - 8, ROD_Y - 4, bannerLeft(bannerCount() - 1) + bannerWidth() + 8, ROD_Y, ROD_COLOUR);
			for (int banner = 0; banner < bannerCount(); banner++)
			{
				drawBanner(graphics, ribbons, banner, mouseX, mouseY);
			}

			final int dormant = Math.max(0, total - ribbons.getUsedRibbons());
			int y = height - 70;
			graphics.drawCenteredString(font, Component.translatable("gui.sandmastery.dormant", dormant), width / 2, y, TEXT_COLOUR);
			final int pipsLeft = width / 2 - Math.min(dormant, 30) * 3;
			for (int i = 0; i < Math.min(dormant, 30); i++)
			{
				graphics.fill(pipsLeft + i * 6, y + 11, pipsLeft + i * 6 + 4, y + 15, 0xFFB8A98A);
			}

			y += 20;
			drawBar(graphics, y, ribbons.getRibbonCharge(), SandmasterySpiritwebSubmodule.chargeCapacity(total), 0xFFF2E8D0, Component.translatable("gui.sandmastery.ribbon_charge"));
			drawBar(graphics, y + 10, ribbons.getHydrationLevel(), SandmasteryConfigs.SERVER.MAX_HYDRATION.get(), 0xFF4FA3E0, Component.translatable("gui.sandmastery.hydration"));
			graphics.drawCenteredString(font, Component.translatable("gui.sandmastery.booster_hint", SandmasteryKeybindings.SANDMASTERY_BOOST.getTranslatedKeyMessage()), width / 2, y + 22, 0xFFBBBBBB);
			graphics.drawCenteredString(font, Component.translatable("gui.sandmastery.allocate_hint"), width / 2, y + 33, 0xFF999999);
		});
	}

	private void drawBanner(GuiGraphics graphics, SandmasterySpiritwebSubmodule ribbons, int banner, int mouseX, int mouseY)
	{
		final int left = bannerLeft(banner);
		final int right = left + bannerWidth();
		final Taldain.Mastery mastery = banner == 0 ? null : SandmasterySpiritwebSubmodule.POWERS[banner - 1];
		final int count = mastery == null ? ribbons.getReserve() : ribbons.getAllocated(mastery);
		final boolean hovered = mouseX >= left && mouseX < right && mouseY >= ROD_Y && mouseY < bannerBottom(count);
		final int colour = hovered ? lighten(colour(mastery)) : colour(mastery);

		//header with the power's icon and name
		graphics.fill(left, ROD_Y, right, ROD_Y + HEADER_HEIGHT, darken(colour));
		graphics.blit(ICON, left + bannerWidth() / 2 - 8, ROD_Y + 2, 0, 0, 16, 16, 16, 16);
		final Component name = Component.translatable(mastery == null ? "gui.sandmastery.in_reserve" : "gui.sandmastery.banner." + mastery.getName());
		graphics.pose().pushPose();
		graphics.pose().translate(left + bannerWidth() / 2f, ROD_Y + 20, 0);
		final float labelScale = bannerWidth() < 40 ? 0.6f : 0.75f;
		graphics.pose().scale(labelScale, labelScale, 1);
		graphics.drawCenteredString(font, name, 0, 0, TEXT_COLOUR);
		graphics.pose().popPose();

		//a segment per ribbon, shimmering while the power is working
		final boolean working = mastery != null && ribbons.isInUse(mastery);
		final int shown = Math.min(count, maxSegments());
		int y = ROD_Y + HEADER_HEIGHT;
		for (int i = 0; i < shown; i++)
		{
			int segment = i % 2 == 0 ? colour : darken(colour);
			if (working && (Util.getMillis() / 80 + i) % 6 == 0)
			{
				segment = lighten(segment);
			}
			graphics.fill(left + 3, y, right - 3, y + SEGMENT_HEIGHT - 1, segment);
			y += SEGMENT_HEIGHT;
		}
		if (count > shown)
		{
			graphics.drawCenteredString(font, "+" + (count - shown), left + bannerWidth() / 2, y - SEGMENT_HEIGHT, TEXT_COLOUR);
		}

		//forked swallowtail end
		final int middle = left + bannerWidth() / 2;
		for (int row = 0; row < TAIL_HEIGHT; row++)
		{
			graphics.fill(left + 3, y + row, middle - row - 1, y + row + 1, colour);
			graphics.fill(middle + row + 1, y + row, right - 3, y + row + 1, colour);
		}
		graphics.drawCenteredString(font, String.valueOf(count), middle, ROD_Y + HEADER_HEIGHT + 1, TEXT_COLOUR);
	}

	private int bannerBottom(int count)
	{
		return ROD_Y + HEADER_HEIGHT + Math.max(1, Math.min(count, maxSegments())) * SEGMENT_HEIGHT + TAIL_HEIGHT;
	}

	private void drawBar(GuiGraphics graphics, int y, long value, long max, int colour, Component label)
	{
		final int barWidth = 120;
		final int left = width / 2 - barWidth / 2;
		graphics.fill(left - 1, y - 1, left + barWidth + 1, y + 6, 0xFF222222);
		final int filled = max <= 0 ? 0 : (int) (barWidth * Math.min(1, value / (double) max));
		graphics.fill(left, y, left + filled, y + 5, colour);
		graphics.drawString(font, label, left + barWidth + 6, y - 1, TEXT_COLOUR);
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button)
	{
		final Player player = Minecraft.getInstance().player;
		if (player == null || (button != 0 && button != 1))
		{
			return false;
		}
		final SandmasterySpiritwebSubmodule ribbons = SpiritwebCapability.get(player).map(SandmasterySpiritwebSubmodule::get).orElse(null);
		final int banner = ribbons == null ? -1 : bannerAt(ribbons, mouseX, mouseY);
		if (banner < 0)
		{
			return false;
		}
		allocate(banner, button);
		heldBanner = banner;
		heldButton = button;
		repeats = 0;
		nextRepeatAt = Util.getMillis() + HOLD_DELAY_MS;
		return true;
	}

	//the spiritweb menu passes clicks on but not releases, so the button is checked directly
	private void repeatHeldClick(SandmasterySpiritwebSubmodule ribbons, int mouseX, int mouseY)
	{
		if (heldBanner < 0)
		{
			return;
		}
		final boolean stillHeld = GLFW.glfwGetMouseButton(Minecraft.getInstance().getWindow().getWindow(), heldButton) == GLFW.GLFW_PRESS;
		if (!stillHeld || bannerAt(ribbons, mouseX, mouseY) != heldBanner)
		{
			heldBanner = -1;
			return;
		}
		final long now = Util.getMillis();
		if (now >= nextRepeatAt)
		{
			allocate(heldBanner, heldButton);
			repeats++;
			nextRepeatAt = now + Math.max(FASTEST_REPEAT_MS, FIRST_REPEAT_MS - repeats * 10L);
		}
	}

	private static void allocate(int banner, int button)
	{
		final int step = hasShiftDown() ? 5 : 1;
		Sandmastery.packetHandler().sendToServer(new AllocateRibbonsMessage(target(banner), button == 0 ? step : -step));
	}

	private int bannerAt(SandmasterySpiritwebSubmodule ribbons, double mouseX, double mouseY)
	{
		for (int banner = 0; banner < bannerCount(); banner++)
		{
			final int left = bannerLeft(banner);
			final Taldain.Mastery mastery = banner == 0 ? null : SandmasterySpiritwebSubmodule.POWERS[banner - 1];
			final int count = mastery == null ? ribbons.getReserve() : ribbons.getAllocated(mastery);
			if (mouseX >= left && mouseX < left + bannerWidth() && mouseY >= ROD_Y && mouseY < bannerBottom(count))
			{
				return banner;
			}
		}
		return -1;
	}

	private static int colour(Taldain.Mastery mastery)
	{
		if (mastery == null)
		{
			return 0xFFD8C9A3;
		}
		return switch (mastery)
		{
			case CUSHION -> 0xFFC9B27C;
			case ELEVATE -> 0xFFD9B44A;
			case LAUNCH -> 0xFFD08A3E;
			case PLATFORM -> 0xFFE3D5B0;
			case STRIKE -> 0xFFB0623B;
			case STAIR -> 0xFFCDBB8E;
			case SHIELD -> 0xFFE8DCC0;
			case WALL -> 0xFFB89E6A;
			case BUILDING -> 0xFFD6C48F;
			case DECOY -> 0xFFC7A982;
		};
	}

	private static int darken(int argb)
	{
		return (argb & 0xFF000000) | ((argb >> 1) & 0x7F7F7F) + ((argb >> 2) & 0x3F3F3F);
	}

	private static int lighten(int argb)
	{
		int r = Math.min(255, ((argb >> 16) & 0xFF) + 30);
		int g = Math.min(255, ((argb >> 8) & 0xFF) + 30);
		int b = Math.min(255, (argb & 0xFF) + 30);
		return (argb & 0xFF000000) | (r << 16) | (g << 8) | b;
	}
}
