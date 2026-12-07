package com.xzyht.notifyrelay.shared.ui.pages.superisland

/*
 * 超级岛测试样本。
 *
 * 每个样本只描述「要展示什么」：源标识、标题、正文、param_v2 与图片。
 * 展示动作由调用方的超级岛展示端口执行，因此同一份样例在 Android 与桌面端共用，
 * 两端不会各自维护一套参数。
 *
 * 样例中的时间戳必须取当前时间：写死历史时间戳会被系统判为旧包而拦截投递。
 */

/**
 * 一个超级岛测试样本。
 *
 * @param sourceId 源标识；同一标识重复展示会刷新原卡片而非新建。
 * @param title 标题。
 * @param text 正文。
 * @param paramV2Raw 超级岛参数原文。
 * @param picMap 图片键到图片原文的映射。
 * @param appName 应用名。
 */
data class SuperIslandTestSample(
    val sourceId: String,
    val title: String?,
    val text: String?,
    val paramV2Raw: String?,
    val picMap: Map<String, String>?,
    val appName: String? = "测试应用",
)

/** 递增进度计数器，供 [getProgress] 在「进度可变」模式下循环取值。 */
private var progressCounter = 0

/**
 * 取进度值。
 *
 * @param isVariableProgress 是否使用可变进度值；为 true 时以 10 为步长循环，用于观察动画。
 * @param fixedValue 固定进度值。
 * @returns 进度值。
 */
private fun getProgress(
    isVariableProgress: Boolean,
    fixedValue: Int,
): Int =
    if (isVariableProgress) {
        val current = progressCounter
        progressCounter = if (current >= 100) 0 else current + 10
        current
    } else {
        fixedValue
    }

/** 100x100 黑色块的 data URL，用于测试图片展示。 */
private fun createBlackBlockDataUrl(): String = "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChwGA60e6kgAAAABJRU5ErkJggg=="

/** 应用图标 data URL；当前以黑色块替代。 */
private fun appimgDataUrl(): String = createBlackBlockDataUrl()

fun baseInfoSample(): SuperIslandTestSample {
    val paramV2Raw = """
        {
            "protocol": 1,
            "business": "demo_base_info",
            "baseInfo": {
                "type": 2,
                "title": "基础文本测试",
                "content": "这是一个基础文本组件的展开态测试示例",
                "colorTitle": "#FFFFFF",
                "colorContent": "#CCCCCC"
            },
            "param_island": {
                "smallIslandArea": {
                    "picInfo": {
                        "type": 1,
                        "pic": "miui.focus.pic_base_icon"
                    }
                },
                "bigIslandArea": {
                    "imageTextInfoLeft": {
                        "type": 1,
                        "picInfo": {
                            "type": 1,
                            "pic": "miui.focus.pic_base_icon"
                        },
                        "textInfo": {
                            "title": "基础文本",
                            "content": "测试"
                        }
                    },
                    "imageTextInfoRight": {
                        "type": 2,
                        "picInfo": {
                            "type": 1,
                            "pic": "miui.focus.pic_base_icon"
                        },
                        "textInfo": {
                            "title": "展开态",
                            "content": "示例"
                        }
                    }
                }
            }
        }
    """

    return SuperIslandTestSample(
        sourceId = "test_base_info",
        title = "基础文本测试",
        text = "这是一个基础文本组件的展开态测试示例",
        paramV2Raw = paramV2Raw,
        picMap =
            mapOf(
                "miui.focus.pic_base_icon" to createBlackBlockDataUrl(),
            ),
    )
}

/**
 * 测试IM图文组件
 */
fun chatInfoSample(): SuperIslandTestSample {
    val paramV2Raw = """
        {
            "chatInfo": {
                "title": "聊天测试",
                "content": "这是一条聊天消息展开态测试示例",
                "picProfile": "profile_pic"
            },
            "param_island": {
                "smallIslandArea": {
                    "primaryText": "聊天测试",
                    "secondaryText": "新消息",
                    "iconKey": "profile_pic"
                },
                "bigIslandArea": {
                    "imageTextInfoLeft": {
                        "type": 1,
                        "picInfo": {
                            "type": 1,
                            "pic": "profile_pic"
                        },
                        "textInfo": {
                            "title": "聊天",
                            "content": "测试"
                        }
                    },
                    "imageTextInfoRight": {
                        "type": 3,
                        "picInfo": {
                            "type": 1,
                            "pic": "profile_pic"
                        },
                        "textInfo": {
                            "title": "新消息",
                            "content": "1条"
                        }
                    }
                }
            }
        }
    """

    return SuperIslandTestSample(
        sourceId = "test_chat_info",
        title = "聊天测试",
        text = "这是一条聊天消息展开态测试示例",
        paramV2Raw = paramV2Raw,
        picMap =
            mapOf(
                "profile_pic" to createBlackBlockDataUrl(),
            ),
    )
}

