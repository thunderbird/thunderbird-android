package com.fsck.k9.preferences

import android.util.Base64
import androidx.core.net.toUri
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import com.fsck.k9.K9RobolectricTest
import com.fsck.k9.account.FakeStorageBackedAccountManager
import com.fsck.k9.mail.AuthType
import com.fsck.k9.mail.ConnectionSecurity
import com.fsck.k9.mail.ServerSettings
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.test.runTest
import net.thunderbird.components.core.logging.testing.TestLogger
import net.thunderbird.core.android.account.AccountDefaultsProvider
import net.thunderbird.core.android.account.Identity
import net.thunderbird.feature.account.AccountIdFactory
import net.thunderbird.feature.account.storage.legacy.AccountStorageHandler
import net.thunderbird.feature.account.storage.profile.ProfileDto
import net.thunderbird.feature.mail.folder.api.data.repository.FolderQueryRepository
import kotlinx.coroutines.runBlocking
import net.thunderbird.core.android.account.LegacyAccount
import net.thunderbird.core.android.account.LegacyAccountManager
import net.thunderbird.core.common.mail.Protocols
import net.thunderbird.core.preference.storage.StorageProvider
import net.thunderbird.feature.account.storage.profile.AvatarDto
import net.thunderbird.feature.account.storage.profile.AvatarTypeDto
import net.thunderbird.feature.mail.folder.AccountFolderSettings
import net.thunderbird.feature.mail.folder.FolderRole
import net.thunderbird.feature.mail.folder.UnifiedFolderSettings
import org.jdom2.Document
import org.jdom2.Element
import org.jdom2.input.SAXBuilder
import org.junit.Before
import org.junit.Test
import org.koin.core.component.inject
import org.koin.core.context.loadKoinModules
import org.koin.dsl.module
import org.mockito.kotlin.mock
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

class SettingsExporterTest : K9RobolectricTest() {
    private val contentResolver = RuntimeEnvironment.getApplication().contentResolver
    private val storageProvider: StorageProvider by inject()
    private val accountManager: LegacyAccountManager by inject()
    private val folderSettingsProvider: FolderSettingsProvider by inject()
    private val folderQueryRepository: FolderQueryRepository by inject()
    private val accountManagerModule = module {
        single<LegacyAccountManager> {
            FakeStorageBackedAccountManager(
                storageProvider = get<StorageProvider>(),
                accountStorageHandler = get<AccountStorageHandler>(),
                accountDefaultsProvider = get<AccountDefaultsProvider>(),
            )
        }
    }
    private val testSubject by lazy {
        SettingsExporter(
            contentResolver,
            accountManager,
            storageProvider,
            folderSettingsProvider,
            folderQueryRepository,
            notificationSettingsUpdater = mock(),
            filePrefixProvider = mock(),
            logger = TestLogger(),
        )
    }

    @Before
    fun setUp() {
        loadKoinModules(accountManagerModule)
    }

    @Test
    fun `exportPreferences produces XML`() = runTest {
        // Act
        val document = exportPreferences(false, emptySet())

        // Assert
        assertThat(document.rootElement.name).isEqualTo("k9settings")
    }

    @Test
    fun `exportPreferences sets version to latest`() = runTest {
        // Act
        val document = exportPreferences(false, emptySet())

        // Assert
        assertThat(document.rootElement.getAttributeValue("version")).isEqualTo(Settings.VERSION.toString())
    }

    @Test
    fun `exportPreferences sets format to 1`() = runTest {
        // Act
        val document = exportPreferences(false, emptySet())

        // Assert
        assertThat(document.rootElement.getAttributeValue("format")).isEqualTo("1")
    }

    @Test
    fun `exportPreferences exports global settings when requested`() = runTest {
        // Act
        val document = exportPreferences(true, emptySet())

        // Assert
        assertThat(document.rootElement.getChild("global")).isNotNull()
    }

    @Test
    fun `exportPreferences ignores global settings when not requested`() = runTest {
        // Act
        val document = exportPreferences(false, emptySet())

        // Assert
        assertThat(document.rootElement.getChild("global")).isNull()
    }

    @Test
    fun `exportPreferences includes avatar image for image avatar`() = runTest {
        // Arrange
        val avatarUri = "content://test/avatar".toUri()
        val imageBytes = byteArrayOf(1, 2, 3, 4)
        val expectedEncoded = Base64.encodeToString(imageBytes, Base64.NO_WRAP)

        shadowOf(contentResolver).registerInputStream(avatarUri, imageBytes.inputStream())
        val accountUuid = saveAccount(avatarType = AvatarTypeDto.IMAGE, avatarImageUri = avatarUri.toString())

        // Act
        val document = exportPreferences(false, setOf(accountUuid))

        // Assert
        val account = document.rootElement["accounts"]["account"]
        val avatarImage = account["avatar-image"]
        assertThat(avatarImage.text).isEqualTo(expectedEncoded)
    }

