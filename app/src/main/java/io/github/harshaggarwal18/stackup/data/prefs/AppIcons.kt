package io.github.harshaggarwal18.stackup.data.prefs

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

/** The launcher icon choices. Each (icon, background) pair is one activity-alias in the manifest. */
enum class AppIcon(val key: String, val title: String) {
    BUDDY("Buddy", "Plate Buddy"),
    FLEX("Flex", "Buddy flexing"),
    COACH("Coach", "Coach waving"),
    THUMBS("Thumbs", "Coach thumbs up"),
}

data class IconChoice(val icon: AppIcon, val background: Boolean)

/** Switches the home-screen icon by enabling one launcher alias and disabling the rest. */
object AppIcons {
    private const val NS = "io.github.harshaggarwal18.stackup"
    val DEFAULT = IconChoice(AppIcon.BUDDY, background = true)

    fun aliasClass(choice: IconChoice): String =
        if (choice == DEFAULT) "$NS.MainActivity" else "$NS.Icon${choice.icon.key}${if (choice.background) "" else "Clear"}"

    val all: List<IconChoice> = AppIcon.entries.flatMap { listOf(IconChoice(it, true), IconChoice(it, false)) }

    fun current(context: Context): IconChoice {
        val pm = context.packageManager
        return all.firstOrNull { ch ->
            when (pm.getComponentEnabledSetting(ComponentName(context, aliasClass(ch)))) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
                PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> ch == DEFAULT
                else -> false
            }
        } ?: DEFAULT
    }

    /** Enables [choice] first, then disables the others, so there is never a moment without a launcher entry. */
    fun apply(context: Context, choice: IconChoice) {
        if (current(context) == choice) return
        val pm = context.packageManager
        val target = ComponentName(context, aliasClass(choice))
        val others = all.filter { it != choice }.map { ComponentName(context, aliasClass(it)) }
        if (Build.VERSION.SDK_INT >= 33) {
            pm.setComponentEnabledSettings(
                listOf(PackageManager.ComponentEnabledSetting(target, PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)) +
                    others.map { PackageManager.ComponentEnabledSetting(it, PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP) },
            )
        } else {
            pm.setComponentEnabledSetting(target, PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
            others.forEach { pm.setComponentEnabledSetting(it, PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP) }
        }
    }
}
