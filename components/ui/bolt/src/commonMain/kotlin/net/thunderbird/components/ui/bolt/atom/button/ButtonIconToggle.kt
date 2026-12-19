package net.thunderbird.components.ui.bolt.atom.button

import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilledTonalIconToggleButton as Material3FilledTonalIconToggleButton
import androidx.compose.material3.Icon as Material3Icon
import androidx.compose.material3.IconButtonDefaults as Material3IconButtonDefaults
import androidx.compose.material3.IconToggleButtonColors as Material3IconToggleButtonColors
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import net.thunderbird.components.ui.bolt.PreviewWithThemes
import net.thunderbird.components.ui.bolt.atom.icon.Icons
import net.thunderbird.components.ui.bolt.theme.BoltTheme

@Composable
fun ButtonIconToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    imageVector: ImageVector,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentDescription: String? = null,
    colors: ButtonIconToggleColors = ButtonIconToggleDefaults.buttonIconToggleColors(),
) {
    Material3FilledTonalIconToggleButton(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        enabled = enabled,
        colors = colors.toMaterial3Colors(),
    ) {
        Material3Icon(
            modifier = Modifier.size(BoltTheme.sizes.icon),
            imageVector = imageVector,
            contentDescription = contentDescription,
        )
    }
}

object ButtonIconToggleDefaults {
    @Composable
    fun buttonIconToggleColors(): ButtonIconToggleColors =
        Material3IconButtonDefaults.filledTonalIconToggleButtonColors(
            containerColor = Color.Transparent,
        ).toButtonIconToggleColors()

    @Composable
    fun buttonIconToggleColors(
        containerColor: Color = Color.Transparent,
        contentColor: Color = BoltTheme.colors.onSurfaceVariant,
        disabledContainerColor: Color = Color.Transparent,
        disabledContentColor: Color = BoltTheme.colors.onSurface.copy(alpha = 0.38f),
        checkedContainerColor: Color = BoltTheme.colors.secondaryContainer,
        checkedContentColor: Color = BoltTheme.colors.onSecondaryContainer,
    ): ButtonIconToggleColors = Material3IconButtonDefaults.filledTonalIconToggleButtonColors(
        containerColor = containerColor,
        contentColor = contentColor,
        disabledContainerColor = disabledContainerColor,
        disabledContentColor = disabledContentColor,
        checkedContainerColor = checkedContainerColor,
        checkedContentColor = checkedContentColor,
    ).toButtonIconToggleColors()
}

data class ButtonIconToggleColors(
    val containerColor: Color,
    val contentColor: Color,
    val disabledContainerColor: Color,
    val disabledContentColor: Color,
    val checkedContainerColor: Color,
    val checkedContentColor: Color,
)

internal fun ButtonIconToggleColors.toMaterial3Colors(): Material3IconToggleButtonColors =
    Material3IconToggleButtonColors(
        containerColor = containerColor,
        contentColor = contentColor,
        disabledContainerColor = disabledContainerColor,
        disabledContentColor = disabledContentColor,
        checkedContainerColor = checkedContainerColor,
        checkedContentColor = checkedContentColor,
    )

internal fun Material3IconToggleButtonColors.toButtonIconToggleColors(): ButtonIconToggleColors =
    ButtonIconToggleColors(
        containerColor = containerColor,
        contentColor = contentColor,
        disabledContainerColor = disabledContainerColor,
        disabledContentColor = disabledContentColor,
        checkedContainerColor = checkedContainerColor,
        checkedContentColor = checkedContentColor,
    )

@Composable
@Preview(showBackground = true)
internal fun ButtonIconToggleUncheckedPreview() {
    PreviewWithThemes {
        ButtonIconToggle(
            checked = false,
            onCheckedChange = { },
            imageVector = Icons.Outlined.FormatBold,
        )
    }
}

@Composable
@Preview(showBackground = true)
internal fun ButtonIconToggleCheckedPreview() {
    PreviewWithThemes {
        ButtonIconToggle(
            checked = true,
            onCheckedChange = { },
            imageVector = Icons.Outlined.FormatBold,
        )
    }
}
