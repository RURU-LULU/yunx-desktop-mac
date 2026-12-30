package com.yunx.app.util

/**
 * [macOS 移植] 移植者与来源信息，欢迎页 / 关于页统一从这里取。
 *
 * ★ 本项目是 AGPL-3.0 衍生作品：可以在这里写移植者自己的信息，但 [UPSTREAMS] 里的原作者与来源必须保留。
 */
object MacPortInfo {
    const val PORTER = "亦珂"
    const val REPO = "github.com/RURU-LULU/yunx-desktop-mac"
    const val REPO_URL = "https://$REPO"

    data class Upstream(val role: String, val author: String, val repo: String) {
        val url: String get() = "https://$repo"
    }

    /** 致谢：按与本移植版的直接程度排列 */
    val UPSTREAMS = listOf(
        Upstream("Windows 桌面版（本移植的基础）", "tidain", "github.com/tidain/YunX-Desktop"),
        Upstream("安卓版（云析原作）", "CYQawa", "github.com/CYQawa/YunX"),
        Upstream("Linux 移植（平台抽象层）", "FairyJJ", "github.com/Cherry1Jay/yunx-desktop-linux")
    )
}