/**
 * 测试动画文本组件
 */
fun animTextInfoSample(): SuperIslandTestSample {
    val paramV2Raw = """
        {
            "animTextInfo": {
                "title": "动画文本测试",
                "content": "这是一个动画文本组件的展开态测试示例",
                "animIconInfo": {
                    "src": "anim_icon",
                    "type": 2
                }
            },
            "param_island": {
                "smallIslandArea": {
                    "primaryText": "动画文本测试",
                    "secondaryText": "动画效果",
                    "iconKey": "anim_icon"
                },
                "bigIslandArea": {
                    "imageTextInfoLeft": {
                        "type": 1,
                        "picInfo": {
                            "type": 1,
                            "pic": "anim_icon"
                        },
                        "textInfo": {
                            "title": "动画文本",
                            "content": "测试"
                        }
                    },
                    "imageTextInfoRight": {
                        "type": 4,
                        "textInfo": {
                            "title": "动画效果",
                            "content": "示例"
                        }
                    }
                }
            }
        }
    """

    return SuperIslandTestSample(
        sourceId = "test_anim_text_info",
        title = "动画文本测试",
        text = "这是一个动画文本组件的展开态测试示例",
        paramV2Raw = paramV2Raw,
        picMap =
            mapOf(
                "anim_icon" to createBlackBlockDataUrl(),
            ),
    )
}

/**
 * 测试强调图文组件
 */
fun highlightInfoSample(): SuperIslandTestSample {
    val paramV2Raw = """
        {
            "highlightInfo": {
                "title": "强调文本测试",
                "content": "这是一个强调图文组件的展开态测试示例",
                "picFunction": "highlight_pic"
            },
            "param_island": {
                "smallIslandArea": {
                    "primaryText": "强调文本测试",
                    "secondaryText": "强调内容",
                    "iconKey": "highlight_pic"
                },
                "bigIslandArea": {
                    "imageTextInfoLeft": {
                        "type": 5,
                        "picInfo": {
                            "type": 1,
                            "pic": "highlight_pic"
                        },
                        "textInfo": {
                            "title": "强调文本",
                            "content": "测试"
                        }
                    },
                    "imageTextInfoRight": {
                        "type": 6,
                        "picInfo": {
                            "type": 4,
                            "pic": "highlight_pic"
                        },
                        "textInfo": {
                            "title": "强调内容",
                            "content": "示例"
                        }
                    }
                }
            }
        }
    """

    return SuperIslandTestSample(
        sourceId = "test_highlight_info",
        title = "强调文本测试",
        text = "这是一个强调图文组件的展开态测试示例",
        paramV2Raw = paramV2Raw,
        picMap =
            mapOf(
                "highlight_pic" to createBlackBlockDataUrl(),
            ),
    )
}

/**
 * 测试识别图形组件
 */
fun picInfoSample(): SuperIslandTestSample {
    val paramV2Raw = """
        {
            "picInfo": {
                "title": "图形测试",
                "pic": "test_pic"
            },
            "param_island": {
                "smallIslandArea": {
                    "primaryText": "图形测试",
                    "secondaryText": "识别图形",
                    "iconKey": "test_pic"
                },
                "bigIslandArea": {
                    "imageTextInfoLeft": {
                        "type": 1,
                        "picInfo": {
                            "type": 1,
                            "pic": "test_pic"
                        },
                        "textInfo": {
                            "title": "图形测试",
                            "content": "识别"
                        }
                    },
                    "picInfo": {
                        "type": 1,
                        "pic": "test_pic"
                    }
                }
            }
        }
    """

    return SuperIslandTestSample(
        sourceId = "test_pic_info",
        title = "图形测试",
        text = "这是一个识别图形组件的展开态测试示例",
        paramV2Raw = paramV2Raw,
        picMap =
            mapOf(
                "test_pic" to createBlackBlockDataUrl(),
            ),
    )
}

/**
 * 测试提示组件
 */
