package expo.modules.alternateappicons

import android.content.ComponentName
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.os.Build

private const val MAIN_ACTIVITY_NAME = "MainActivity"
private const val DEFAULT_ALIAS_NAME = "MainActivityDefault"

/** Every launcher icon is an alias of MainActivity, and only the alias of the current icon is enabled. */
internal class AppIconManager(context: Context) {
  private val packageManager = context.packageManager
  private val packageName = context.packageName

  private val aliases = packageManager
    .getPackageInfo(packageName, PackageManager.GET_ACTIVITIES or PackageManager.MATCH_DISABLED_COMPONENTS)
    .activities
    .orEmpty()
    .filter { it.targetActivity?.substringAfterLast('.') == MAIN_ACTIVITY_NAME && it.simpleName.startsWith(MAIN_ACTIVITY_NAME) }

  private val defaultAlias = aliases.firstOrNull { it.simpleName == DEFAULT_ALIAS_NAME }

  private val alternateAlias
    get() = aliases.firstOrNull { it != defaultAlias && getState(it.name) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED }

  val iconName: String?
    get() = alternateAlias?.simpleName?.removePrefix(MAIN_ACTIVITY_NAME)

  fun setIcon(iconName: String?) {
    val targetName = if (iconName == null) DEFAULT_ALIAS_NAME else "$MAIN_ACTIVITY_NAME$iconName"
    val target = requireNotNull(aliases.firstOrNull { it.simpleName == targetName }) { "Unknown app icon: $iconName" }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      packageManager.setComponentEnabledSettings(
        aliases.map {
          PackageManager.ComponentEnabledSetting(getComponent(it.name), getTargetState(it, target), PackageManager.DONT_KILL_APP)
        }
      )
      return
    }

    // Enable the new icon first, so that the app never leaves the launcher
    for (alias in aliases.sortedByDescending { it == target }) {
      setState(alias.name, getTargetState(alias, target))
    }
  }

  /**
   * Up to 8.0.0, picking an icon disabled MainActivity, and Android keeps that state across app updates.
   * This has to run before the activity starts, because AppCompat reads its manifest entry at that point.
   */
  fun restoreMainActivity() {
    val mainActivityName = defaultAlias?.targetActivity ?: return

    if (getState(mainActivityName) == PackageManager.COMPONENT_ENABLED_STATE_DISABLED) {
      setState(mainActivityName, PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
    }
  }

  /** The default alias did not exist up to 8.0.0, so it shows up next to the picked icon after the update. */
  fun hideDuplicateDefaultIcon() {
    if (defaultAlias != null && alternateAlias != null) {
      setState(defaultAlias.name, PackageManager.COMPONENT_ENABLED_STATE_DISABLED)
    }
  }

  private val ActivityInfo.simpleName
    get() = name.substringAfterLast('.')

  private fun getComponent(name: String) = ComponentName(packageName, name)

  private fun getState(name: String) = packageManager.getComponentEnabledSetting(getComponent(name))

  private fun setState(name: String, state: Int) =
    packageManager.setComponentEnabledSetting(getComponent(name), state, PackageManager.DONT_KILL_APP)

  private fun getTargetState(alias: ActivityInfo, target: ActivityInfo) =
    if (alias == target) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED
}
