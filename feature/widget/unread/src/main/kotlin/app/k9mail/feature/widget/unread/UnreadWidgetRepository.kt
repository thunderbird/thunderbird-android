package app.k9mail.feature.widget.unread

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.account.AccountIdFactory
import net.thunderbird.feature.mail.folder.FolderId
import net.thunderbird.feature.mail.folder.LegacyFolderIdFactory

internal class UnreadWidgetRepository(
    private val context: Context,
    private val dataRetriever: UnreadWidgetDataProvider,
    private val migrations: UnreadWidgetMigrations,
) {

    fun saveWidgetConfiguration(configuration: UnreadWidgetConfiguration) {
        val appWidgetId = configuration.appWidgetId
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit {
            putString(PREF_PREFIX_KEY + appWidgetId, configuration.accountId.toString())
            putString(
                PREF_PREFIX_KEY + appWidgetId + PREF_FOLDER_ID_SUFFIX_KEY,
                configuration.folderId?.let(::toStoredFolderId),
            )
        }
    }

    @Suppress("ReturnCount")
    suspend fun getWidgetData(appWidgetId: Int): UnreadWidgetData? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        val version = prefs.getInt(PREF_VERSION_KEY, 1)
        if (version != PREFS_VERSION) {
            upgradePreferences(version, prefs)
        }

        val accountIdRaw = prefs.getString(PREF_PREFIX_KEY + appWidgetId, null) ?: return null
        val accountId = runCatching { AccountIdFactory.of(accountIdRaw) }.getOrNull() ?: return null
        val folderId = prefs.getString(PREF_PREFIX_KEY + appWidgetId + PREF_FOLDER_ID_SUFFIX_KEY, null)
            ?.toLongOrNull()
            ?.takeIf { it >= 0 }
            ?.let(LegacyFolderIdFactory::of)

        val configuration = UnreadWidgetConfiguration(appWidgetId, accountId, folderId)

        return dataRetriever.loadUnreadWidgetData(configuration)
    }

    private suspend fun upgradePreferences(version: Int, preferences: SharedPreferences) {
        if (version > PREFS_VERSION) {
            error("UnreadWidgetRepository: Version downgrades are not supported")
        } else {
            migrations.upgradePreferences(preferences, version)
        }
    }

    fun deleteWidgetConfiguration(appWidgetId: Int) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit {
            remove(PREF_PREFIX_KEY + appWidgetId)
            remove(PREF_PREFIX_KEY + appWidgetId + PREF_FOLDER_ID_SUFFIX_KEY)
        }
    }

    /**
     * The widget's stored preferences name its folder by the legacy number, like the legacy database.
     */
    private fun toStoredFolderId(folderId: FolderId): String {
        require(LegacyFolderIdFactory.isLegacy(folderId)) { "Folder ID is not backed by legacy storage" }
        return LegacyFolderIdFactory.toLegacyId(folderId).toString()
    }

    companion object {
        internal const val PREFS_VERSION = 3
        internal const val PREF_VERSION_KEY = "version"

        private const val PREFS_NAME = "unread_widget_configuration.xml"

        private const val PREF_PREFIX_KEY = "unread_widget."
        private const val PREF_FOLDER_ID_SUFFIX_KEY = ".folder_id"
    }
}

data class UnreadWidgetConfiguration(val appWidgetId: Int, val accountId: AccountId, val folderId: FolderId?)
