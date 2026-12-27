package com.safemode.safekeepingforxc2.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.safemode.safekeepingforxc2.ui.theme.GameIcon

/** An icon beside a name. It says nothing the text doesn't, so screen readers skip it. */
@Composable
fun GameIconImage(icon: GameIcon, modifier: Modifier = Modifier, size: Dp = 28.dp, tint: Color = LocalContentColor.current) {
    Icon(
        painter = painterResource(icon.drawable),
        contentDescription = null,
        tint = if (icon.isArt) Color.Unspecified else tint,
        modifier = modifier.size(size)
    )
}
