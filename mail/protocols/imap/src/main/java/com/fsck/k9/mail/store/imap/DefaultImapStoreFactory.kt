package com.fsck.k9.mail.store.imap

import com.fsck.k9.mail.ServerSettings
import com.fsck.k9.mail.oauth.OAuth2TokenProvider
import com.fsck.k9.mail.ssl.TrustedSocketFactory
import net.thunderbird.components.core.logging.Logger

class DefaultImapStoreFactory: ImapStoreFactory {
    override fun create(
        serverSettings: ServerSettings,
        config: ImapStoreConfig,
        trustedSocketFactory: TrustedSocketFactory,
        oauthTokenProvider: OAuth2TokenProvider?,
        logger: Logger,
    ): ImapStore {
        return RealImapStore(serverSettings, config, trustedSocketFactory, oauthTokenProvider, logger)
    }
}
