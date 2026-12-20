package app.wheretowatch

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.appcompat.app.AlertDialog

/** Opens a service's app on the TV. TMDB has no links to titles inside apps, so it opens the app's home screen. */
object Launcher {

    /** Launchable apps on this TV, sorted by name (this app excluded). */
    fun installedApps(pm: PackageManager, self: String): List<InstalledApp> {
        val found = LinkedHashMap<String, InstalledApp>()
        for (category in listOf(Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER)) {
            val query = Intent(Intent.ACTION_MAIN).addCategory(category)
            for (ri in pm.queryIntentActivities(query, 0)) {
                val pkg = ri.activityInfo.packageName
                if (pkg == self || pkg in found) continue
                found[pkg] = InstalledApp(ri.loadLabel(pm).toString(), pkg)
            }
        }
        return found.values.sortedBy { it.label.lowercase() }
    }

    /** Opens the provider's app: the one the user chose, else a name match, else asks. */
    fun open(activity: Activity, provider: Provider, titleName: String) {
        val prefs = App.instance.prefs
        val apps = installedApps(activity.packageManager, activity.packageName)
        val chosen = prefs.appFor[provider.id]?.let { pkg -> apps.firstOrNull { it.pkg == pkg } }
        val app = chosen ?: AppMatch.find(provider.name, apps)
        if (app == null) choose(activity, provider, titleName, apps) else launch(activity, app, titleName)
    }

    /** Lets the user pick which installed app opens this provider, and remembers it. */
    fun choose(activity: Activity, provider: Provider, titleName: String,
               apps: List<InstalledApp> = installedApps(activity.packageManager, activity.packageName)) {
        if (apps.isEmpty()) {
            Toast.makeText(activity, activity.getString(R.string.no_apps), Toast.LENGTH_LONG).show()
            return
        }
        AlertDialog.Builder(activity)
            .setTitle(activity.getString(R.string.choose_app, provider.name))
            .setItems(apps.map { it.label }.toTypedArray()) { _, which ->
                val app = apps[which]
                App.instance.prefs.appFor = App.instance.prefs.appFor + (provider.id to app.pkg)
                launch(activity, app, titleName)
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun launch(activity: Activity, app: InstalledApp, titleName: String) {
        val pm = activity.packageManager
        val intent = pm.getLeanbackLaunchIntentForPackage(app.pkg) ?: pm.getLaunchIntentForPackage(app.pkg)
        if (intent == null) {
            Toast.makeText(activity, activity.getString(R.string.cannot_open, app.label), Toast.LENGTH_LONG).show()
            return
        }
        Toast.makeText(activity, activity.getString(R.string.opening, app.label, titleName), Toast.LENGTH_LONG).show()
        try {
            activity.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            Toast.makeText(activity, activity.getString(R.string.cannot_open, app.label) + "\n" + e.message, Toast.LENGTH_LONG).show()
        }
    }
}
