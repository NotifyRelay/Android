package com.xzyht.notifyrelay.superislandui.island.preview

import com.xzyht.notifyrelay.base.util.time.nowMillis
import com.xzyht.notifyrelay.superislandui.island.model.component.ActionInfo
import com.xzyht.notifyrelay.superislandui.island.model.component.AnimIconInfo
import com.xzyht.notifyrelay.superislandui.island.model.component.AnimTextInfo
import com.xzyht.notifyrelay.superislandui.island.model.component.MediaSessionData
import com.xzyht.notifyrelay.superislandui.island.model.component.MultiProgressInfo
import com.xzyht.notifyrelay.superislandui.island.model.component.ProgressInfo
import com.xzyht.notifyrelay.superislandui.island.model.component.TextButton
import com.xzyht.notifyrelay.superislandui.island.model.component.TimerInfo
import com.xzyht.notifyrelay.superislandui.island.model.core.ParamV2
import com.xzyht.notifyrelay.superislandui.island.model.template.BaseInfo
import com.xzyht.notifyrelay.superislandui.island.model.template.ChatInfo
import com.xzyht.notifyrelay.superislandui.island.model.template.HighlightInfo
import com.xzyht.notifyrelay.superislandui.island.model.template.HighlightInfoV3
import com.xzyht.notifyrelay.superislandui.island.model.template.HintInfo
import com.xzyht.notifyrelay.superislandui.island.model.template.IconTextAnimIcon
import com.xzyht.notifyrelay.superislandui.island.model.template.IconTextInfo
import com.xzyht.notifyrelay.superislandui.island.model.template.PicInfo
import com.xzyht.notifyrelay.superislandui.island.model.template.TextColors

object PreviewData {
    val samplePicMap =
        mapOf(
            "icon_key" to "https://example.com/icon.png",
            "miui.focus.pic_test" to "https://example.com/test.png",
        )

    val sampleTimerInfo =
        TimerInfo(
            timerType = 1,
            timerWhen = nowMillis() - 60000,
            timerTotal = 300000,
            timerSystemCurrent = nowMillis(),
        )

    val sampleTimerInfoCountdown =
        TimerInfo(
            timerType = -1,
            timerWhen = nowMillis() + 300000,
            timerTotal = 300000,
            timerSystemCurrent = nowMillis(),
        )

    val sampleActionInfo =
        ActionInfo(
            actionTitle = "点击操作",
            actionTitleColor = "FFFFFF",
            actionBgColor = "3482FF",
        )

    val sampleActions =
        listOf(
            ActionInfo(
                actionTitle = "确认",
                actionTitleColor = "FFFFFF",
                actionBgColor = "3482FF",
            ),
            ActionInfo(
                actionTitle = "取消",
                actionTitleColor = "FFFFFF",
                actionBgColor = "666666",
            ),
        )

    val sampleBaseInfo =
        BaseInfo(
            type = 1,
            title = "主标题",
            subTitle = "副标题",
            extraTitle = "补充信息",
            specialTitle = "标签",
            content = "次要内容",
            subContent = "次要描述",
            showDivider = true,
            showContentDivider = false,
        )

    val sampleBaseInfoType2 =
        BaseInfo(
            type = 2,
            title = "主要信息",
            subTitle = "关键数据",
            content = "前置描述",
            subContent = "补充说明",
        )

    val sampleChatInfo =
        ChatInfo(
            title = "消息标题",
            content = "这是消息内容，显示最新的聊天信息",
            colorTitle = "FFFFFF",
            colorContent = "DDDDDD",
        )

    val sampleHighlightInfo =
        HighlightInfo(
            title = "高亮标题",
            content = "辅助信息",
            subContent = "状态信息",
            colors = TextColors(title = "FFFFFF", content = "DDDDDD", subContent = "9EA3FF"),
        )

    val sampleHighlightInfoWithTimer =
        HighlightInfo(
            title = "计时中",
            content = "进行中",
            timerInfo = sampleTimerInfo,
            colors = TextColors(title = "FFFFFF"),
        )

