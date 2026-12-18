package net.thunderbird.core.architecture.model

import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.hasMessage
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotEqualTo
import assertk.assertions.isTrue
import kotlin.test.Test
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import net.thunderbird.core.architecture.model.LegacyEntityIdFactory.ByteRepresentation

@OptIn(ExperimentalUuidApi::class)
class LegacyEntityIdFactoryTest {

    @Test
    fun `of should generate UUID following the documented byte layout when given a legacy id`() {
        // Arrange
        val byteRepresentation = ByteRepresentation.MESSAGE
        val testSubject = TestLegacyEntityIdFactory(byteRepresentation)
        val legacyId = 12345L
        val expectedUuid = buildExpectedUuid(
            upper16BytesAsString = "0000",
            lower48BytesAsString = "000000003039",
            byteRepresentation = byteRepresentation,
        )

        // Act
        val id = testSubject.of(legacyId)

        // Assert
        assertThat(id.toString()).isEqualTo(expectedUuid)
    }

    @Test
    fun `of should generate UUID with only fixed marker bytes when given a zero legacy id`() {
        // Arrange
        val byteRepresentation = ByteRepresentation.THREADS
        val testSubject = TestLegacyEntityIdFactory(byteRepresentation)
        val legacyId = 0L
        val expectedUuid = buildExpectedUuid(
            upper16BytesAsString = "0000",
            lower48BytesAsString = "000000000000",
            byteRepresentation = byteRepresentation,
        )

        // Act
        val id = testSubject.of(legacyId)

        // Assert
        assertThat(id.toString()).isEqualTo(expectedUuid)
    }

    @Test
    fun `of should embed entity byte representation in the UUID when given different entity types`() {
        // Arrange
        val messageByteRepresentation = ByteRepresentation.MESSAGE
        val messageFactory = TestLegacyEntityIdFactory(messageByteRepresentation)
        val notificationsByteRepresentation = ByteRepresentation.NOTIFICATIONS
        val notificationFactory = TestLegacyEntityIdFactory(notificationsByteRepresentation)
        val legacyId = 1L
        val messageUuid = buildExpectedUuid(
            upper16BytesAsString = "0000",
            lower48BytesAsString = "000000000001",
            byteRepresentation = messageByteRepresentation,
        )
        val notificationsUuid = buildExpectedUuid(
            upper16BytesAsString = "0000",
            lower48BytesAsString = "000000000001",
            byteRepresentation = notificationsByteRepresentation,
        )

        // Act
        val messageId = messageFactory.of(legacyId)
        val notificationId = notificationFactory.of(legacyId)

        // Assert
        assertThat(messageId.toString()).isEqualTo(messageUuid)
        assertThat(notificationId.toString()).isEqualTo(notificationsUuid)
    }

    @Test
    fun `of should reject legacy ids that do not fit into 48 bits`() {
        // Arrange
        val testSubject = TestLegacyEntityIdFactory()

        // Act & Assert
        assertFailure { testSubject.of(legacyId = 281_474_976_710_656L) }.isInstanceOf<IllegalArgumentException>()
        assertFailure { testSubject.of(accountUuid = Uuid.random(), legacyId = Long.MAX_VALUE) }
            .isInstanceOf<IllegalArgumentException>()
    }

    @Test
    fun `isValidLegacyId should only accept non-negative ids that fit into 48 bits`() {
        // Arrange
        val testSubject = TestLegacyEntityIdFactory()

        // Act & Assert
        assertThat(testSubject.isValidLegacyId(0L)).isTrue()
        assertThat(testSubject.isValidLegacyId(281_474_976_710_655L)).isTrue()
        assertThat(testSubject.isValidLegacyId(281_474_976_710_656L)).isFalse()
        assertThat(testSubject.isValidLegacyId(-1L)).isFalse()
    }

    @Test
    fun `of should spread the account key over the documented bits when given an account id`() {
        // Arrange
        val testSubject = TestLegacyEntityIdFactory(ByteRepresentation.MESSAGE)
        // The lower 38 bits of the second half are 0x123456789a
        val accountUuid = Uuid.parse("00000000-0000-7000-8000-00123456789a")

        // Act
        val id = testSubject.of(accountUuid = accountUuid, legacyId = 12345L)

        // Assert
        assertThat(id.toString()).isEqualTo("d3adc0d3-48d1-8059-b89a-000000003039")
    }

    @Test
    fun `of should create equal ids for the same account and different ids for different accounts`() {
        // Arrange
        val testSubject = TestLegacyEntityIdFactory()
        val accountUuid1 = Uuid.random()
        val accountUuid2 = Uuid.random()

        // Act
        val id1 = testSubject.of(accountUuid = accountUuid1, legacyId = 42L)
        val id1Again = testSubject.of(accountUuid = accountUuid1, legacyId = 42L)
        val id2 = testSubject.of(accountUuid = accountUuid2, legacyId = 42L)

        // Assert
        assertThat(id1).isEqualTo(id1Again)
        assertThat(id1).isNotEqualTo(id2)
        assertThat(id1).isNotEqualTo(testSubject.of(legacyId = 42L))
    }

