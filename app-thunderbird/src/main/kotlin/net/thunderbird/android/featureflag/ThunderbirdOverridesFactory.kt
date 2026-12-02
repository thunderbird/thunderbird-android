package net.thunderbird.android.featureflag

import net.thunderbird.core.featureflag.model.AppVariantOverrides
import net.thunderbird.core.featureflag.model.FlagOverrides

internal class ThunderbirdOverridesFactory : AppVariantOverrides.Factory {
    override fun create(
        wrapper: Map<String, FlagOverrides>,
    ): AppVariantOverrides = ThunderbirdOverrides(wrapper)
}
