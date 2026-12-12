/*
 * File updated ~ 10 - 2 - 2023 ~ Leaf
 */

package leaf.cosmere.sandmastery.common.utils;

public class SandmasteryConstants
{
	public static final String KEY_SANDMASTERY_LAUNCH = "key.cosmere.sandmastery.launch";
	public static final String KEY_SANDMASTERY_ELEVATE = "key.cosmere.sandmastery.elevate";
	public static final String KEY_SANDMASTERY_STRIKE = "key.cosmere.sandmastery.strike";
	public static final String KEY_SANDMASTERY_PLATFORM = "key.cosmere.sandmastery.platform";
	public static final String KEY_SANDMASTERY_BOOST = "key.cosmere.sandmastery.boost";
	public static final String KEY_SANDMASTERY_WALL = "key.cosmere.sandmastery.wall";
	public static final String KEY_SANDMASTERY_SHIELD = "key.cosmere.sandmastery.shield";
	public static final String KEY_SANDMASTERY_BUILDING = "key.cosmere.sandmastery.building";
	public static final String KEY_SANDMASTERY_DECOY = "key.cosmere.sandmastery.decoy";
	public static final String HYDRATION_TAG = "hydration_level";
	public static final String STRIKE_COOLDOWN_TAG = "strike_cooldown";
	public static final String LAUNCH_COOLDOWN_TAG = "launch_cooldown";
	public static final String LAUNCHES_SINCE_FLOOR_TAG = "launches_since_floor";
	public static final String RESERVE_TAG = "ribbons_reserve";
	public static final String ALLOCATED_TAG = "ribbons_allocated";
	public static final String RIBBON_CHARGE_TAG = "ribbon_charge";
	public static final String DIEM_RANK_TAG = "diem_rank";
	public static final String MASTERY_XP_TAG = "mastery_xp";
	public static final String TRIAL_COOLDOWN_TAG = "trial_cooldown_until";
	public static final String BUILD_GUIDE_TAG = "build_guide";
	//tenths of a layer, what practice xp and trial budgets count in
	public static final int CHARGE_PER_SAND_LAYER = 10;
	public static final int GLOWING_SAND_LIGHT_LEVEL = 15;
	public static final int ELEVATE_HOTKEY_FLAG = 2;
	public static final int LAUNCH_HOTKEY_FLAG = 4;
	public static final int STRIKE_HOTKEY_FLAG = 8;
	public static final int PLATFORM_HOTKEY_FLAG = 16;
	public static final int BOOST_HOTKEY_FLAG = 32;
	public static final int WALL_HOTKEY_FLAG = 64;
	public static final int SHIELD_HOTKEY_FLAG = 128;
	public static final int BUILDING_HOTKEY_FLAG = 256;
	public static final int DECOY_HOTKEY_FLAG = 512;
	//radius of the defensive orbit, server checks and client rendering share it
	public static final double FIELD_RADIUS = 1.2;
}
