package com.music.bitchord

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/**
 * The home-screen icon choices. Each is an `<activity-alias>` in the manifest
 * carrying the launcher intent filter; exactly one is enabled at a time.
 *
 * The glass icons are adaptive icons whose foreground already holds the finished
 * icon in its own shape (Apple squircle, Samsung squircle or Pixel circle), so
 * [previewRes] — that foreground — shows the variant as designed rather than
 * through the device's launcher mask. The first two keep yesterday's alias
 * names so a choice made before the update stays enabled.
 */
enum class AppIcon(val alias: String, val iconRes: Int, val labelRes: Int, val previewRes: Int? = null) {
    Default("LauncherDefault", R.mipmap.ic_launcher, R.string.app_icon_default),
    Sky("LauncherSky", R.mipmap.ic_nuta_sky, R.string.app_icon_sky),
    Violet("LauncherViolet", R.mipmap.ic_nuta_violet, R.string.app_icon_violet),
    Aurora("LauncherAurora", R.mipmap.ic_nuta_aurora, R.string.app_icon_aurora),
    GlassDark("LauncherGlassDark", R.mipmap.ic_nuta_glass_dark, R.string.app_icon_glass_dark_n),
    GlassClear("LauncherGlassClear", R.mipmap.ic_nuta_glass_clear, R.string.app_icon_glass_clear_n),
    NeonCyan("LauncherNeonCyan", R.mipmap.ic_nuta_neon_cyan, R.string.app_icon_neon_cyan_n),
    NeonViolet("LauncherNeonViolet", R.mipmap.ic_nuta_neon_violet, R.string.app_icon_neon_violet_n),
    Silver("LauncherNeonSilver", R.mipmap.ic_nuta_silver, R.string.app_icon_silver),
    Monochrome("LauncherMonochrome", R.mipmap.ic_nuta_mono, R.string.app_icon_themed);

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
            val defaultOff = pm.getComponentEnabledSetting(Default.component(context)) ==
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            if (!anyOn && defaultOff) apply(context, Default)
        }

        fun current(context: Context): AppIcon {
            val pm = context.packageManager
            return entries.firstOrNull {
                pm.getComponentEnabledSetting(it.component(context)) ==
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } ?: Default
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
