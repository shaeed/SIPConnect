package com.shaeed.fcmclient.util

import android.content.Context
import android.content.Intent
import android.util.Log
import android.widget.Toast
import androidx.core.net.toUri
import com.shaeed.fcmclient.data.PrefKeys
import com.shaeed.fcmclient.data.SharedPreferences
import com.shaeed.fcmclient.data.VoipApp

/**
 * Single place that resolves "which SIP client should handle this" and launches it.
 *
 * Every package queried here must also be listed in `<queries>` in AndroidManifest.xml, otherwise
 * package visibility on API 30+ makes the app look uninstalled.
 */
object VoipAppHelper {
    private const val TAG = "VoipAppHelper"

    fun getSelectedApp(context: Context): VoipApp =
        VoipApp.fromKey(SharedPreferences.getKeyValue(context, PrefKeys.VOIP_APP))

    fun setSelectedApp(context: Context, app: VoipApp) {
        SharedPreferences.saveKeyValue(context, PrefKeys.VOIP_APP, app.key)
    }

    fun isInstalled(context: Context, app: VoipApp): Boolean =
        context.packageManager.getLaunchIntentForPackage(app.packageName) != null

    /** Opens the selected client with no number — the incoming-call hand-off. */
    fun openApp(context: Context) {
        val app = getSelectedApp(context)
        val launchIntent = context.packageManager.getLaunchIntentForPackage(app.packageName)
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launchIntent)
        } else {
            toastNotInstalled(context, app)
        }
    }

    /**
     * Opens the selected client with [phoneNumber] pre-filled.
     *
     * ZoIPer answers ACTION_DIAL on a tel: URI; Linphone registers ACTION_VIEW on some builds, so
     * both are tried before falling back to opening the app without the number.
     */
    fun dial(context: Context, phoneNumber: String) {
        val app = getSelectedApp(context)
        val uri = "tel:$phoneNumber".toUri()

        for (action in listOf(Intent.ACTION_DIAL, Intent.ACTION_VIEW)) {
            val intent = Intent(action, uri).apply { setPackage(app.packageName) }
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
                return
            }
        }

        val launchIntent = context.packageManager.getLaunchIntentForPackage(app.packageName)
        if (launchIntent != null) {
            Log.d(TAG, "${app.displayName} accepted neither DIAL nor VIEW for tel:, opening plain")
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launchIntent)
            Toast.makeText(
                context,
                "${app.displayName} can't pre-fill numbers. Dial $phoneNumber manually.",
                Toast.LENGTH_LONG
            ).show()
        } else {
            toastNotInstalled(context, app)
        }
    }

    private fun toastNotInstalled(context: Context, app: VoipApp) {
        Toast.makeText(context, "${app.displayName} not installed.", Toast.LENGTH_LONG).show()
    }
}