    @Test
    fun `of should reject an account id without usable account key bits in either half`() {
        // Arrange
        val testSubject = TestLegacyEntityIdFactory()
        val accountUuid = Uuid.parse("33333300-0000-0000-8000-000000000000")

        // Act & Assert
        assertFailure { testSubject.of(accountUuid = accountUuid, legacyId = 1L) }
            .isInstanceOf<IllegalArgumentException>()
            .hasMessage("Account ID has no usable account key")
    }

    @Test
    fun `of should use the account key of the first half for an account id whose second half has a key of 0`() {
        // Arrange
        val testSubject = TestLegacyEntityIdFactory()
        val accountUuid = Uuid.parse("0193a5f0-1234-7abc-8000-000000000000")

        // Act
        val id = testSubject.of(accountUuid = accountUuid, legacyId = 42L)

        // Assert
        assertThat(testSubject.hasAccount(id)).isTrue()
        assertThat(testSubject.belongsToAccount(id, accountUuid)).isTrue()
        assertThat(testSubject.belongsToAccount(id, Uuid.random())).isFalse()
        assertThat(testSubject.toLegacyId(id)).isEqualTo(42L)
    }

    @Test
    fun `of should create equal ids for existing accounts that share an account key`() {
        // Arrange
        val testSubject = TestLegacyEntityIdFactory()
        val accountUuid1 = Uuid.parse("11111111-1111-7111-8111-00123456789a")
        val accountUuid2 = Uuid.parse("22222222-2222-7222-8222-00123456789a")

        // Act
        val id1 = testSubject.of(accountUuid = accountUuid1, legacyId = 42L)
        val id2 = testSubject.of(accountUuid = accountUuid2, legacyId = 42L)

        // Assert
        // Accounts that existed before the account key are not checked for collisions, so their ids cannot be routed
        // to an account by the account key alone.
        assertThat(id1).isEqualTo(id2)
        assertThat(testSubject.belongsToAccount(id1, accountUuid2)).isTrue()
    }

    @Test
    fun `toLegacyId should return the legacy id when given an id with an account`() {
        // Arrange
        val testSubject = TestLegacyEntityIdFactory()
        val id = testSubject.of(accountUuid = Uuid.random(), legacyId = 281_474_976_710_655L)

        // Act
        val result = testSubject.toLegacyId(id)

        // Assert
        assertThat(result).isEqualTo(281_474_976_710_655L)
    }

    @Test
    fun `belongsToAccount should only return true for the account the id was created with`() {
        // Arrange
        val testSubject = TestLegacyEntityIdFactory()
        val accountUuid = Uuid.random()
        val id = testSubject.of(accountUuid = accountUuid, legacyId = 42L)

        // Act & Assert
        assertThat(testSubject.belongsToAccount(id, accountUuid)).isTrue()
        assertThat(testSubject.belongsToAccount(id, Uuid.random())).isFalse()
        assertThat(testSubject.belongsToAccount(testSubject.of(legacyId = 42L), accountUuid)).isFalse()
    }

    @Test
    fun `hasAccount should tell ids created with and without an account apart`() {
        // Arrange
        val testSubject = TestLegacyEntityIdFactory()

        // Act & Assert
        assertThat(testSubject.hasAccount(testSubject.of(accountUuid = Uuid.random(), legacyId = 42L))).isTrue()
        assertThat(testSubject.hasAccount(testSubject.of(legacyId = 42L))).isFalse()
    }

    @Test
    fun `isLegacy should return true when given an id created with an account`() {
        // Arrange
        val testSubject = TestLegacyEntityIdFactory()
        val id = testSubject.of(accountUuid = Uuid.random(), legacyId = 42L)

        // Act
        val result = testSubject.isLegacy(id)

        // Assert
        assertThat(result).isTrue()
    }

    @Test
    fun `an id created before the account key existed should be read as legacy id without an account`() {
        // Arrange
        val testSubject = TestLegacyEntityIdFactory()
        val id = TestEntityId(Uuid.parse("d3adc0d3-0000-8000-8000-00000000002a"))

        // Act & Assert
        assertThat(testSubject.isLegacy(id)).isTrue()
        assertThat(testSubject.hasAccount(id)).isFalse()
        assertThat(testSubject.toLegacyId(id)).isEqualTo(42L)
        assertThat(id).isEqualTo(testSubject.of(legacyId = 42L))
    }

