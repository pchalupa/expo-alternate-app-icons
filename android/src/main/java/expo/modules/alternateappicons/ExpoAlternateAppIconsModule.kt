package expo.modules.alternateappicons

import expo.modules.kotlin.exception.Exceptions
import expo.modules.kotlin.functions.Coroutine
import expo.modules.kotlin.modules.Module
import expo.modules.kotlin.modules.ModuleDefinition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ExpoAlternateAppIconsModule : Module() {
  private val appIconManager
    get() = AppIconManager(appContext.reactContext ?: throw Exceptions.ReactContextLost())

  override fun definition() = ModuleDefinition {
    Name("ExpoAlternateAppIcons")

    Constants(
      "supportsAlternateIcons" to true
    )

    Function("getAppIconName") { appIconManager.iconName }

    AsyncFunction("setAlternateAppIcon").Coroutine { iconName: String? ->
      withContext(Dispatchers.Main) {
        appIconManager.run {
          setIcon(iconName)
          this.iconName
        }
      }
    }
  }
}
