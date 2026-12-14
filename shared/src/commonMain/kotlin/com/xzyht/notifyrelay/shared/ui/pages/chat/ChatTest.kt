package com.xzyht.notifyrelay.shared.ui.pages.chat

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.xzyht.notifyrelay.domain.feature.device.service.contract.DeviceChatPort
import com.xzyht.notifyrelay.domain.feature.notification.chat.ChatMemory
import com.xzyht.notifyrelay.shared.platform.port.system.LocalClipboardPort
import com.xzyht.notifyrelay.shared.platform.port.system.LocalToastPort
import com.xzyht.notifyrelay.shared.ui.common.glass.rememberAppTextFieldState
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 聊天测试页。
 *
 * 页面只负责展示与输入：发送动作经 [onSendMessage] 注入（平台侧决定发送实现），
 * 历史来自公共 [ChatMemory]。
 */
@Composable
fun UIChatTest(
    deviceManager: DeviceChatPort,
    onSendMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MiuixTheme.colorScheme
    val textStyles = MiuixTheme.textStyles
    val clipboardPort = LocalClipboardPort.current
    val toastPort = LocalToastPort.current

    val devices by deviceManager.devices.collectAsState()
    var chatInput by rememberSaveable { mutableStateOf("") }
    val chatInputState = rememberAppTextFieldState(chatInput) { chatInput = it }
    // 聊天记录由 ChatMemory 持有；这里用 saveable 的列表容器承接刷新，旋转后不先清空再重载
    val chatHistoryState = rememberSaveable { mutableStateOf<List<String>>(emptyList()) }

    LaunchedEffect(Unit) {
        chatHistoryState.value = ChatMemory.getHistory()
    }
    val notificationCallback: (String) -> Unit =
        remember {
            { _: String ->
                chatHistoryState.value = ChatMemory.getHistory()
            }
        }
    DisposableEffect(deviceManager) {
        deviceManager.registerOnNotificationDataReceived(notificationCallback)
        onDispose {
            deviceManager.unregisterOnNotificationDataReceived(notificationCallback)
        }
    }

    Column(modifier = modifier.fillMaxSize().padding(top = 8.dp)) {
        // 列表位置与首次加载标记跨旋转保留：重建后不重新滚到底部，保持用户浏览位置
        val listState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
        val chatList = chatHistoryState.value
        var firstLoad by rememberSaveable { mutableStateOf(true) }
        LaunchedEffect(chatList.size) {
            if (chatList.isNotEmpty()) {
                if (firstLoad) {
                    listState.scrollToItem(chatList.lastIndex)
                    firstLoad = false
                } else {
                    listState.animateScrollToItem(chatList.lastIndex)
                }
            }
        }

        LazyColumn(
            state = listState,
            modifier =
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
        ) {
            items(chatList) { msg ->
                val isSend = msg.startsWith("发送:")
                val display = msg.removePrefix("发送:").removePrefix("收到:").trim()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (isSend) Arrangement.End else Arrangement.Start,
                ) {
                    Surface(
                        color = if (isSend) colorScheme.primaryContainer else colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier =
                            Modifier
                                .padding(vertical = 2.dp, horizontal = 4.dp)
                                .combinedClickable(
                                    onClick = {},
                                    onLongClick = {
                                        if (clipboardPort.copyText("message", msg)) {
                                            toastPort.short("已复制原始消息到剪贴板")
                                        } else {
                                            toastPort.short("复制失败")
                                        }
                                    },
                                ),
                    ) {
                        val textToShow = if (display.isNotEmpty()) display else "(无内容)"
                        Text(
                            text = textToShow,
                            style = textStyles.body2,
                            color = if (isSend) colorScheme.onPrimaryContainer else colorScheme.onSecondaryContainer,
                            maxLines = Int.MAX_VALUE,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }

        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            TextField(
                state = chatInputState,
                modifier = Modifier.weight(1f),
                label = "输入消息...",
            )
            Button(
                onClick = {
                    onSendMessage(chatInput)
                    chatHistoryState.value = ChatMemory.getHistory()
                    chatInput = ""
                },
                enabled = devices.isNotEmpty() && chatInput.isNotBlank(),
                modifier = Modifier.align(Alignment.CenterVertically),
            ) {
                Text("发送")
            }
            Button(
                onClick = {
                    ChatMemory.clear()
                    chatHistoryState.value = ChatMemory.getHistory()
                },
                modifier =
                    Modifier
                        .align(Alignment.CenterVertically)
                        .padding(start = 4.dp),
            ) {
                Text("清空对话")
            }
        }
    }
}
