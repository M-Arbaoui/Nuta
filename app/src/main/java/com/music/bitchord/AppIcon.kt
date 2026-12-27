package com.music.bitchord

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.music.bitchord.data.settings.ThemeMode

/**
 * The home-screen icon choices. Each is an `<activity-alias>` in the manifest
 * carrying the launcher intent filter; exactly one is enabled at a time.
 *
 * Every one of these is an adaptive icon drawn for the theme it is named
 * after, so the picker shows it through the launcher's own mask rather than as
 * a flattened preview; [previewRes] stays for a variant that needs artwork of
 * its own. An older build shipped a different ten-icon set under aliases that
 * no longer exist: someone who had picked one of those comes out on the
 * theme's icon, and [repair] still covers the case where an update leaves
 * every alias switched off.
 *
 * The icon follows the theme by default: changing the theme moves the icon to
 * that theme's own artwork ([followTheme]), and startup puts an install whose
 * icon and theme drifted apart back together ([sync]). Picking an icon by hand
 * is an override ([choose]): it holds until the next theme change, which hands
 * the icon back to the theme.
 */
enum class AppIcon(val alias: String, val iconRes: Int, val labelRes: Int, val previewRes: Int? = null) {
    /*
     * One icon per look, and the same eight the themes are named for. Dark
     * carries Purple Night, the mark's main treatment: Dark is the stored
     * default theme, so that is the icon an install shows without anyone
     * choosing anything.
     */
    Dark("LauncherDark", R.mipmap.ic_launcher_dark, R.string.dark),
    Amoled("LauncherAmoled", R.mipmap.ic_launcher_amoled, R.string.amoled),
    NeonGradient("LauncherNeonGradient", R.mipmap.ic_launcher_neon_gradient, R.string.theme_neon_gradient),
    Glassmorphism(
        "LauncherGlassmorphism",
        R.mipmap.ic_launcher_glassmorphism,
        R.string.theme_glassmorphism,
    ),
    LiquidChrome("LauncherLiquidChrome", R.mipmap.ic_launcher_liquid_chrome, R.string.theme_liquid_chrome),
    PrismaticLayers(
        "LauncherPrismaticLayers",
        R.mipmap.ic_launcher_prismatic_layers,
        R.string.theme_prismatic_layers,
    ),
    PinkBlush("LauncherPinkBlush", R.mipmap.ic_launcher_pink_blush, R.string.theme_pink_blush),
    CeramicClay("LauncherCeramicClay", R.mipmap.ic_launcher_ceramic_clay, R.string.theme_ceramic_clay),

    /*
     * The four treatments the app has no theme for. They are icons and nothing
     * else: picking one moves the launcher icon and leaves the palette alone, and
     * the next theme change hands the icon back to the theme like any other pick.
     */
    MintFlow("LauncherMintFlow", R.mipmap.ic_launcher_mint_flow, R.string.icon_mint_flow),
    GoldEdition("LauncherGoldEdition", R.mipmap.ic_launcher_gold_edition, R.string.icon_gold_edition),
    LightMode("LauncherLightMode", R.mipmap.ic_launcher_light_mode, R.string.icon_light_mode),
    ContourStyle("LauncherContourStyle", R.mipmap.ic_launcher_contour_style, R.string.icon_contour_style),

    /*
     * The second sheet, less Noir. Nine of these are icons and nothing else.
     * Emerald and Terracotta also carry a theme of their own (Forest and Mocha);
     * Sunset and Ocean are carried by the two icons already here for their
     * palettes, Ceramic Clay and Liquid Chrome, so a theme change lands on a mark
     * that was drawn for it rather than on a stranger.
     */
    Aurora("LauncherAurora", R.mipmap.ic_launcher_aurora, R.string.icon_aurora),
    DeepSpace("LauncherDeepSpace", R.mipmap.ic_launcher_deep_space, R.string.icon_deep_space),
    RoseGold("LauncherRoseGold", R.mipmap.ic_launcher_rose_gold, R.string.icon_rose_gold),
    Emerald("LauncherEmerald", R.mipmap.ic_launcher_emerald, R.string.icon_emerald),
    Ice("LauncherIce", R.mipmap.ic_launcher_ice, R.string.icon_ice),
    Ivory("LauncherIvory", R.mipmap.ic_launcher_ivory, R.string.icon_ivory),
    Holographic("LauncherHolographic", R.mipmap.ic_launcher_holographic, R.string.icon_holographic),
    Duotone("LauncherDuotone", R.mipmap.ic_launcher_duotone, R.string.icon_duotone),
    Blossom("LauncherBlossom", R.mipmap.ic_launcher_blossom, R.string.icon_blossom),
    Cobalt("LauncherCobalt", R.mipmap.ic_launcher_cobalt, R.string.icon_cobalt),