fun hintInfoSample(): SuperIslandTestSample {
    val paramV2Raw = """
        {
            "hintInfo": {
                "title": "提示测试",
                "content": "这是一个提示组件的展开态测试示例",
                "picContent": "hint_pic"
            },
            "param_island": {
                "smallIslandArea": {
                    "primaryText": "提示测试",
                    "secondaryText": "提示信息",
                    "iconKey": "hint_pic"
                },
                "bigIslandArea": {
                    "imageTextInfoLeft": {
                        "type": 1,
                        "picInfo": {
                            "type": 1,
                            "pic": "hint_pic"
                        },
                        "textInfo": {
                            "title": "提示测试",
                            "content": "信息"
                        }
                    },
                    "textInfo": {
                        "title": "提示组件",
                        "content": "示例"
                    }
                }
            }
        }
    """

    return SuperIslandTestSample(
        sourceId = "test_hint_info",
        title = "提示测试",
        text = "这是一个提示组件的展开态测试示例",
        paramV2Raw = paramV2Raw,
        picMap =
            mapOf(
                "hint_pic" to createBlackBlockDataUrl(),
            ),
    )
}

/**
 * 测试文本按钮组件
 */
fun textButtonSample(): SuperIslandTestSample {
    val paramV2Raw = """
        {
            "protocol": 1,
            "business": "demo_text_button",
            "baseInfo": {
                "type": 2,
                "title": "文本按钮测试",
                "content": "这是一个文本按钮组件的展开态测试示例"
            },
            "textButton": [
                {
                    "action": "miui.focus.action_1",
                    "actionTitle": "去支付"
                },
                {
                    "action": "miui.focus.action_2",
                    "actionTitle": "取消"
                }
            ],
            "param_island": {
                "smallIslandArea": {
                    "picInfo": {
                        "type": 1,
                        "pic": "miui.focus.pic_button_icon"
                    }
                },
                "bigIslandArea": {
                    "imageTextInfoLeft": {
                        "type": 1,
                        "picInfo": {
                            "type": 1,
                            "pic": "miui.focus.pic_button_icon"
                        },
                        "textInfo": {
                            "title": "文本按钮",
                            "content": "测试"
                        }
                    },
                    "textInfo": {
                        "title": "确认",
                        "content": "操作",
                        "showHighlightColor": true
                    }
                }
            }
        }
    """

    return SuperIslandTestSample(
        sourceId = "test_text_button",
        title = "文本按钮测试",
        text = "这是一个文本按钮组件的展开态测试示例",
        paramV2Raw = paramV2Raw,
        picMap =
            mapOf(
                "miui.focus.pic_button_icon" to createBlackBlockDataUrl(),
            ),
    )
}

/**
 * 测试线性进度组件
 */
fun progressInfoSample(
    isVariableProgress: Boolean,
): SuperIslandTestSample {
    // 获取进度值
    val progress = getProgress(isVariableProgress, 75)

    val paramV2Raw = """
        {
            "protocol": 1,
            "business": "demo_progress",
            "baseInfo": {
                "type": 2,
                "title": "线性进度测试",
                "content": "这是一个线性进度组件的展开态测试示例"
            },
            "progressInfo": {
                "progress": $progress,
                "colorProgress": "#FF8514",
                "colorProgressEnd": "#FF8514"
            },
            "param_island": {
                "smallIslandArea": {
                    "combinePicInfo": {
                        "picInfo": {
                            "type": 1,
                            "pic": "miui.focus.pic_progress_icon"
                        },
                        "progressInfo": {
                            "progress": $progress,
                            "colorReach": "#FF8514",
                            "colorUnReach": "#33FFFFFF"
                        }
                    }
                },
                "bigIslandArea": {
                    "imageTextInfoLeft": {
                        "type": 1,
                        "picInfo": {
                            "type": 1,
                            "pic": "miui.focus.pic_progress_icon"
                        },
                        "textInfo": {
                            "title": "线性进度",
                            "content": "$progress%"
                        }
                    },
                    "progressTextInfo": {
                        "progressInfo": {
                            "progress": $progress,
                            "colorReach": "#FF8514",
                            "colorUnReach": "#33FFFFFF"
                        }
                    }
                }
            }
        }
    """

    return SuperIslandTestSample(
        sourceId = "test_progress_info",
        title = "线性进度测试",
        text = "这是一个线性进度组件的展开态测试示例",
        paramV2Raw = paramV2Raw,
        picMap =
            mapOf(
                "miui.focus.pic_progress_icon" to createBlackBlockDataUrl(),
            ),
    )
}

