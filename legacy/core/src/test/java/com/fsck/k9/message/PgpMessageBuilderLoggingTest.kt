package com.fsck.k9.message

import android.content.Intent
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import com.fsck.k9.K9RobolectricTest
import com.fsck.k9.TestCoreResourceProvider
import com.fsck.k9.autocrypt.AutocryptGossipHeader
import com.fsck.k9.autocrypt.AutocryptGossipHeaderParser
import com.fsck.k9.autocrypt.AutocryptOpenPgpApiInteractor
import com.fsck.k9.autocrypt.AutocryptOperations
import com.fsck.k9.mail.BoundaryGenerator
import com.fsck.k9.mail.internet.MessageIdGenerator
import com.fsck.k9.mail.internet.MimeBodyPart
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.flow.Flow
import net.thunderbird.components.core.logging.testing.TestLogger
import net.thunderbird.core.preference.GeneralSettings
import net.thunderbird.core.preference.GeneralSettingsManager
import net.thunderbird.feature.mail.message.composer.signature.HtmlSignatureSanitizer
import org.junit.Test
import org.openintents.openpgp.util.OpenPgpApi
import org.robolectric.RuntimeEnvironment

class PgpMessageBuilderLoggingTest : K9RobolectricTest() {
    private val logger = TestLogger()
    private val openPgpApi = FakeOpenPgpApi()
    private val gossipHeaderParser = AutocryptGossipHeaderParser(TestLogger())
    private val testSubject = PgpMessageBuilder(
        MessageIdGenerator.getInstance(),
        BoundaryGenerator.getInstance(),
        AutocryptOperations.getInstance(TestLogger()),
        AutocryptOpenPgpApiInteractor.getInstance(),
        TestCoreResourceProvider(),
        UnusedGeneralSettingsManager(),
        logger,
        HtmlSignatureSanitizer { it },
    ).apply {
        setOpenPgpApi(openPgpApi)
    }

    @Test
    fun `missing gossip keys log recipient positions without addresses`() {
        // Arrange
        val addresses = arrayOf("first@example.org", "second@example.org")
        val bodyPart = MimeBodyPart()

        // Act
        testSubject.addAutocryptGossipHeadersToPart(bodyPart, addresses)

        // Assert
        assertThat(logger.events.map { it.message }).containsExactly(
            "Failed fetching gossip key material for recipient 1 of 2",
            "Failed fetching gossip key material for recipient 2 of 2",
        )
        assertThat(gossipHeaderParser.getAllAutocryptGossipHeaders(bodyPart)).isEmpty()
    }

    @Test
    fun `missing gossip key does not prevent adding headers for other recipients`() {
        // Arrange
        val addresses = arrayOf("first@example.org", "second@example.org", "third@example.org")
        val keyMaterial = byteArrayOf(1, 2, 3)
        val bodyPart = MimeBodyPart()
        openPgpApi.keysByAddress[addresses[0]] = keyMaterial
        openPgpApi.keysByAddress[addresses[2]] = keyMaterial

        // Act
        testSubject.addAutocryptGossipHeadersToPart(bodyPart, addresses)

        // Assert
        assertThat(logger.events.map { it.message }).containsExactly(
            "Failed fetching gossip key material for recipient 2 of 3",
        )
        assertThat(gossipHeaderParser.getAllAutocryptGossipHeaders(bodyPart)).containsExactly(
            AutocryptGossipHeader(addresses[0], keyMaterial),
            AutocryptGossipHeader(addresses[2], keyMaterial),
        )
    }

    @Test
    fun `successful gossip key lookup does not log an error`() {
        // Arrange
        val addresses = arrayOf("first@example.org")
        val keyMaterial = byteArrayOf(1, 2, 3)
        val bodyPart = MimeBodyPart()
        openPgpApi.keysByAddress[addresses[0]] = keyMaterial

        // Act
        testSubject.addAutocryptGossipHeadersToPart(bodyPart, addresses)

        // Assert
        assertThat(logger.events).isEmpty()
        assertThat(gossipHeaderParser.getAllAutocryptGossipHeaders(bodyPart)).containsExactly(
            AutocryptGossipHeader(addresses[0], keyMaterial),
        )
    }

    private class FakeOpenPgpApi : OpenPgpApi(RuntimeEnvironment.getApplication(), null, TestLogger()) {
        val keysByAddress = mutableMapOf<String, ByteArray>()

        override fun executeApi(data: Intent, input: InputStream?, output: OutputStream): Intent {
            val keyMaterial = keysByAddress[data.getStringExtra(EXTRA_USER_ID)]
                ?: return Intent().putExtra(RESULT_CODE, RESULT_CODE_ERROR)

            output.write(keyMaterial)
            return Intent().putExtra(RESULT_CODE, RESULT_CODE_SUCCESS)
        }
    }

    private class UnusedGeneralSettingsManager : GeneralSettingsManager {
        @Deprecated("Use getConfig instead")
        override fun getSettings(): GeneralSettings = error("Not used by gossip header generation")

        @Deprecated("Use getConfigFlow instead")
        override fun getSettingsFlow(): Flow<GeneralSettings> = error("Not used by gossip header generation")

        override fun getConfig(): GeneralSettings = error("Not used by gossip header generation")
        override fun getConfigFlow(): Flow<GeneralSettings> = error("Not used by gossip header generation")
        override fun save(config: GeneralSettings) = error("Not used by gossip header generation")
    }
}
