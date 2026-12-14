package net.thunderbird.core.architecture.model

import kotlin.uuid.Uuid
import org.jetbrains.annotations.VisibleForTesting

/**
 * Abstract factory providing bidirectional conversion between legacy [Long] identifiers and
 * UUID-based entity identifiers.
 *
 * Legacy IDs must be non-negative because they originate from database primary keys, and must fit into 48 bits.
 *
 * Legacy IDs are encoded as UUIDv8 using the layout `D3ADC0D3-KKKK-8TKK-VKKK-LLLLLLLLLLLL`, where:
 *
 * - `D3ADC0D3` marks the legacy range.
 * - `K` holds the 38-bit account key, derived from the account ID with [accountKeyOf], so that legacy IDs of different
 * accounts differ. It is spread over bytes 4-5, byte 7 and the lower 14 bits of bytes 8-9. It is `0` for identifiers
 * created without an account, which is also the layout of identifiers created before the account key existed.
 * - `8` is the UUID version and `T` the entity type as defined by [ByteRepresentation].
 * - `V` starts with the UUID variant bits `10`.
 * - `LLLLLLLLLLLL` holds the legacy [Long].
 *
 * The account key only tells legacy IDs of different accounts apart until the legacy database is replaced. It is not
 * meant to be read as the account an identifier belongs to after that.
 *
 * @param TEntityId The type of entity identifier produced by this factory.
 * @param entityByteRepresentation The byte representation identifying the entity type in the encoding.
 * @see ByteRepresentation
 * @see LegacyRange
 */
