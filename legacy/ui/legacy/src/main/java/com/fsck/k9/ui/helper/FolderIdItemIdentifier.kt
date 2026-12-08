package com.fsck.k9.ui.helper

import kotlin.uuid.ExperimentalUuidApi
import net.thunderbird.feature.mail.folder.FolderId

/**
 * Returns a number that identifies this folder's row in a list.
 *
 * Lists with stable IDs need a numeric ID per row. It is derived from both halves of the folder ID and only used to
 * tell rows apart; it is not the folder's database ID and must not be stored or passed on.
 */
@OptIn(ExperimentalUuidApi::class)
internal fun FolderId.toItemIdentifier(): Long {
    return value.toLongs { mostSignificantBits, leastSignificantBits -> mostSignificantBits xor leastSignificantBits }
}
