package app.k9mail.feature.widget.unread

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.account.AccountIdFactory
import net.thunderbird.feature.account.UnifiedAccountId
import net.thunderbird.feature.mail.folder.FolderId
import net.thunderbird.feature.mail.folder.FolderIdFactory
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
                configuration.folderId?.let { toStoredFolderId(it, configuration.accountId) },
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
            ?.let { value -> fromStoredFolderId(value, accountId) }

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

    companion object {
        internal const val PREFS_VERSION = 3
        internal const val PREF_VERSION_KEY = "version"

        private const val PREFS_NAME = "unread_widget_configuration.xml"

        private const val PREF_PREFIX_KEY = "unread_widget."
        private const val PREF_FOLDER_ID_SUFFIX_KEY = ".folder_id"

        /**
         * Converts a folder ID to its stored form: a folder backed by legacy storage is stored as its legacy number,
         * the format older versions wrote and can read; any other folder as its [FolderId] text.
         *
         * The legacy number is read back as a folder of the account with the given [accountId], so a folder backed by
         * legacy storage of another account is rejected.
         */
        internal fun toStoredFolderId(folderId: FolderId, accountId: AccountId): String {
            return if (LegacyFolderIdFactory.isLegacy(folderId)) {
                require(LegacyFolderIdFactory.belongsToAccount(folderId, accountId.value)) {
                    "Folder ID does not belong to this account"
                }
                LegacyFolderIdFactory.toLegacyId(folderId).toString()
            } else {
                folderId.toString()
            }
        }

        /**
         * Reads a stored folder ID: a number is a legacy folder of the account with the given [accountId], any other
         * text a [FolderId]. Returns `null` for a number that is no legacy ID, such as a negative number, for a number
         * stored for [UnifiedAccountId], which has no legacy folders, or for unreadable text.
         */
        internal fun fromStoredFolderId(value: String, accountId: AccountId): FolderId? {
            val legacyFolderId = value.toLongOrNull()
            return if (legacyFolderId != null) {
                legacyFolderId
                    .takeIf { accountId != UnifiedAccountId && LegacyFolderIdFactory.isValidLegacyId(it) }
                    ?.let { LegacyFolderIdFactory.of(accountId.value, it) }
            } else {
                runCatching { FolderIdFactory.of(value) }.getOrNull()
            }
        }
    }
}

data class UnreadWidgetConfiguration(val appWidgetId: Int, val accountId: AccountId, val folderId: FolderId?)