/**
 * 测试多节点进度组件
 */
fun multiProgressInfoSample(
    isVariableProgress: Boolean,
): SuperIslandTestSample {
    // 获取进度值
    val progress = getProgress(isVariableProgress, 60)
    // 计时信息必须取当前时间：timerWhen 是计时起点，写死的历史时间戳会让倒计时早已结束
    // （timerWhen - now < 0，系统不再展示），正计时则显示异常的巨大时长。
    val now = System.currentTimeMillis()

    val paramV2Raw = """
        {
            "protocol": 1,
            "business": "demo_multi_progress",
            "baseInfo": {
                "type": 2,
                "title": "多节点进度测试",
                "content": "这是一个多节点进度组件的展开态测试示例"
            },
            "multiProgressInfo": {
                "title": "正在排水",
                "progress": $progress,
                "color": "#00FF00",
                "points": 3,
                "picForward": "miui.focus.pic_forward_pic",
                "picForwardBox": "miui.focus.pic_box_pic",
                "picMiddle": "miui.focus.pic_middle_pic",
                "picMiddleUnselected": "miui.focus.pic_middle_unselected_pic",
                "picEnd": "miui.focus.pic_end_pic",
                "picEndUnselected": "miui.focus.pic_end_unselected_pic"
            },
            "param_island": {
                "smallIslandArea": {
                    "combinePicInfo": {
                        "picInfo": {
                            "type": 1,
                            "pic": "miui.focus.pic_forward_pic"
                        },
                        "progressInfo": {
                            "progress": $progress,
                            "colorReach": "#00FF00",
                            "colorUnReach": "#33FFFFFF"
                        }
                    }
                },
                "bigIslandArea": {
                    "imageTextInfoLeft": {
                        "type": 1,
                        "picInfo": {
                            "type": 1,
                            "pic": "miui.focus.pic_forward_pic"
                        },
                        "textInfo": {
                            "title": "多节点进度",
                            "content": "$progress%"
                        }
                    },
                    "sameWidthDigitInfo": {
                        "timerInfo": {
                            "timerType": 1,
                            "timerWhen": $now,
                            "timerTotal": 3600000,
                            "timerSystemCurrent": $now
                        },
                        "content": "倒计时",
                        "showHighlightColor": true
                    }
                }
            }
        }
    """

    return SuperIslandTestSample(
        sourceId = "test_multi_progress_info",
        title = "多节点进度测试",
        text = "这是一个多节点进度组件的展开态测试示例",
        paramV2Raw = paramV2Raw,
        picMap =
            mapOf(
                "miui.focus.pic_forward_pic" to createBlackBlockDataUrl(),
                "miui.focus.pic_box_pic" to createBlackBlockDataUrl(),
                "miui.focus.pic_middle_pic" to createBlackBlockDataUrl(),
                "miui.focus.pic_middle_unselected_pic" to createBlackBlockDataUrl(),
                "miui.focus.pic_end_pic" to createBlackBlockDataUrl(),
                "miui.focus.pic_end_unselected_pic" to createBlackBlockDataUrl(),
            ),
    )
}

/**
 * 测试带有图标的多节点进度组件
 */
