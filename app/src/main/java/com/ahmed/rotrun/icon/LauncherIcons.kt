package com.ahmed.rotrun.icon

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.ahmed.rotrun.R

/** Activity-alias launcher icons. Enable the chosen alias before disabling the others. */
object LauncherIcons {
    val order = listOf("Default", "Grassy", "Spark", "Zen", "Scholar", "Cosmic")

    fun preview(name: String): Int = when (name) {
        "Grassy" -> R.drawable.ic_icon_preview_grassy
        "Spark" -> R.drawable.ic_icon_preview_spark
        "Zen" -> R.drawable.ic_icon_preview_zen
        "Scholar" -> R.drawable.ic_icon_preview_scholar
        "Cosmic" -> R.drawable.ic_icon_preview_cosmic
        else -> R.drawable.ic_icon_preview_default
    }

    fun apply(context: Context, name: String) {
        val chosenName = if (name in order) name else "Default"
        val manager = context.packageManager
        runCatching {
            manager.setComponentEnabledSetting(
                component(context, chosenName),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP,
            )
            order.filter { it != chosenName }.forEach { other ->
                manager.setComponentEnabledSetting(
                    component(context, other),
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP,
                )
            }
        }
    }

    private fun component(context: Context, name: String): ComponentName =
        ComponentName(context.packageName, "com.ahmed.rotrun.icon.$name")
}