abstract class LegacyEntityIdFactory<TEntityId : BaseUuidIdentifier>(
    private val entityByteRepresentation: ByteRepresentation,
    private val fromUuid: (Uuid) -> TEntityId,
) {
    /**
     * Creates an entity identifier encoding the given legacy numeric ID without an account.
     *
     * Identifiers created this way are only unique within one account. Use the overload with an account ID where the
     * account is known.
     *
     * @param legacyId The non-negative legacy numeric identifier to encode.
     * @return An entity identifier containing the encoded legacy ID.
     * @throws IllegalArgumentException If [legacyId] is negative or does not fit into 48 bits.
     */
    fun of(legacyId: Long): TEntityId = create(accountKey = NO_ACCOUNT_KEY, legacyId = legacyId)

    /**
     * Creates an entity identifier encoding the given legacy numeric ID of the account with the given account ID.
     *
     * Legacy numeric IDs are only unique within one account. The account key derived from the account ID makes the
     * identifier unique across accounts.
     *
     * @param accountUuid The UUID of the account ID the legacy ID belongs to.
     * @param legacyId The non-negative legacy numeric identifier to encode.
     * @return An entity identifier containing the encoded account key and legacy ID.
     * @throws IllegalArgumentException If the account ID has no usable account key (see [accountKeyOf]), or [legacyId]
     *   is negative or does not fit into 48 bits.
     */
    fun of(accountUuid: Uuid, legacyId: Long): TEntityId {
        val accountKey = accountKeyOf(accountUuid)
        require(accountKey != NO_ACCOUNT_KEY) { "Account ID has no usable account key" }
        return create(accountKey = accountKey, legacyId = legacyId)
    }

    private fun create(accountKey: Long, legacyId: Long): TEntityId {
        require(legacyId >= 0) { "Legacy IDs must be non-negative" }
        require(legacyId <= MAX_LEGACY_ID) { "Legacy IDs must fit into 48 bits" }
        return fromUuid(generateUuid(accountKey, legacyId))
    }

    /**
     * Checks whether a legacy numeric ID can be encoded: it must be non-negative and fit into 48 bits.
     *
     * @param legacyId The legacy numeric identifier to check.
     * @return `true` if [of] accepts [legacyId].
     */
    fun isValidLegacyId(legacyId: Long): Boolean = legacyId in 0..MAX_LEGACY_ID

    /**
     * Decodes the legacy numeric ID previously encoded by [of].
     *
     * @param id The entity identifier to decode.
     * @return The legacy numeric identifier extracted from the UUID.
     */
    fun toLegacyId(id: TEntityId): Long =
        id.value.toLongs { _, leastSignificantBits -> leastSignificantBits and MAX_LEGACY_ID }

    /**
     * Checks whether an identifier was created with an account, as opposed to [of] without an account or before the
     * account key existed.
     *
     * @param id The entity identifier to check.
     * @return `true` if the identifier carries an account key.
     */
    fun hasAccount(id: TEntityId): Boolean = accountKeyOfId(id) != NO_ACCOUNT_KEY

    /**
     * Checks whether an identifier was created with the given account ID.
     *
     * @param id The entity identifier to check.
     * @param accountUuid The UUID of the account ID to compare with.
     * @return `true` if the identifier carries the account key of [accountUuid]. Always `false` for identifiers
     *   created without an account.
     */
    fun belongsToAccount(id: TEntityId, accountUuid: Uuid): Boolean {
        val accountKey = accountKeyOfId(id)
        return accountKey != NO_ACCOUNT_KEY && accountKey == accountKeyOf(accountUuid)
    }

    /**
     * Checks whether an entity identifier encodes a legacy numeric ID, by verifying the legacy range marker, the UUID
     * version and variant, and the entity type.
     *
     * @param id The entity identifier to check.
     * @return `true` if the identifier encodes a legacy ID, `false` otherwise.
     */
    @Suppress("MagicNumber") // Bit masks and shifts of the UUID layout
    fun isLegacy(id: TEntityId): Boolean {
        return id.value.toLongs { mostSignificantBits, leastSignificantBits ->
            val range = mostSignificantBits ushr 32
            val version = (mostSignificantBits ushr 12) and 0xFL
            val type = (mostSignificantBits ushr 8) and 0xFL
            val variant = leastSignificantBits ushr 62
            range == LegacyRange.bytes &&
                version == UUID_VERSION &&
                variant == UUID_VARIANT &&
                ByteRepresentation.entries.any { it.type == type }
        }
    }

    @Suppress("MagicNumber") // Bit masks and shifts of the UUID layout
    private fun accountKeyOfId(id: TEntityId): Long =
        id.value.toLongs { mostSignificantBits, leastSignificantBits ->
            (((mostSignificantBits ushr 16) and 0xFFFFL) shl 22) or
                ((mostSignificantBits and 0xFFL) shl 14) or
                ((leastSignificantBits ushr 48) and 0x3FFFL)
        }

    /**
     * Encodes a legacy ID into a UUID with the layout described in the class documentation.
     *
     * @param accountKey The 38-bit account key, or [NO_ACCOUNT_KEY].
     * @param legacyId The legacy numeric identifier to encode.
     * @return A UUID encoding the account key, the legacy ID and the entity type.
     */
    @Suppress("MagicNumber") // Bit masks and shifts of the UUID layout
    private fun generateUuid(accountKey: Long, legacyId: Long): Uuid {
        val mostSignificantBits = (LegacyRange.bytes shl 32) or
            (((accountKey ushr 22) and 0xFFFFL) shl 16) or
            entityByteRepresentation.bytes.toLong() or
            ((accountKey ushr 14) and 0xFFL)
        val leastSignificantBits = (UUID_VARIANT shl 62) or
            ((accountKey and 0x3FFFL) shl 48) or
            legacyId
        return Uuid.fromLongs(mostSignificantBits, leastSignificantBits)
    }

    /**
     * Unique byte markers distinguishing the entity types encoded in legacy UUID-based identifiers.
     *
     * @property bytes The UUID version and the entity type, written to bytes 6-7 of the UUID. The lower byte is `00`,
     *   the place of bits 21-14 of the account key.
     */
    enum class ByteRepresentation(val bytes: Int) {
        MESSAGE(bytes = 0x8000),
        MESSAGE_PARTS(bytes = 0x8100),
        THREADS(bytes = 0x8200),
        FOLDERS(bytes = 0x8300),
        FOLDERS_EXTRA_VALUES(bytes = 0x8400),
        OUTBOX_STATE(bytes = 0x8500),
        PENDING_COMMANDS(bytes = 0x8600),
        NOTIFICATIONS(bytes = 0x8700),
        ;

        /**
         * The entity type: the lower nibble of byte 6.
         */
        @Suppress("MagicNumber") // Bit masks and shifts of the UUID layout
        internal val type: Long
            get() = ((bytes ushr 8) and 0xF).toLong()

        @VisibleForTesting
        internal fun toHexString(): String = bytes.toHexString(format = DefaultHexFormat)
    }

    @JvmInline
    internal value class LegacyRange(val bytes: Long) {
        override fun toString(): String = bytes.toHexString(format = DefaultHexFormat)
    }

    companion object {
        /**
         * The account key of identifiers created without an account.
         */
        const val NO_ACCOUNT_KEY = 0L

        /**
         * The 38 bits of the account key.
         */
        private const val ACCOUNT_KEY_MASK = (1L shl 38) - 1

        /**
         * The largest legacy numeric ID that fits into the 48 bits of bytes 10-15.
         */
        private const val MAX_LEGACY_ID = 0x0000_FFFF_FFFF_FFFFL

        /**
         * The UUID version of legacy identifiers (UUIDv8, custom layout).
         */
        private const val UUID_VERSION = 8L

        /**
         * The UUID variant bits `10` of legacy identifiers.
         */
        private const val UUID_VARIANT = 0b10L

        /**
         * Returns the account key of the account with the given account ID: the lower 38 bits of the second half of its
         * UUID, which are random for UUIDv4 and UUIDv7 account IDs.
         *
         * The account key `0` is reserved for identifiers created without an account. If the lower 38 bits of the
         * second half are `0`, the lower 38 bits of the first half are used instead. They contain the UUID version, so
         * they are not `0` for UUIDv4 and UUIDv7 account IDs. This keeps accounts that existed before the account key
         * usable.
         *
         * Account creation and settings import reject an account ID whose key is `0` or equals the key of another
         * account, until the legacy database is replaced. Accounts that existed before the account key are not checked,
         * so two of them can share a key. Callers must not route an identifier to an account by its key alone.
         *
         * @param accountUuid The UUID of the account ID.
         * @return The 38-bit account key, or [NO_ACCOUNT_KEY] if both halves have no usable bits.
         */
        fun accountKeyOf(accountUuid: Uuid): Long =
            accountUuid.toLongs { mostSignificantBits, leastSignificantBits ->
                val accountKey = leastSignificantBits and ACCOUNT_KEY_MASK
                if (accountKey != NO_ACCOUNT_KEY) accountKey else mostSignificantBits and ACCOUNT_KEY_MASK
            }

        /**
         * Checks whether an account ID can be used for a new account: its account key must not be `0`, the key
         * reserved for identifiers created without an account, and must differ from the account keys of the existing
         * accounts.
         *
         * Only needed until the legacy database is replaced. Identifiers created after that carry no account key.
         *
         * @param accountUuid The UUID of the account ID to check.
         * @param existingAccountUuids The UUIDs of the account IDs of the existing accounts.
         * @return `true` if the account ID can be used.
         */
        fun isUsableAccountId(accountUuid: Uuid, existingAccountUuids: Collection<Uuid>): Boolean {
            val accountKey = accountKeyOf(accountUuid)
            return accountKey != NO_ACCOUNT_KEY && existingAccountUuids.none { accountKeyOf(it) == accountKey }
        }

        /**
         * Magic number used to identify UUIDs that encode legacy numeric identifiers.
         *
         * This constant is embedded in the most significant bits of UUIDs created from
         * legacy IDs, allowing the factory to distinguish between newly generated UUIDs
         * and those converted from legacy numeric identifiers.
         */
        @VisibleForTesting
        internal val LegacyRange = LegacyRange(bytes = 0xD3ADC0D3)
        private val DefaultHexFormat = HexFormat {
            number { removeLeadingZeros = true }
        }
    }
}
