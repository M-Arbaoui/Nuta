package com.music.bitchord

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/**
 * The home-screen icon choices. Each is an `<activity-alias>` in the manifest
 * carrying the launcher intent filter; exactly one is enabled at a time.
 *
 * Every one of these is an adaptive icon drawn for the theme it is named
 * after, so the picker shows it through the launcher's own mask rather than as
 * a flattened preview; [previewRes] stays for a variant that needs artwork of
 * its own. An older build shipped a different ten-icon set under aliases that
 * no longer exist: someone who had picked one of those comes out on Dark, the
 * default, and [repair] still covers the case where an update leaves every
 * alias switched off.
 */
enum class AppIcon(val alias: String, val iconRes: Int, val labelRes: Int, val previewRes: Int? = null) {
    /*
     * One icon per look, and the same eight the themes are named for. The icon
     * and the theme are separate choices: picking an icon changes the launcher
     * entry and nothing else, and changing the theme changes the colours and
     * nothing else. Neither moves the other, so any pair is allowed.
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
    ;

    private fun component(context: Context) =
        ComponentName(context.packageName, "com.music.bitchord.$alias")

    companion object {
        /**
         * The old icon set had more aliases than this one. Someone who had picked
         * a removed one (and so had Default switched off) would be left with no
         * launcher entry after updating; this puts Default back in that case.
         */
        fun repair(context: Context) {
            val pm = context.packageManager
            val anyOn = entries.any {
                pm.getComponentEnabledSetting(it.component(context)) ==
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            }
            val defaultOff = pm.getComponentEnabledSetting(Dark.component(context)) ==
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            if (!anyOn && defaultOff) apply(context, Dark)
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
