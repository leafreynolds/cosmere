/*
 * File updated ~ 2 - 12 - 2026 ~ Leaf
 */

package leaf.cosmere.sandmastery.common.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.DensityFunction;

/**
 * 2D dune surface height (in absolute blocks) for Taldain's dayside: wind-aligned ridges with flat troughs,
 * bent by domain warp and blended with rounder dome dunes. Ignores y; the noise settings turn it into terrain.
 */
public record DunesDensityFunction(
		NoiseHolder noise,
		int baseY,
		double maxHeight,
		double scale,
		double ridgeWavelength,
		double flatRatio,
		double windAngle,
		double waviness) implements DensityFunction
{
	public static final MapCodec<DunesDensityFunction> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
			NoiseHolder.CODEC.fieldOf("noise").forGetter(DunesDensityFunction::noise),
			Codec.INT.fieldOf("base_y").forGetter(DunesDensityFunction::baseY),
			Codec.DOUBLE.fieldOf("max_height").forGetter(DunesDensityFunction::maxHeight),
			Codec.DOUBLE.fieldOf("scale").forGetter(DunesDensityFunction::scale),
			Codec.DOUBLE.fieldOf("ridge_wavelength").forGetter(DunesDensityFunction::ridgeWavelength),
			Codec.doubleRange(0, 0.95).fieldOf("flat_ratio").forGetter(DunesDensityFunction::flatRatio),
			Codec.DOUBLE.fieldOf("wind_angle").forGetter(DunesDensityFunction::windAngle),
			Codec.DOUBLE.fieldOf("waviness").forGetter(DunesDensityFunction::waviness)
	).apply(i, DunesDensityFunction::new));

	@Override
	public double compute(FunctionContext ctx)
	{
		return baseY + height(ctx.blockX(), ctx.blockZ());
	}

	double height(int x, int z)
	{
		final double f = 1.0 / scale;

		// warp the sample position so the straight wind ridges snake
		final double warp = waviness * ridgeWavelength;
		final double wx = x + warp * sample(x * 0.3 * f, z * 0.3 * f, 0);
		final double wz = z + warp * sample(x * 0.3 * f, z * 0.3 * f, 1);
		final double angle = Math.toRadians(windAngle);
		final double along = wx * Math.cos(angle) + wz * Math.sin(angle);

		final double ridge = ridgeProfile(along) * Mth.lerp(unit(sample(x * 0.7 * f, z * 0.7 * f, 2)), 0.5, 1.0);
		final double dome = smoothstep((unit(sample(x * 1.1 * f, z * 1.1 * f, 3)) - 0.45) / 0.55);
		final double shape = Mth.lerp(smoothstep(unit(sample(x * 0.22 * f, z * 0.22 * f, 4))), ridge, dome);
		final double envelope = Mth.lerp(smoothstep(unit(sample(x * 0.4 * f, z * 0.4 * f, 5))), 0.3, 1.0);
		final double ripple = 2.0 * unit(sample(x * 0.06, z * 0.06, 6));

		return Mth.clamp(maxHeight * envelope * shape + ripple, 0, maxHeight);
	}

	/** Flat trough for flatRatio of each wavelength, then a raised-cosine crest. */
	private double ridgeProfile(double along)
	{
		final double phase = Mth.frac(along / ridgeWavelength);
		if (phase < flatRatio)
		{
			return 0;
		}
		final double t = (phase - flatRatio) / (1 - flatRatio);
		return 0.5 - 0.5 * Math.cos(Mth.TWO_PI * t);
	}

	/** Each channel samples a separate slice of the seeded noise so the layers stay uncorrelated. */
	private double sample(double x, double z, int channel)
	{
		return noise.getValue(x, channel * 31.7, z);
	}

	private static double unit(double v)
	{
		return Mth.clamp((v + 1) * 0.5, 0, 1);
	}

	private static double smoothstep(double t)
	{
		t = Mth.clamp(t, 0, 1);
		return t * t * (3 - 2 * t);
	}

	@Override
	public void fillArray(double[] array, ContextProvider provider)
	{
		provider.fillAllDirectly(array, this);
	}

	@Override
	public DensityFunction mapAll(Visitor visitor)
	{
		// visitNoise is where the world seed gets wired into the noise
		return visitor.apply(new DunesDensityFunction(visitor.visitNoise(noise), baseY, maxHeight, scale, ridgeWavelength, flatRatio, windAngle, waviness));
	}

	@Override
	public double minValue()
	{
		return baseY;
	}

	@Override
	public double maxValue()
	{
		return baseY + maxHeight;
	}

	@Override
	public KeyDispatchDataCodec<? extends DensityFunction> codec()
	{
		return KeyDispatchDataCodec.of(CODEC);
	}
}
