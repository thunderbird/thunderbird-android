package net.thunderbird.feature.account

import net.thunderbird.core.architecture.model.BaseUuidIdentifierFactory

/**
 * Factory object for creating unique identifiers for [Account] instances.
 */
object AccountIdFactory : BaseUuidIdentifierFactory<AccountId>(::AccountId)
