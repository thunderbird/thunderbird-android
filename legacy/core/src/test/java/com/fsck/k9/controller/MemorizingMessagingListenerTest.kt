package com.fsck.k9.controller

import app.k9mail.legacy.message.controller.SimpleMessagingListener
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.containsExactlyInAnyOrder
import assertk.assertions.isEmpty
import kotlin.test.Test
import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.account.AccountIdFactory
import net.thunderbird.feature.mail.folder.FolderId
import net.thunderbird.feature.mail.folder.LegacyFolderIdFactory

class MemorizingMessagingListenerTest {
    private val testSubject = MemorizingMessagingListener()
    private val other = RecordingMessagingListener()

    @Test
    fun `refreshOther should replay nothing when no sync was observed`() {
        // Act
        testSubject.refreshOther(other)

        // Assert
        assertThat(other.events).isEmpty()
    }

    @Test
    fun `refreshOther should ignore a missing listener`() {
        // Arrange
        testSubject.synchronizeMailboxStarted(ACCOUNT_ID, FOLDER_ID)

        // Act
        testSubject.refreshOther(null)

        // Assert
        assertThat(other.events).isEmpty()
    }

    @Test
    fun `refreshOther should replay a started sync after the finished ones`() {
        // Arrange
        testSubject.synchronizeMailboxStarted(ACCOUNT_ID, OTHER_FOLDER_ID)
        testSubject.synchronizeMailboxFinished(ACCOUNT_ID, FOLDER_ID)

        // Act
        testSubject.refreshOther(other)

        // Assert
        assertThat(other.events).containsExactly(
            Event.Finished(ACCOUNT_ID, FOLDER_ID),
            Event.Started(ACCOUNT_ID, OTHER_FOLDER_ID),
        )
    }

    @Test
    fun `refreshOther should replay a started sync`() {
        // Arrange
        testSubject.synchronizeMailboxStarted(ACCOUNT_ID, FOLDER_ID)

        // Act
        testSubject.refreshOther(other)

        // Assert
        assertThat(other.events).containsExactly(Event.Started(ACCOUNT_ID, FOLDER_ID))
    }

    @Test
    fun `refreshOther should replay the progress of a started sync after the start`() {
        // Arrange
        testSubject.synchronizeMailboxStarted(ACCOUNT_ID, FOLDER_ID)
        testSubject.synchronizeMailboxProgress(ACCOUNT_ID, FOLDER_ID, 3, 10)

        // Act
        testSubject.refreshOther(other)

        // Assert
        assertThat(other.events).containsExactly(
            Event.Started(ACCOUNT_ID, FOLDER_ID),
            Event.Progress(ACCOUNT_ID, FOLDER_ID, completed = 3, total = 10),
        )
    }

    @Test
    fun `refreshOther should not replay progress when a sync was started again`() {
        // Arrange
        testSubject.synchronizeMailboxStarted(ACCOUNT_ID, FOLDER_ID)
        testSubject.synchronizeMailboxProgress(ACCOUNT_ID, FOLDER_ID, 3, 10)
        testSubject.synchronizeMailboxStarted(ACCOUNT_ID, FOLDER_ID)

        // Act
        testSubject.refreshOther(other)

        // Assert
        assertThat(other.events).containsExactly(Event.Started(ACCOUNT_ID, FOLDER_ID))
    }

    @Test
    fun `refreshOther should replay a finished sync`() {
        // Arrange
        testSubject.synchronizeMailboxStarted(ACCOUNT_ID, FOLDER_ID)
        testSubject.synchronizeMailboxFinished(ACCOUNT_ID, FOLDER_ID)

        // Act
        testSubject.refreshOther(other)

        // Assert
        assertThat(other.events).containsExactly(Event.Finished(ACCOUNT_ID, FOLDER_ID))
    }

    @Test
    fun `refreshOther should replay a failed sync with its message`() {
        // Arrange
        testSubject.synchronizeMailboxStarted(ACCOUNT_ID, FOLDER_ID)
        testSubject.synchronizeMailboxFailed(ACCOUNT_ID, FOLDER_ID, FAILURE_MESSAGE)

        // Act
        testSubject.refreshOther(other)

        // Assert
        assertThat(other.events).containsExactly(Event.Failed(ACCOUNT_ID, FOLDER_ID, FAILURE_MESSAGE))
    }

    @Test
    fun `refreshOther should replay the state of each folder`() {
        // Arrange
        testSubject.synchronizeMailboxFinished(ACCOUNT_ID, FOLDER_ID)
        testSubject.synchronizeMailboxFailed(ACCOUNT_ID, OTHER_FOLDER_ID, FAILURE_MESSAGE)

        // Act
        testSubject.refreshOther(other)

        // Assert
        assertThat(other.events).containsExactlyInAnyOrder(
            Event.Finished(ACCOUNT_ID, FOLDER_ID),
            Event.Failed(ACCOUNT_ID, OTHER_FOLDER_ID, FAILURE_MESSAGE),
        )
    }

    @Test
    fun `removeAccount should forget the state of that account only`() {
        // Arrange
        testSubject.synchronizeMailboxFinished(ACCOUNT_ID, FOLDER_ID)
        testSubject.synchronizeMailboxFinished(OTHER_ACCOUNT_ID, FOLDER_ID)

        // Act
        testSubject.removeAccount(ACCOUNT_ID)
        testSubject.refreshOther(other)

        // Assert
        assertThat(other.events).containsExactly(Event.Finished(OTHER_ACCOUNT_ID, FOLDER_ID))
    }

    private sealed interface Event {
        data class Started(val accountId: AccountId, val folderId: FolderId) : Event
        data class Progress(val accountId: AccountId, val folderId: FolderId, val completed: Int, val total: Int) :
            Event

        data class Finished(val accountId: AccountId, val folderId: FolderId) : Event
        data class Failed(val accountId: AccountId, val folderId: FolderId, val message: String?) : Event
    }

    private class RecordingMessagingListener : SimpleMessagingListener() {
        val events = mutableListOf<Event>()

        override fun synchronizeMailboxStarted(accountId: AccountId, folderId: FolderId) {
            events += Event.Started(accountId, folderId)
        }

        override fun synchronizeMailboxProgress(accountId: AccountId, folderId: FolderId, completed: Int, total: Int) {
            events += Event.Progress(accountId, folderId, completed, total)
        }

        override fun synchronizeMailboxFinished(accountId: AccountId, folderId: FolderId) {
            events += Event.Finished(accountId, folderId)
        }

        override fun synchronizeMailboxFailed(accountId: AccountId, folderId: FolderId, message: String?) {
            events += Event.Failed(accountId, folderId, message)
        }
    }

    private companion object {
        const val FAILURE_MESSAGE = "failure"

        val ACCOUNT_ID = AccountIdFactory.create()
        val OTHER_ACCOUNT_ID = AccountIdFactory.create()
        val FOLDER_ID = LegacyFolderIdFactory.of(1L)
        val OTHER_FOLDER_ID = LegacyFolderIdFactory.of(2L)
    }
}