    @Test
    fun `exportPreferences omits avatar image for monogram avatar`() = runTest {
        // Arrange
        val accountUuid = saveAccount(avatarType = AvatarTypeDto.MONOGRAM, avatarMonogram = "XX")

        // Act
        val document = exportPreferences(false, setOf(accountUuid))

        // Assert
        val exported = document.rootElement["accounts"]["account"]
        assertThat(exported.getChild("avatar-image")).isNull()
    }

    @Test
    fun `exportPreferences omits avatar image for placeholder URI`() = runTest {
        // Arrange
        val accountUuid = saveAccount(
            avatarType = AvatarTypeDto.IMAGE,
            avatarImageUri = AvatarDto.PLACEHOLDER_IMAGE_URI,
        )

        // Act
        val document = exportPreferences(false, setOf(accountUuid))

        // Assert
        val exported = document.rootElement["accounts"]["account"]
        assertThat(exported.getChild("avatar-image")).isNull()
    }

    @Test
    fun `exportPreferences omits avatar image for null URI`() = runTest {
        // Arrange
        val accountUuid = saveAccount(avatarType = AvatarTypeDto.IMAGE)

        // Act
        val document = exportPreferences(false, setOf(accountUuid))

        // Assert
        val exported = document.rootElement["accounts"]["account"]
        assertThat(exported.getChild("avatar-image")).isNull()
    }

    @Test
    fun `exportPreferences omits avatar image for icon avatar`() = runTest {
        // Arrange
        val accountUuid = saveAccount(avatarType = AvatarTypeDto.ICON, avatarIconName = "star")

        // Act
        val document = exportPreferences(false, setOf(accountUuid))

        // Assert
        val exported = document.rootElement["accounts"]["account"]
        assertThat(exported.getChild("avatar-image")).isNull()
    }


    @Test
    fun `exportPreferences includes unified folder settings`() = runTest {
        // Arrange
        val accountUuid = saveAccount(
            avatarType = AvatarTypeDto.MONOGRAM,
            folderSettings = AccountFolderSettings(
                unified = UnifiedFolderSettings(
                    isAccountIncluded = false,
                    excludedRoles = setOf(FolderRole.SENT),
                ),
            ),
        )

        // Act
        val document = exportPreferences(false, setOf(accountUuid))

        // Assert
        val settings = document.rootElement["accounts"]["account"]["settings"]
        val values = settings.getChildren("value").associate { it.getAttributeValue("key") to it.text }
        assertThat(values.filterKeys { it.startsWith("unifiedFolders") }).isEqualTo(
            mapOf(
                "unifiedFoldersIncluded" to "false",
                "unifiedFoldersInbox" to "true",
                "unifiedFoldersDrafts" to "true",
                "unifiedFoldersSent" to "false",
                "unifiedFoldersArchive" to "true",
                "unifiedFoldersSpam" to "true",
                "unifiedFoldersTrash" to "true",
            ),
        )
    }

    private fun exportPreferences(globalSettings: Boolean, accounts: Set<String>): Document = runBlocking {
        ByteArrayOutputStream().use { outputStream ->
            testSubject.exportPreferences(outputStream, globalSettings, accounts, includePasswords = false)
            parseXml(outputStream.toByteArray())
        }
    }

    private operator fun Element.get(name: String): Element {
        val child = getChild(name)
        assertThat(child, name = name).isNotNull()
        return child
    }

    private fun parseXml(xml: ByteArray): Document {
        return SAXBuilder().build(xml.inputStream())
    }

    private fun saveAccount(
        avatarType: AvatarTypeDto,
        avatarMonogram: String? = null,
        avatarImageUri: String? = null,
        avatarIconName: String? = null,
        folderSettings: AccountFolderSettings = AccountFolderSettings(),
    ): String {
        val accountId = AccountIdFactory.create()
        val account = LegacyAccount(
            id = accountId,
            name = "Account",
            email = "user@example.com",
            profile = ProfileDto(
                id = accountId,
                name = "Account",
                color = 0,
                avatar = AvatarDto(
                    accountId = accountId,
                    avatarType = avatarType,
                    avatarMonogram = avatarMonogram,
                    avatarImageUri = avatarImageUri,
                    avatarIconName = avatarIconName,
                ),
            ),
            incomingServerSettings = SERVER_SETTINGS,
            outgoingServerSettings = SERVER_SETTINGS,
            identities = listOf(Identity(email = "user@example.com")),
            folderSettings = folderSettings,
        )
        accountManager.createSync(account)
        return accountId.toString()
    }

    companion object {
        private val SERVER_SETTINGS = ServerSettings(
            type = Protocols.IMAP,
            host = "irrelevant",
            port = 993,
            connectionSecurity = ConnectionSecurity.SSL_TLS_REQUIRED,
            authenticationType = AuthType.PLAIN,
            username = "username",
            password = null,
            clientCertificateAlias = null,
        )
    }
}
