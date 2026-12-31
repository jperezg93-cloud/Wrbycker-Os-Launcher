package com.wrbycker.os.ui.components

import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.wrbycker.os.core.theme.LocalWrbyckerPalette

/** TextButton whose label keeps WCAG AA (>= 4.5:1) over cards and dialogs in every theme. */
@Composable
fun WrbyckerTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit
) {
    TextButton(
        onClick = onClick,
        modifier = modifier,
        colors = ButtonDefaults.textButtonColors(
            contentColor = LocalWrbyckerPalette.current.primaryAccentText
        ),
        content = content
    )
}
