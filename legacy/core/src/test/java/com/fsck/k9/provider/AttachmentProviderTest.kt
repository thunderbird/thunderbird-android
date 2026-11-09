package com.fsck.k9.provider

import android.net.Uri
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isNull
import com.fsck.k9.helper.MimeTypeUtil
import java.io.FileNotFoundException
import net.thunderbird.components.core.logging.Logger
import net.thunderbird.components.core.logging.testing.TestLogger
import net.thunderbird.core.android.testing.RobolectricTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module

class AttachmentProviderTest : RobolectricTest() {
    private lateinit var testSubject: AttachmentProvider

    @Before
    fun setUp() {
        startKoin {
            modules(
                module {
                    single<Logger> { TestLogger() }
                },
            )
        }
        testSubject = AttachmentProvider()
    }

    @After
    fun tearDown() {
        stopKoin()
    }

    @Test
    fun getTypeWithInvalidAccountIdReturnsDefaultMimeType() {
        val result = testSubject.getType(Uri.parse("content://attachmentprovider/not-a-uuid/1"))

        assertThat(result).isEqualTo(MimeTypeUtil.DEFAULT_ATTACHMENT_MIME_TYPE)
    }

    @Test
    fun queryWithInvalidAccountIdReturnsNull() {
        val result = testSubject.query(Uri.parse("content://attachmentprovider/not-a-uuid/1"), null, null, null, null)

        assertThat(result).isNull()
    }

    @Test
    fun openFileWithInvalidAccountIdThrowsFileNotFound() {
        assertFailure {
            testSubject.openFile(Uri.parse("content://attachmentprovider/not-a-uuid/1"), "r")
        }.isInstanceOf<FileNotFoundException>()
    }

    @Test
    fun getTypeWithMissingPathReturnsDefaultMimeType() {
        val result = testSubject.getType(Uri.parse("content://attachmentprovider"))

        assertThat(result).isEqualTo(MimeTypeUtil.DEFAULT_ATTACHMENT_MIME_TYPE)
    }
}