fun multiProgressWithIconsSample(
    isVariableProgress: Boolean,
): SuperIslandTestSample {
    // 获取进度值
    val progress = getProgress(isVariableProgress, 75)
    // 更新时间戳：系统按 sequence 比较「本订单第几次更新」，同值会被判定为旧包并拦截投递
    // （日志表现为 FocusNotifPreHandler: filterOut old + Plugin prevented post）。
    // 每次触发都取当前时间，保证严格递增，通知才可能被系统接受并渲染。
    val sequence = System.currentTimeMillis()

    // 根据进度值动态生成配送状态文本
    val deliveryStatus =
        when {
            progress <= 50 -> "骑士正在取餐"
            else -> "骑士正在配送"
        }

    val paramV2Raw = """
        {
            "baseInfo": {
                "showDivider": true,
                "title": "预计\u003cfont color\u003d\u0027#0FAD50\u0027\u003e19:31\u003c/font\u003e送达",
                "type": 2,
                "colorSubTitle": "#FF6200",
                "content": "$deliveryStatus",
                "subContent": "商家名aaaa"
            },
            "param_island": {
                "highlightColor": "#FF6200",
                "islandProperty": 1,
                "bigIslandArea": {
                    "imageTextInfoLeft": {
                        "textInfo": {
                            "showHighlightColor": false,
                            "title": "$deliveryStatus"
                        },
                        "picInfo": {
                            "pic": "miui.focus.pic_app_icon",
                            "type": 1
                        },
                        "type": 1
                    },
                    "textInfo": {
                        "showHighlightColor": true,
                        "title": "19:31",
                        "content": "送达"
                    }
                },
                "smallIslandArea": {
                    "picInfo": {
                        "pic": "miui.focus.pic_app_icon",
                        "type": 1
                    }
                }
            },
            "aodPic": "miui.focus.pic_app_icon",
            "business": "food_delivery",
            "picInfo": {
                "pic": "miui.focus.pic_app_icon",
                "type": 1
            },
            "orderId": "8043310281561250264",
            "enableFloat": false,
            "sequence": $sequence,
            "protocol": 1,
            "filterWhenNoPermission": true,
            "reopen": "close",
            "aodTitle": "19:31送达",
            "updatable": true,
            "progressInfo": {
                "picEnd": "miui.focus.pic_end",
                "picEndUnselected": "miui.focus.pic_end_unselected",
                "colorProgressEnd": "#FF6200",
                "picForward": "miui.focus.pic_forward",
                "picForwardWait": "miui.focus.pic_forward_wait",
                "picForwardBox": "miui.focus.pic_forward_box",
                "progress": $progress,
                "colorProgress": "#FF6200",
                "picMiddleUnselected": "miui.focus.pic_middel_unselected",
                "picMiddle": "miui.focus.pic_middle"
            },
            "islandFirstFloat": false
        }
    """

    return SuperIslandTestSample(
        sourceId = "test_multi_progress_with_icons",
        title = "带图标多节点进度测试",
        text = "这是一个带有图标的多节点进度组件测试示例",
        paramV2Raw = paramV2Raw,
        picMap =
            mapOf(
                "miui.focus.pic_forward" to "https://gw.alicdn.com/imgextra/i4/O1CN01RBCiIV26Q2ysJNney_!!6000000007655-2-tps-180-141.png",
                "miui.focus.pic_middle" to "https://gw.alicdn.com/imgextra/i4/O1CN01gVYsU51zTz4jBuPxN_!!6000000006716-2-tps-120-188.png",
                "miui.focus.pic_middel_unselected" to "https://gw.alicdn.com/imgextra/i3/O1CN011JQ8qv1QXdgUdtx6j_!!6000000001986-2-tps-132-194.png",
                "miui.focus.pic_end_unselected" to "https://gw.alicdn.com/imgextra/i2/O1CN013MEAhj1Q3PXgmGojQ_!!6000000001920-2-tps-120-191.png",
                "miui.focus.pic_end" to "https://gw.alicdn.com/imgextra/i2/O1CN01BtZfit1PrxdrYJaSH_!!6000000001895-2-tps-122-190.png",
                "miui.focus.pic_forward_wait" to "https://gw.alicdn.com/imgextra/i3/O1CN012aWbML1PqaSChXHK7_!!6000000001892-2-tps-180-141.png",
                "miui.focus.pic_forward_box" to "https://gw.alicdn.com/imgextra/i1/O1CN01LLnS7n1xM50ZBmNL7_!!6000000006428-2-tps-180-141.png",
                "miui.focus.pic_app_icon" to appimgDataUrl(),
            ),
    )
}

/**
 * 测试圆形进度组件（基于真实小米互传数据）
 */
