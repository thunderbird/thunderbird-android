package net.thunderbird.feature.mail.folder

import net.thunderbird.core.architecture.model.BaseUuidIdentifierFactory

/**
 * Factory for creating [FolderId] values.
 */
public object FolderIdFactory : BaseUuidIdentifierFactory<FolderId>(::FolderId)
