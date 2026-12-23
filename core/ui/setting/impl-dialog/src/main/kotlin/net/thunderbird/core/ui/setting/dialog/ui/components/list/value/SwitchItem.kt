package net.thunderbird.core.ui.setting.dialog.ui.components.list.value

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import net.thunderbird.components.ui.bolt.atom.Switch
import net.thunderbird.components.ui.bolt.atom.text.TextBodyLarge
import net.thunderbird.components.ui.bolt.atom.text.TextBodyMedium
import net.thunderbird.components.ui.bolt.theme.BoltTheme
import net.thunderbird.core.ui.setting.SettingValue

private const val DISABLED_ROW_ALPHA = 0.4f

@Composable
internal fun SwitchItem(
    setting: SettingValue.Switch,
    onSettingValueChange: (SettingValue<*>) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.alpha(if (enabled) 1f else DISABLED_ROW_ALPHA).padding(
            horizontal = BoltTheme.spacings.double,
            vertical = BoltTheme.spacings.default,
        ),
    ) {
        Column(
            Modifier.weight(1f),
        ) {
            TextBodyLarge(text = setting.title())
            setting.description()?.let {
                TextBodyMedium(text = it, color = BoltTheme.colors.onSurfaceVariant)
            }
        }
        Spacer(modifier = Modifier.width(BoltTheme.spacings.default))
        Switch(
            enabled = enabled,
            checked = setting.value,
            onCheckedChange = {
                onSettingValueChange(setting.copy(value = it))
            },
        )
    }
}
