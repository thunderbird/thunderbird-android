package net.thunderbird.feature.search.legacy

import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.containsExactly
import assertk.assertions.hasSize
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import net.thunderbird.feature.account.AccountIdFactory
import net.thunderbird.feature.mail.folder.FolderIdFactory
import net.thunderbird.feature.mail.folder.LegacyFolderIdFactory
import net.thunderbird.feature.mail.message.LegacyThreadIdFactory
import net.thunderbird.feature.mail.message.ThreadIdFactory
import net.thunderbird.feature.search.legacy.api.MessageSearchField
import net.thunderbird.feature.search.legacy.api.SearchAttribute
import net.thunderbird.feature.search.legacy.api.SearchCondition
import org.junit.Test

class LocalMessageSearchTest {

    @Test
    fun `should create an empty search`() {
        // Arrange & Act
        val testSubject = LocalMessageSearch()

        // Assert
        assertThat(testSubject.id).isNull()
        assertThat(testSubject.type).isEqualTo(LocalMessageSearchType.Account)
        assertThat(testSubject.isManualSearch).isEqualTo(false)
        assertThat(testSubject.accountIds).isEmpty()
        assertThat(testSubject.leafSet).isEmpty()
        assertThat(testSubject.conditions).isNotNull()
    }

    @Test
    fun `should add account id`() {
        // Arrange
        val testSubject = LocalMessageSearch()
        val accountId = AccountIdFactory.create()

        // Act
        testSubject.addAccountId(accountId)

        // Assert
        assertThat(testSubject.accountIds.toList()).containsExactly(accountId)
    }

    @Test
    fun `should add condition with AND operator`() {
        // Arrange
        val testSubject = LocalMessageSearch()
        val condition = SearchCondition(MessageSearchField.SUBJECT, SearchAttribute.CONTAINS, "test")

        // Act
        val result = testSubject.and(condition)

        // Assert
        assertThat(result).isNotNull()
        assertThat(result.operator).isEqualTo(SearchConditionTreeNode.Operator.CONDITION)
        assertThat(result.condition).isEqualTo(condition)
        assertThat(testSubject.leafSet).hasSize(1)
        assertThat(testSubject.conditions).isEqualTo(result)
    }

    @Test
    fun `should add condition with OR operator`() {
        // Arrange
        val testSubject = LocalMessageSearch()
        val condition = SearchCondition(MessageSearchField.SUBJECT, SearchAttribute.CONTAINS, "test")

        // Act
        val result = testSubject.or(condition)

        // Assert
        assertThat(result).isNotNull()
        assertThat(result.operator).isEqualTo(SearchConditionTreeNode.Operator.CONDITION)
        assertThat(result.condition).isEqualTo(condition)
        assertThat(testSubject.leafSet).hasSize(1)
        assertThat(testSubject.conditions).isEqualTo(result)
    }

    @Test
    fun `should add multiple conditions with AND operator`() {
        // Arrange
        val testSubject = LocalMessageSearch()
        val condition1 = SearchCondition(MessageSearchField.SUBJECT, SearchAttribute.CONTAINS, "test1")
        val condition2 = SearchCondition(MessageSearchField.SENDER, SearchAttribute.CONTAINS, "test2")

        // Act
        testSubject.and(condition1)
        val result = testSubject.and(condition2)

        // Assert
        assertThat(result).isNotNull()
        assertThat(result.operator).isEqualTo(SearchConditionTreeNode.Operator.AND)
        assertThat(testSubject.leafSet).hasSize(2)

        // Verify both conditions are in the leaf set
        val conditions = testSubject.leafSet.mapNotNull { it.condition }
        assertThat(conditions).contains(condition1)
        assertThat(conditions).contains(condition2)
    }

    @Test
    fun `should add multiple conditions with OR operator`() {
        // Arrange
        val testSubject = LocalMessageSearch()
        val condition1 = SearchCondition(MessageSearchField.SUBJECT, SearchAttribute.CONTAINS, "test1")
        val condition2 = SearchCondition(MessageSearchField.SENDER, SearchAttribute.CONTAINS, "test2")

        // Act
        testSubject.or(condition1)
        val result = testSubject.or(condition2)

        // Assert
        assertThat(result).isNotNull()
        assertThat(result.operator).isEqualTo(SearchConditionTreeNode.Operator.OR)
        assertThat(testSubject.leafSet).hasSize(2)

        // Verify both conditions are in the leaf set
        val conditions = testSubject.leafSet.mapNotNull { it.condition }
        assertThat(conditions).contains(condition1)
        assertThat(conditions).contains(condition2)
    }

    @Test
    fun `should add allowed folder`() {
        // Arrange
        val testSubject = LocalMessageSearch()
        val folderId = FolderIdFactory.create()

        // Act
        testSubject.addAllowedFolder(folderId)

        // Assert
        assertThat(testSubject.folderIds.toList()).containsExactly(folderId)
    }

    @Test
    fun `should name an allowed folder by its folder ID in the conditions`() {
        // Arrange
        val testSubject = LocalMessageSearch()
        val folderId = FolderIdFactory.create()

        // Act
        testSubject.addAllowedFolder(folderId)

        // Assert
        assertThat(testSubject.conditions.condition).isEqualTo(
            SearchCondition(MessageSearchField.FOLDER, SearchAttribute.EQUALS, folderId.toString()),
        )
    }

    @Test
    fun `folderIds should read a legacy folder number as a folder of the account when the search has one account`() {
        // Arrange
        val testSubject = LocalMessageSearch()
        val accountId = AccountIdFactory.create()
        testSubject.addAccountId(accountId)
        testSubject.and(SearchCondition(MessageSearchField.FOLDER, SearchAttribute.EQUALS, "42"))

        // Act
        val result = testSubject.folderIds

        // Assert
        assertThat(result).containsExactly(LegacyFolderIdFactory.of(accountId.value, 42L))
    }