fun circularProgressInfoSample(
    isVariableProgress: Boolean,
): SuperIslandTestSample {
    // 获取进度值
    val progress = getProgress(isVariableProgress, 56)

    val paramV2Raw = """
        {
            "protocol": 1,
            "notifyId": "com.miui.mishare.connectivity10000",
            "islandFirstFloat": true,
            "enableFloat": false,
            "timeout": 720,
            "updatable": true,
            "reopen": "reopen",
            "filterWhenNoPermission": false,
            "ticker": "$progress%",
            "aodTitle": "$progress%",
            "chatInfo": {
                "picProfile": "miui.focus.pic_thumbnail",
                "picProfileDark": "miui.focus.pic_thumbnail",
                "title": "正在接收1个文件",
                "content": "18.6 MB"
            },
            "actions": [
                {
                    "progressInfo": {
                        "progress": $progress,
                        "colorProgress": "#3482FF",
                        "colorProgressDark": "#3482FF",
                        "colorProgressEnd": "#1A000000",
                        "colorProgressEndDark": "#33FFFFFF",
                        "isCCW": true
                    },
                    "type": 1,
                    "actionTitle": "取消",
                    "actionIcon": "miui.focus.pic_cancel",
                    "actionIconDark": "miui.focus.pic_cancelDark",
                    "action": "miui.focus.action_cancel"
                }
            ],
            "business": "mishare",
            "param_island": {
                "islandProperty": 1,
                "islandPriority": 1,
                "islandOrder": true,
                "islandTimeout": 3600,
                "expandedTime": 5,
                "smallIslandArea": {
                    "combinePicInfo": {
                        "picInfo": {
                            "type": 1,
                            "pic": "miui.focus.pic_thumbnail"
                        },
                        "progressInfo": {
                            "progress": $progress,
                            "colorReach": "#3482FF",
                            "colorUnReach": "#33FFFFFF",
                            "isCCW": true
                        }
                    }
                },
                "bigIslandArea": {
                    "imageTextInfoLeft": {
                        "type": 1,
                        "picInfo": {
                            "type": 4,
                            "pic": "miui.focus.pic_thumbnail"
                        }
                    },
                    "progressTextInfo": {
                        "progressInfo": {
                            "progress": $progress,
                            "colorReach": "#3482FF",
                            "colorUnReach": "#33FFFFFF",
                            "isCCW": true
                        }
                    }
                }
            }
        }
    """

    return SuperIslandTestSample(
        sourceId = "test_circular_progress_info",
        title = "圆形进度测试",
        text = "这是一个基于真实数据的圆形进度组件测试",
        paramV2Raw = paramV2Raw,
        picMap =
            mapOf(
                "miui.focus.pic_thumbnail" to createBlackBlockDataUrl(),
                "miui.focus.pic_island" to createBlackBlockDataUrl(),
                "miui.focus.pic_cancel" to createBlackBlockDataUrl(),
                "miui.focus.pic_cancelDark" to createBlackBlockDataUrl(),
                "miui.focus.pic_app_icon" to createBlackBlockDataUrl(),
            ),
    )
}

/**
 * 按样本 ID 取样本。
 *
 * @param sampleId 样本 ID；取值见各 `xxxSample` 函数的调用处。
 * @param isVariableProgress 进度类样本是否使用可变进度。
 * @returns 对应样本；ID 未知时返回 null。
 */
fun superIslandTestSample(
    sampleId: String,
    isVariableProgress: Boolean = false,
): SuperIslandTestSample? =
    when (sampleId) {
        "base_info" -> baseInfoSample()
        "chat_info" -> chatInfoSample()
        "anim_text_info" -> animTextInfoSample()
        "highlight_info" -> highlightInfoSample()
        "pic_info" -> picInfoSample()
        "hint_info" -> hintInfoSample()
        "text_button" -> textButtonSample()
        "progress_info" -> progressInfoSample(isVariableProgress)
        "multi_progress_info" -> multiProgressInfoSample(isVariableProgress)
        "multi_progress_with_icons" -> multiProgressWithIconsSample(isVariableProgress)
        "circular_progress_info" -> circularProgressInfoSample(isVariableProgress)
        else -> null
    }

/** 样本 ID 到按钮标题的映射；顺序即测试页的展示顺序。 */
val SUPER_ISLAND_TEST_SAMPLE_LABELS: List<Pair<String, String>> =
    listOf(
        "base_info" to "测试基础文本组件 (baseInfo)",
        "chat_info" to "测试IM图文组件 (chatInfo)",
        "anim_text_info" to "测试动画文本组件 (animTextInfo)",
        "highlight_info" to "测试强调图文组件 (highlightInfo)",
        "pic_info" to "测试识别图形组件 (picInfo)",
        "hint_info" to "测试提示组件 (hintInfo)",
        "text_button" to "测试文本按钮组件 (textButton)",
        "progress_info" to "测试线性进度组件 (progressInfo)",
        "multi_progress_info" to "测试多节点进度组件 (multiProgressInfo)",
        "multi_progress_with_icons" to "测试多节点带图标进度 (multiProgressWithIcons)",
        "circular_progress_info" to "测试圆形进度组件 (circularProgressInfo)",
    )
