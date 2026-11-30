package notifyrelay.shared.ui.dialog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import notifyrelay.shared.ui.common.AppDialog
import notifyrelay.shared.ui.common.AppDialogButton
import notifyrelay.shared.ui.common.AppTextField
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 为包名过滤后添加关键词的弹窗
 */
@Composable
fun AddKeywordDialog(
    showDialog: MutableState<Boolean>,
    packageName: String,
    initialKeyword: String = "",
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colorScheme = MiuixTheme.colorScheme
    val textStyles = MiuixTheme.textStyles
    val keywordState = rememberTextFieldState(initialKeyword)

    AppDialog(show = showDialog.value, title = "为包名添加关键词(可选)", summary = null, onDismissRequest = onDismiss, content = {
        Column {
            Text(packageName, style = textStyles.body2, color = colorScheme.primary)
            AppTextField(
                state = keywordState,
                label = "关键词(可选)",
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                AppDialogButton(
                    text = "确定",
                    primary = true,
                    onClick = {
                        onConfirm(keywordState.text.toString().trim())
                        onDismiss()
                    },
                )
                AppDialogButton(
                    text = "取消",
                    onClick = onDismiss,
                )
            }
        }
    })
}
