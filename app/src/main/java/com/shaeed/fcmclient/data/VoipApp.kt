package com.shaeed.fcmclient.data

/**
 * External SIP clients this app can hand calls off to.
 *
 * [key] is what gets persisted in SharedPreferences under [PrefKeys.VOIP_APP] — never the ordinal,
 * so reordering this enum cannot change a user's saved selection.
 */
enum class VoipApp(
    val key: String,
    val displayName: String,
    val packageName: String
) {
    ZOIPER("zoiper", "ZoIPer", "com.zoiper.android.app"),
    LINPHONE("linphone", "Linphone", "org.linphone");

    companion object {
        /** Used when nothing is saved yet, so existing installs keep their current behaviour. */
        val DEFAULT = ZOIPER

        fun fromKey(key: String?): VoipApp = entries.firstOrNull { it.key == key } ?: DEFAULT
    }
}
