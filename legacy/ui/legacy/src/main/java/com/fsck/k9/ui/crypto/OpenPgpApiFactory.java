package com.fsck.k9.ui.crypto;


import android.content.Context;

import net.thunderbird.components.core.logging.Logger;
import org.openintents.openpgp.util.OpenPgpApi;
import org.openintents.openpgp.IOpenPgpService2;


public class OpenPgpApiFactory {
    private final Logger logger;

    public OpenPgpApiFactory(Logger logger) {
        this.logger = logger;
    }

    OpenPgpApi createOpenPgpApi(Context context, IOpenPgpService2 service) {
        return new OpenPgpApi(context, service, logger);
    }
}