    /*
     * Four more, one per theme: each carries the pack of the same name, so a theme
     * change lands on the mark that was drawn for it.
     */
    BlushSilk("LauncherBlushSilk", R.mipmap.ic_launcher_blush_silk, R.string.icon_blush_silk),
    LilacMist("LauncherLilacMist", R.mipmap.ic_launcher_lilac_mist, R.string.icon_lilac_mist),
    PeachCream("LauncherPeachCream", R.mipmap.ic_launcher_peach_cream, R.string.icon_peach_cream),
    IvoryLace("LauncherIvoryLace", R.mipmap.ic_launcher_ivory_lace, R.string.icon_ivory_lace),
    Terracotta("LauncherTerracotta", R.mipmap.ic_launcher_terracotta, R.string.icon_terracotta),
    ;

    private fun component(context: Context) =
        ComponentName(context.packageName, "com.music.bitchord.$alias")

    companion object {
        /** The picker's override, in its own prefs: startup reads it before [AppSettings] has opened. */
        private const val PREFS = "app_icon"
        private const val KEY_OVERRIDE = "override"
        private const val KEY_ICON = "icon"

        /** The icon a theme asks for: each theme's icon is that theme's own palette. */
        fun forTheme(mode: ThemeMode): AppIcon = when (mode) {
            ThemeMode.DARK -> Dark
            ThemeMode.AMOLED -> Amoled
            ThemeMode.NEON_GRADIENT -> NeonGradient
            ThemeMode.GLASSMORPHISM -> Glassmorphism
            ThemeMode.LIQUID_CHROME -> LiquidChrome
            ThemeMode.PRISMATIC_LAYERS -> PrismaticLayers
            ThemeMode.PINK_BLUSH -> PinkBlush
            ThemeMode.CERAMIC_CLAY -> CeramicClay
            ThemeMode.FOREST -> Emerald
            ThemeMode.SUNSET -> CeramicClay
            ThemeMode.OCEAN -> LiquidChrome
            ThemeMode.MOCHA -> Terracotta
            ThemeMode.BLUSH_SILK -> BlushSilk
            ThemeMode.LILAC_MIST -> LilacMist
            ThemeMode.PEACH_CREAM -> PeachCream
            ThemeMode.IVORY_LACE -> IvoryLace
        }

        private fun prefs(context: Context) =
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

        /** The icon the picker chose, while it still holds. */
        private fun override(context: Context): AppIcon? {
            val p = prefs(context)
            if (!p.getBoolean(KEY_OVERRIDE, false)) return null
            val name = p.getString(KEY_ICON, null) ?: return null
            return entries.firstOrNull { it.name == name }
        }

        /** The picker's choice: it holds until the theme changes again. */
        fun choose(context: Context, icon: AppIcon) {
            prefs(context).edit()
                .putBoolean(KEY_OVERRIDE, true)
                .putString(KEY_ICON, icon.name)
                .apply()
            apply(context, icon)
        }

        /** A theme change hands the icon back to the theme, whatever the picker last chose. */
        fun followTheme(context: Context, mode: ThemeMode) {
            prefs(context).edit().putBoolean(KEY_OVERRIDE, false).remove(KEY_ICON).apply()
            apply(context, forTheme(mode))
        }

        /**
         * Startup: put the icon on the theme's artwork unless the picker's choice
         * still holds. An install that updated from the old independent picker has
         * an alias that no longer matches its theme, and this is what fixes it
         * without anyone opening settings.
         */
        fun sync(context: Context, mode: ThemeMode) {
            val wanted = override(context) ?: forTheme(mode)
            if (current(context) != wanted) apply(context, wanted)
        }

        /**
         * The old icon set had more aliases than this one. Someone who had picked
         * a removed one (and so had Default switched off) would be left with no
         * launcher entry after updating; this puts one back, the picker's choice
         * if it still holds, otherwise the theme's own icon.
         */
        fun repair(context: Context, mode: ThemeMode) {
            val pm = context.packageManager
            val anyOn = entries.any {
                pm.getComponentEnabledSetting(it.component(context)) ==
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            }
            if (!anyOn) apply(context, override(context) ?: forTheme(mode))
        }

        fun current(context: Context): AppIcon {
            val pm = context.packageManager
            return entries.firstOrNull {
                pm.getComponentEnabledSetting(it.component(context)) ==
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } ?: Dark
        }

        /** Enables [icon] before disabling the rest so there is never a moment with no launcher entry. */
        fun apply(context: Context, icon: AppIcon) {
            val pm = context.packageManager
            pm.setComponentEnabledSetting(
                icon.component(context),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP,
            )
            entries.filter { it != icon }.forEach {
                pm.setComponentEnabledSetting(
                    it.component(context),
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP,
                )
            }
        }
    }
}
