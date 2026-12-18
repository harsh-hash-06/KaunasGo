package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.DeepPurple
import com.example.ui.theme.PrimaryPurple

@Composable
fun KaunasGoLogo(
    size: Dp = 56.dp,
    withPurpleBadge: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val cornerRadius = size * 0.28f
    if (withPurpleBadge) {
        Box(
            modifier = modifier
                .size(size)
                .shadow(
                    elevation = 6.dp,
                    shape = RoundedCornerShape(cornerRadius),
                    ambientColor = DeepPurple.copy(alpha = 0.26f),
                    spotColor = DeepPurple.copy(alpha = 0.26f),
                )
                .clip(RoundedCornerShape(cornerRadius))
                .background(Brush.linearGradient(listOf(PrimaryPurple, DeepPurple)))
                .padding(size * 0.14f)
                .testTag("kaunasgo_brand_logo"),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_kaunasgo_logo),
                contentDescription = stringResource(R.string.app_name),
                modifier = Modifier.fillMaxSize(),
            )
        }
    } else {
        Image(
            painter = painterResource(id = R.drawable.ic_kaunasgo_logo),
            contentDescription = stringResource(R.string.app_name),
            modifier = modifier
                .size(size)
                .testTag("kaunasgo_brand_logo"),
        )
    }
}