    @Test
    fun `isUsableAccountId should reject account ids without usable key and keys of existing accounts`() {
        // Arrange
        val accountUuid = Uuid.parse("11111111-1111-7111-8111-00123456789a")
        val collidingAccountUuid = Uuid.parse("22222222-2222-7222-8222-00123456789a")
        val reservedKeyAccountUuid = Uuid.parse("33333300-0000-0000-8000-000000000000")
        val firstHalfKeyAccountUuid = Uuid.parse("00000000-0000-7000-8000-000000000000")
        val collidingWithFirstHalfKeyAccountUuid = Uuid.parse("ffffffff-ffff-7fff-8fff-c00000007000")

        // Act & Assert
        assertThat(LegacyEntityIdFactory.isUsableAccountId(accountUuid, listOf(Uuid.random()))).isTrue()
        assertThat(LegacyEntityIdFactory.isUsableAccountId(collidingAccountUuid, listOf(accountUuid))).isFalse()
        assertThat(LegacyEntityIdFactory.isUsableAccountId(reservedKeyAccountUuid, emptyList())).isFalse()
        assertThat(LegacyEntityIdFactory.isUsableAccountId(firstHalfKeyAccountUuid, emptyList())).isTrue()
        assertThat(
            LegacyEntityIdFactory.isUsableAccountId(
                firstHalfKeyAccountUuid,
                listOf(collidingWithFirstHalfKeyAccountUuid),
            ),
        ).isFalse()
    }

    @Test
    fun `accountKeyOf should return the lower 38 bits of the second half of the account id`() {
        // Arrange
        val accountUuid = Uuid.parse("ffffffff-ffff-7fff-bfff-ffc0000000ff")

        // Act
        val result = LegacyEntityIdFactory.accountKeyOf(accountUuid)

        // Assert
        assertThat(result).isEqualTo(0xFFL)
    }

    @Test
    fun `accountKeyOf should return the lower 38 bits of the first half when those of the second half are 0`() {
        // Arrange
        val accountUuid = Uuid.parse("0193a5f0-1234-7abc-8000-000000000000")

        // Act
        val result = LegacyEntityIdFactory.accountKeyOf(accountUuid)

        // Assert
        assertThat(result).isEqualTo(0x30_1234_7ABCL)
    }

    @Test
    fun `toLegacyId should return the original id when round tripping legacy ids of varying sizes`() {
        // Arrange
        val testSubject = TestLegacyEntityIdFactory()
        val legacyIds = listOf(
            0L,
            1L,
            42L,
            255L, // 2^8 - 1
            65_535L, // 2^16 - 1
            65_536L, // 2^16
            16_777_215L, // 2^24 - 1
            4_294_967_295L, // 2^32 - 1
            4_294_967_296L, // 2^32
            281_474_976_710_655L, // 2^48 - 1
        )

        legacyIds.forEach { legacyId ->
            // Act
            val result = testSubject.toLegacyId(testSubject.of(legacyId))

            // Assert
            assertThat(result).isEqualTo(legacyId)
        }
    }

    @Test
    fun `isLegacy should return true when given an id created by of`() {
        // Arrange
        val testSubject = TestLegacyEntityIdFactory(byteRepresentation = ByteRepresentation.MESSAGE)
        val id = testSubject.of(legacyId = 1L)

        // Act
        val result = testSubject.isLegacy(id)

        // Assert
        assertThat(result).isTrue()
    }

    @Test
    fun `isLegacy should return true when given an id created by a factory with a different entity type`() {
        // Arrange
        val messageFactory = TestLegacyEntityIdFactory(byteRepresentation = ByteRepresentation.MESSAGE)
        val folderFactory = TestLegacyEntityIdFactory(byteRepresentation = ByteRepresentation.FOLDERS)
        val folderId = folderFactory.of(legacyId = 1L)

        // Act
        val result = messageFactory.isLegacy(folderId)

        // Assert
        assertThat(result).isTrue()
    }

    @Test
    fun `isLegacy should return false when given a random UUID not following the legacy layout`() {
        // Arrange
        val byteRepresentation = ByteRepresentation.MESSAGE
        val testSubject = TestLegacyEntityIdFactory(byteRepresentation)
        val id = TestEntityId(Uuid.random())

        // Act
        val result = testSubject.isLegacy(id)

        // Assert
        assertThat(result).isFalse()
    }

    @Test
    fun `of should reject negative legacy ids`() {
        // Arrange
        val testSubject = TestLegacyEntityIdFactory()
        // Act & Assert
        assertFailure { testSubject.of(legacyId = -1L) }.isInstanceOf<IllegalArgumentException>()
    }

    private fun buildExpectedUuid(
        upper16BytesAsString: String,
        lower48BytesAsString: String,
        byteRepresentation: ByteRepresentation,
    ): String = buildString {
        append(LegacyEntityIdFactory.LegacyRange)
        append("-")
        append(upper16BytesAsString)
        append("-")
        append(byteRepresentation.toHexString())
        append("-")
        append("8000")
        append("-")
        append(lower48BytesAsString)
    }

    private class TestEntityId(value: Uuid) : BaseUuidIdentifier(value)

    private class TestLegacyEntityIdFactory(
        byteRepresentation: ByteRepresentation = ByteRepresentation.MESSAGE,
    ) : LegacyEntityIdFactory<TestEntityId>(byteRepresentation, ::TestEntityId)
}
