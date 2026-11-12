package com.fsck.k9.mail.internet

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.single
import java.io.ByteArrayInputStream
import net.thunderbird.components.core.logging.LogLevel
import net.thunderbird.components.core.logging.testing.TestLogger
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class MimeDecodingIssueTest {
    @Rule
    @JvmField
    val tempFolder = TemporaryFolder()

    private val logger = TestLogger()

    @Before
    fun setUp() {
        BinaryTempFileBody.setTempDirectory(tempFolder.root)
    }

    @Test
    fun `decodeEncodedWords should report unknown encoding`() {
        val issues = mutableListOf<MimeDecodingIssue>()

        val result = DecoderUtil.decodeEncodedWords("=?utf-8?X?abc?=", null) { issues.add(it) }

        assertThat(result).isEqualTo("=?utf-8?X?abc?=")
        assertThat(issues).containsExactly(MimeDecodingIssue.UnknownEncoding)
    }

    @Test
    fun `getSubject on parsed message should log malformed encoded word`() {
        val message = parse("Subject: =?utf-8?X?abc?=\r\n\r\nBody")

        val subject = message.subject

        assertThat(subject).isEqualTo("=?utf-8?X?abc?=")
        assertThat(logger.events).single().transform { it.level to it.tag }.isEqualTo(LogLevel.WARN to "DecoderUtil")
    }

    private fun parse(data: String): MimeMessage {
        return MimeMessage.parseMimeMessage(ByteArrayInputStream(data.toByteArray()), false, logger)
    }
}