    @Test
    fun `folderIds should not read a legacy folder number when the search has several accounts`() {
        // Arrange
        val testSubject = LocalMessageSearch()
        testSubject.addAccountId(AccountIdFactory.create())
        testSubject.addAccountId(AccountIdFactory.create())
        testSubject.and(SearchCondition(MessageSearchField.FOLDER, SearchAttribute.EQUALS, "42"))

        // Act
        val result = testSubject.folderIds

        // Assert
        assertThat(result).isEmpty()
    }

    @Test
    fun `folderIds should not read a number that does not fit into a legacy folder ID`() {
        // Arrange
        val testSubject = LocalMessageSearch()
        testSubject.addAccountId(AccountIdFactory.create())
        testSubject.and(SearchCondition(MessageSearchField.FOLDER, SearchAttribute.EQUALS, "281474976710656"))

        // Act
        val result = testSubject.folderIds

        // Assert
        assertThat(result).isEmpty()
    }

    @Test
    fun `threadId should read the thread ID of a thread condition`() {
        // Arrange
        val testSubject = LocalMessageSearch()
        val threadId = ThreadIdFactory.create()
        testSubject.and(SearchCondition(MessageSearchField.THREAD_ID, SearchAttribute.EQUALS, threadId.toString()))

        // Act
        val result = testSubject.threadId

        // Assert
        assertThat(result).isEqualTo(threadId)
    }

    @Test
    fun `threadId should read a legacy thread number as a thread of the account when the search has one account`() {
        // Arrange
        val testSubject = LocalMessageSearch()
        val accountId = AccountIdFactory.create()
        testSubject.addAccountId(accountId)
        testSubject.and(SearchCondition(MessageSearchField.THREAD_ID, SearchAttribute.EQUALS, "42"))

        // Act
        val result = testSubject.threadId

        // Assert
        assertThat(result).isEqualTo(LegacyThreadIdFactory.of(accountId.value, 42L))
    }

    @Test
    fun `threadId should not read a legacy thread number when the search has several accounts`() {
        // Arrange
        val testSubject = LocalMessageSearch()
        testSubject.addAccountId(AccountIdFactory.create())
        testSubject.addAccountId(AccountIdFactory.create())
        testSubject.and(SearchCondition(MessageSearchField.THREAD_ID, SearchAttribute.EQUALS, "42"))

        // Act
        val result = testSubject.threadId

        // Assert
        assertThat(result).isNull()
    }

    @Test
    fun `threadId should not read a number that does not fit into a legacy thread ID`() {
        // Arrange
        val testSubject = LocalMessageSearch()
        testSubject.addAccountId(AccountIdFactory.create())
        testSubject.and(SearchCondition(MessageSearchField.THREAD_ID, SearchAttribute.EQUALS, "281474976710656"))

        // Act
        val result = testSubject.threadId

        // Assert
        assertThat(result).isNull()
    }

    @Test
    fun `threadId should be null when no thread condition exists`() {
        // Arrange
        val testSubject = LocalMessageSearch()

        // Act
        val result = testSubject.threadId

        // Assert
        assertThat(result).isNull()
    }

    @Test
    fun `should return empty list when no folder conditions exist`() {
        // Arrange
        val testSubject = LocalMessageSearch()

        // Act
        val result = testSubject.folderIds

        // Assert
        assertThat(result).isEmpty()
    }

    @Test
    fun `should return remote search arguments when subject condition exists`() {
        // Arrange
        val testSubject = LocalMessageSearch()
        val searchValue = "test query"
        testSubject.and(MessageSearchField.SUBJECT, searchValue, SearchAttribute.CONTAINS)

        // Act
        val result = testSubject.remoteSearchArguments

        // Assert
        assertThat(result).isEqualTo(searchValue)
    }

    @Test
    fun `should return remote search arguments when sender condition exists`() {
        // Arrange
        val testSubject = LocalMessageSearch()
        val searchValue = "test@example.com"
        testSubject.and(MessageSearchField.SENDER, searchValue, SearchAttribute.CONTAINS)

        // Act
        val result = testSubject.remoteSearchArguments

        // Assert
        assertThat(result).isEqualTo(searchValue)
    }

    @Test
    fun `should return null for remote search arguments when no relevant conditions exist`() {
        // Arrange
        val testSubject = LocalMessageSearch()
        testSubject.and(MessageSearchField.FLAGGED, "1", SearchAttribute.EQUALS)

        // Act
        val result = testSubject.remoteSearchArguments

        // Assert
        assertThat(result).isEqualTo(null)
    }

    @Test
    fun `should return true for searchAllAccounts when no accounts are added`() {
        // Arrange
        val testSubject = LocalMessageSearch()

        // Act
        val result = testSubject.searchAllAccounts()

        // Assert
        assertThat(result).isTrue()
    }

    @Test
    fun `should return default condition when conditions is null`() {
        // Arrange
        val testSubject = LocalMessageSearch()

        // Act
        val result = testSubject.conditions

        // Assert
        assertThat(result).isNotNull()
        assertThat(result.operator).isEqualTo(SearchConditionTreeNode.Operator.CONDITION)
        assertThat(result.condition).isNotNull()
        assertThat(result.condition?.field).isEqualTo(MessageSearchField.SUBJECT)
        assertThat(result.condition?.attribute).isEqualTo(SearchAttribute.CONTAINS)
        assertThat(result.condition?.value).isEqualTo("")
    }
}
