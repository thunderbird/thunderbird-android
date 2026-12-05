package app.k9mail.featureflag

import net.thunderbird.core.featureflag.model.AppVariantOverrides
import net.thunderbird.core.featureflag.model.FlagOverrides

internal class K9MailOverridesFactory : AppVariantOverrides.Factory {
    override fun create(wrapper: Map<String, FlagOverrides>): AppVariantOverrides {
        return K9MailOverrides(wrapper)
    }
}
