package com.xzyht.notifyrelay.shared.ui.guide

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun GuideCompletePage(
    requiredGranted: Boolean,
    onBackToPermissions: () -> Unit,
    onEnter: () -> Unit,
) {
    val colorScheme = MiuixTheme.colorScheme
    GuideScaffold(delayMillis = 300) { revealed ->
        Spacer(modifier = Modifier.weight(1f))

        GuideReveal(visible = revealed, durationMillis = 800) {
            GuideBrandHeader(
                title = "设置完成",
                subtitle = "NotifyRelay 已准备就绪",
            )
        }

        Spacer(modifier = Modifier.weight(1f))

        Button(
            onClick = {
                if (requiredGranted) {
                    onEnter()
                } else {
                    onBackToPermissions()
                }
            },
            modifier =
                Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 50.dp),
            minWidth = 0.dp,
            minHeight = 50.dp,
        ) {
            Text(
                text = if (requiredGranted) "进入 NotifyRelay" else "返回权限设置",
                style = MiuixTheme.textStyles.button,
            )
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}