    val sampleHintInfo =
        HintInfo(
            type = 1,
            title = "9:20开场",
            content = "时间",
            colorContentBg = "333482FF",
            actionInfo = sampleActionInfo,
        )

    val sampleHintInfoType2 =
        HintInfo(
            type = 2,
            title = "00:30:59",
            content = "用时",
            subTitle = "--",
            subContent = "配速",
            actionInfo = sampleActionInfo,
        )

    val samplePicInfo =
        PicInfo(
            type = 1,
            title = "图片标题",
        )

    val samplePicInfoType2 =
        PicInfo(
            type = 2,
            pic = "icon_key",
            title = "自定义图片",
        )

    val sampleProgressInfo =
        ProgressInfo(
            progress = 60,
            colorProgress = "00FF00",
        )

    val sampleProgressInfoLow =
        ProgressInfo(
            progress = 25,
            colorProgress = "FFA500",
        )

    val sampleProgressInfoWithNodes =
        ProgressInfo(
            progress = 40,
            colorProgress = "FF8514",
            colorProgressEnd = "FF8514",
            picForward = "miui.focus.pic_forward_v2",
            picMiddle = "miui.focus.pic_middle_v2",
            picMiddleUnselected = "miui.focus.pic_middle_unselected_v2",
            picEnd = "miui.focus.pic_end_v2",
            picEndUnselected = "miui.focus.pic_end_unselected_v2",
        )

    val sampleMultiProgressInfo =
        MultiProgressInfo(
            title = "配送进度",
            progress = 50,
            color = "0ABAFF",
            points = 3,
        )

    val sampleMultiProgressInfoComplete =
        MultiProgressInfo(
            title = "已完成",
            progress = 100,
            color = "00FF00",
            points = 4,
        )

    val sampleAnimTextInfo =
        AnimTextInfo(
            icon = AnimIconInfo(src = "icon_key"),
            title = "动画文本标题",
            content = "动画文本内容",
        )

    val sampleAnimTextInfoWithTimer =
        AnimTextInfo(
            icon = AnimIconInfo(src = "icon_key"),
            title = null,
            content = "计时中",
            timerInfo = sampleTimerInfo,
        )

    val sampleParamV2WithChat =
        ParamV2(
            chatInfo = sampleChatInfo,
            progressInfo = sampleProgressInfo,
        )

    val sampleMediaSessionData =
        MediaSessionData(
            packageName = "com.example.music",
            appName = "音乐播放器",
            title = "正在播放的歌曲名称",
            text = "艺术家名称",
            coverUrl = null,
            deviceName = "本地设备",
        )

    val sampleTextButton =
        TextButton(
            actions = sampleActions,
        )

    val sampleIconTextInfo =
        IconTextInfo(
            animIconInfo =
                IconTextAnimIcon(
                    type = 0,
                    src = "icon_key",
                ),
            title = "手电筒",
            content = "已打开",
            subContent = "长按关闭",
            colors = TextColors(title = "FFFFFF", content = "DDDDDD"),
        )

    val sampleCoverInfo =
        IconTextInfo(
            animIconInfo = IconTextAnimIcon(src = "miui.focus.pic_forward_v2"),
            title = "哪吒闹海",
            content = "1号厅",
            subContent = "21排322座",
            colors = TextColors(title = "FFFFFF", content = "DDDDDD", subContent = "DDDDDD"),
        )

    val sampleHighlightInfoV3 =
        HighlightInfoV3(
            primaryText = "4899元",
            secondaryText = "4999元",
            showSecondaryLine = true,
            highLightText = "限时优惠",
            primaryColor = "3482FF",
            secondaryColor = "DDDDDD",
            highLightTextColor = "FF8A3D",
            highLightbgColor = "33FF8A3D",
            actionInfo =
                ActionInfo(
                    actionTitle = "去支付",
                    actionTitleColor = "FFFFFF",
                    actionBgColor = "3482FF",
                ),
        )
}
