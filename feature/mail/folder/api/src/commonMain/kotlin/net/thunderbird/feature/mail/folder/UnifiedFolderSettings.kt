package net.thunderbird.feature.mail.folder

/**
 * Describes which of an account's special folders are part of the unified folders.
 *
 * A unified folder shows the folder with its [FolderRole] of every account. These settings let the user leave out a
 * whole account, or single roles of it.
 *
 * @property isAccountIncluded Whether the account is part of the unified folders at all.
 * @property excludedRoles The roles whose folder of this account is left out of the matching unified folder.
 */
public data class UnifiedFolderSettings(
    val isAccountIncluded: Boolean = true,
    val excludedRoles: Set<FolderRole> = emptySet(),
) {
    /**
     * Returns whether this account's folder with the given [role] is part of the matching unified folder.
     *
     * The outbox is always included, so that messages waiting to be sent are never hidden.
     */
    public fun includes(role: FolderRole): Boolean {
        return role == FolderRole.OUTBOX || (isAccountIncluded && role !in excludedRoles)
    }
}
