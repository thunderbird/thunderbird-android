package net.thunderbird.feature.mail.folder

import net.thunderbird.core.architecture.model.LegacyEntityIdFactory

/**
 * Factory for creating [FolderId] values.
 */
public object LegacyFolderIdFactory : LegacyEntityIdFactory<FolderId>(
    entityByteRepresentation = ByteRepresentation.FOLDERS,
    fromUuid = ::FolderId,
)
