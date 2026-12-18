package app.k9mail.legacy.message.controller

import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.hasMessage
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.account.AccountIdFactory
import net.thunderbird.feature.mail.folder.FolderIdFactory
import net.thunderbird.feature.mail.folder.LegacyFolderIdFactory
import org.junit.Test

class MessageReferenceTest {

    private val accountId = AccountIdFactory.of("01a0e8d7-87dc-74a4-a52c-3f507c6dc02c")

    @Test
    fun checkIdentityStringFromMessageReference() {
        val messageReference = MessageReference(accountId, LegacyFolderIdFactory.of(accountId.value, 2), "10101010")

        val serialized = messageReference.toIdentityString()

        assertThat(serialized).isEqualTo("#:MDFhMGU4ZDctODdkYy03NGE0LWE1MmMtM2Y1MDdjNmRjMDJj:Mg==:MTAxMDEwMTA=")
    }

    @Test
    fun parseIdentityString() {
        val result = MessageReference.parse("#:MDFhMGU4ZDctODdkYy03NGE0LWE1MmMtM2Y1MDdjNmRjMDJj:Mg==:MTAxMDEwMTA=")

        assertThat(result).isNotNull().given { messageReference ->
            assertThat(messageReference.accountId).isEqualTo(accountId)
            assertThat(messageReference.folderId).isEqualTo(LegacyFolderIdFactory.of(accountId.value, 2))
            assertThat(messageReference.uid).isEqualTo("10101010")
        }
    }

    @Test
    fun parseIdentityStringContainingBadVersionNumber() {
        val messageReference = MessageReference.parse("@:byBoYWkh:MTAxMDEwMTA=")

        assertThat(messageReference).isNull()
    }

    @Test
    fun parseIdentityStringContainingInvalidAccountId() {
        val messageReference = MessageReference.parse("#:bm90LWEtdXVpZA==:Mg==:MTAxMDEwMTA=")

        assertThat(messageReference).isNull()
    }

    @Test
    fun parseIdentityStringContainingNegativeFolderId() {
        val messageReference = MessageReference.parse(
            "#:MDFhMGU4ZDctODdkYy03NGE0LWE1MmMtM2Y1MDdjNmRjMDJj:LTE=:MTAxMDEwMTA=",
        )

        assertThat(messageReference).isNull()
    }

    @Test
    fun parseIdentityStringContainingFolderIdThatDoesNotFitIntoLegacyFolderId() {
        val messageReference = MessageReference.parse(
            "#:MDFhMGU4ZDctODdkYy03NGE0LWE1MmMtM2Y1MDdjNmRjMDJj:MjgxNDc0OTc2NzEwNjU2:MTAxMDEwMTA=",
        )

        assertThat(messageReference).isNull()
    }

    @Test
    fun parseIdentityStringContainingNonNumericFolderId() {
        val messageReference = MessageReference.parse(
            "#:MDFhMGU4ZDctODdkYy03NGE0LWE1MmMtM2Y1MDdjNmRjMDJj:YWJj:MTAxMDEwMTA=",
        )

        assertThat(messageReference).isNull()
    }

    @Test
    fun parseIdentityStringContainingAccountIdWithoutAccountKey() {
        val messageReference = MessageReference.parse(
            "#:MDAwMDAwMDAtMDAwMC0wMDAwLTAwMDAtMDAwMDAwMDAwMDAw:Mg==:MTAxMDEwMTA=",
        )

        assertThat(messageReference).isNull()
    }

    @Test
    fun checkIdentityStringFromMessageReferenceWithFolderIdNotBackedByLegacyStorage() {
        val messageReference = MessageReference(accountId, FolderIdFactory.create(), "10101010")

        assertFailure {
            messageReference.toIdentityString()
        }.isInstanceOf<IllegalArgumentException>()
    }

    @Test
    fun checkIdentityStringFromMessageReferenceWithFolderIdOfAnotherAccount() {
        val otherFolderId = LegacyFolderIdFactory.of(AccountIdFactory.create().value, 2)
        val messageReference = MessageReference(accountId, otherFolderId, "10101010")

        assertFailure {
            messageReference.toIdentityString()
        }.isInstanceOf<IllegalArgumentException>().hasMessage("Folder ID does not belong to this account")
    }

    @Test
    fun parseNullIdentityString() {
        val messageReference = MessageReference.parse(null)

        assertThat(messageReference).isNull()
    }

    @Test
    fun checkMessageReferenceWithChangedUid() {
        val messageReferenceOne = MessageReference(accountId, LegacyFolderIdFactory.of(accountId.value, 1), "uid")

        val messageReference = messageReferenceOne.withModifiedUid("---")

        assertThat(messageReference.accountId).isEqualTo(accountId)
        assertThat(messageReference.folderId).isEqualTo(LegacyFolderIdFactory.of(accountId.value, 1))
        assertThat(messageReference.uid).isEqualTo("---")
    }

    @Test
    fun alternativeEquals() {
        val messageReference = MessageReference(accountId, LegacyFolderIdFactory.of(accountId.value, 1), "uid")

        val equalsResult = messageReference.equals(accountId, LegacyFolderIdFactory.of(accountId.value, 1), "uid")

        assertThat(equalsResult).isTrue()
    }
}
