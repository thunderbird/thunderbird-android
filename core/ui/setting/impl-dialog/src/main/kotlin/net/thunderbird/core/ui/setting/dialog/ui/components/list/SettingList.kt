package net.thunderbird.core.ui.setting.dialog.ui.components.list

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import net.thunderbird.components.ui.bolt.atom.card.CardGroupItem
import net.thunderbird.components.ui.bolt.theme.BoltTheme
import net.thunderbird.core.ui.setting.Setting
import net.thunderbird.core.ui.setting.SettingValue
import net.thunderbird.core.ui.setting.Settings

@Composable
internal fun SettingList(
    settings: Settings,
    onItemClick: (index: Int, item: Setting) -> Unit,
    onSettingValueChange: (SettingValue<*>) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(
            start = BoltTheme.spacings.oneHalf,
            end = BoltTheme.spacings.oneHalf,
            bottom = BoltTheme.spacings.oneHalf,
        ),
    ) {
        itemsIndexed(settings) { index, setting ->
            val item = @Composable {
                SettingItem(
                    setting = setting,
                    onClick = {
                        onItemClick(index, setting)
                    },
                    onSettingValueChange = onSettingValueChange,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (setting is SettingValue<*>) {
                CardGroupItem(
                    isFirst = settings.getOrNull(index - 1) !is SettingValue<*>,
                    isLast = settings.getOrNull(index + 1) !is SettingValue<*>,
                    content = item,
                )
            } else {
                item()
            }
        }
    }
}
