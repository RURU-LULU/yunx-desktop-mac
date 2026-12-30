package com.yunx.app.util

import java.io.File
import java.util.concurrent.TimeUnit

/**
 * [Linux 移植] 平台判定 + 轻量系统集成。
 *
 * 原项目面向 Windows，系统集成散落在各工具类里用 `os.name.contains("win")` 判定，
 * 非 Windows 一律退化为 no-op。移植到 Linux 时这些能力需要真实现：
 * 桌面通知、文件管理器定位、防休眠、默认应用打开。
 *
 * 这里集中提供，避免各处重复拼命令行。
 */
object Platform {

    private val osName: String = System.getProperty("os.name", "").orEmpty().lowercase()

    val isWindows: Boolean = osName.contains("win")
    val isLinux: Boolean = osName.contains("linux")
    val isMac: Boolean = osName.contains("mac") || osName.contains("darwin")

    /** 可执行文件后缀：Windows 有 .exe，类 Unix 为空 */
    val exeSuffix: String = if (isWindows) ".exe" else ""

    /**
     * 系统托盘是否可用。
     *
     * Linux 上这取决于桌面环境：KDE / XFCE / Cinnamon 自带 legacy tray；GNOME 需要
     * AppIndicator 扩展（Ubuntu 默认带，原版 GNOME 不带）。不可用时调用方必须
     * 退化到「最小化到任务栏」，否则窗口隐藏后用户没有任何入口把它叫回来。
     */
    fun isTraySupported(): Boolean = runCatching { java.awt.SystemTray.isSupported() }.getOrDefault(false)

    /** 命令是否存在于 PATH（用 execvp 语义探测，不依赖 shell 内建） */
    fun commandExists(name: String): Boolean = runCatching {
        val p = ProcessBuilder(name, "--help")
            .redirectErrorStream(true)
            .redirectOutput(ProcessBuilder.Redirect.DISCARD)
            .start()
        p.waitFor(3, TimeUnit.SECONDS)
        // 能拉起就算存在（--help 退出码不统一，不看返回值）
        true
    }.getOrElse {
        // 上面失败通常是 IOException(ENOENT)：再用 sh -c 'command -v' 兜一层
        runCatching {
            val p = ProcessBuilder("sh", "-c", "command -v $name")
                .redirectErrorStream(true)
                .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .start()
            p.waitFor(3, TimeUnit.SECONDS) && p.exitValue() == 0
        }.getOrDefault(false)
    }

    /** 分离式执行（不阻塞、不继承 IO），失败返回 false */
    fun execDetached(vararg cmd: String): Boolean = runCatching {
        ProcessBuilder(*cmd)
            .redirectOutput(ProcessBuilder.Redirect.DISCARD)
            .redirectError(ProcessBuilder.Redirect.DISCARD)
            .start()
        true
    }.getOrDefault(false)

    /**
     * 发送桌面通知（仅 Linux 实现，其他平台返回 false 由调用方回退）。
     *
     * 走 `notify-send`：Ubuntu/GNOME/KDE 默认都装了 libnotify-bin。
     * @param progress 0..100，带进度提示（KDE 会渲染成进度条；GNOME 只显示数字文本）
     * @param tag 同步标签：**只有 Unity / notify-osd 认**这个私有 hint，GNOME Shell 与 KDE 会
     *   当作未知 hint 忽略 —— 不要再用它做「原地替换」，需要替换请用 [notifyWithId]。
     */
    fun notify(
        title: String,
        body: String,
        iconPath: File? = null,
        progress: Int? = null,
        tag: String? = null
    ): Boolean {
        if (isMac) return macNotify(title, body)
        if (!isLinux) return false
        val cmd = mutableListOf("notify-send", "-a", "云析", "-t", "5000")
        iconPath?.takeIf { it.isFile }?.let { cmd += listOf("-i", it.absolutePath) }
        tag?.let { cmd += listOf("-h", "string:x-canonical-private-synchronous:$it") }
        progress?.let { cmd += listOf("-h", "int:value:${it.coerceIn(0, 100)}") }
        cmd += listOf(title, body)
        return execDetached(*cmd.toTypedArray())
    }

    /**
     * [Linux 移植] 发送通知并**返回通知 id**，支持按 XDG 规范原地替换。
     *
     * 与 [notify] 的区别：
     * - 加 `-p/--print-id` 拿服务端分配的 id；
     * - [replaceId] 非空时加 `-r/--replace-id`，服务端若支持 `replaces_id`（GNOME Shell、
     *   KDE Plasma、Dunst、mako 都支持）就会**原地更新同一条通知**，不产生新横幅；
     * - 同步读取 stdout（最长 2s），因此**不要在 UI 线程调用**。
     *
     * 返回值里的 `replaced` 用于判断服务端是否真的接受了替换：按规范，`replaces_id`
     * 命中已存在的通知时 `Notify` 必须返回**同一个 id**。返回了新 id 说明服务端忽略了
     * 替换参数（会另开一条），调用方应据此降级，避免又把桌面刷满。
     *
     * @return (通知 id, 是否成功原地替换)；失败时 id 为 null
     */
    fun notifyWithId(
        title: String,
        body: String,
        iconPath: File? = null,
        progress: Int? = null,
        replaceId: Int? = null,
        timeoutMs: Int = 5000
    ): Pair<Int?, Boolean> {
        if (!isLinux) return null to false
        val cmd = mutableListOf("notify-send", "-a", "云析", "-p", "-t", timeoutMs.toString())
        iconPath?.takeIf { it.isFile }?.let { cmd += listOf("-i", it.absolutePath) }
        replaceId?.let { cmd += listOf("-r", it.toString()) }
        progress?.let { cmd += listOf("-h", "int:value:${it.coerceIn(0, 100)}") }
        cmd += listOf(title, body)
        return runCatching {
            val p = ProcessBuilder(cmd)
                .redirectError(ProcessBuilder.Redirect.DISCARD)
                .start()
            val id = p.inputStream.bufferedReader().use { r ->
                r.readLine()?.trim()?.toIntOrNull()
            }
            if (!p.waitFor(2, TimeUnit.SECONDS)) p.destroyForcibly()
            val replaced = replaceId != null && id != null && id == replaceId
            id to replaced
        }.getOrDefault(null to false)
    }

    /** [Linux 移植] 关闭一条已存在的通知（下载会话未完成时收掉进度条用） */
    fun closeNotification(id: Int): Boolean {
        if (!isLinux) return false
        val ok = execDetached(
            "gdbus", "call", "--session",
            "--dest", "org.freedesktop.Notifications",
            "--object-path", "/org/freedesktop/Notifications",
            "--method", "org.freedesktop.Notifications.CloseNotification",
            id.toString()
        )
        if (ok) return true
        // 没有 gdbus 的极简环境回退 dbus-send
        return execDetached(
            "dbus-send", "--session",
            "--dest=org.freedesktop.Notifications",
            "--type=method_call",
            "/org/freedesktop/Notifications",
            "org.freedesktop.Notifications.CloseNotification",
            "uint32:$id"
        )
    }

    /**
     * 在文件管理器中显示文件 / 打开目录。
     * - [select]=true：调用 org.freedesktop.FileManager1.ShowItems 选中文件（Nautilus/Dolphin/Thunar 均支持）
     * - [select]=false：直接 xdg-open 目录
     * ShowItems 失败（无该接口）时回退为打开父目录。
     */
    fun openInFileManager(target: File, select: Boolean): Boolean {
        if (isMac) {
            // [macOS 移植] `open -R` 在访达里选中文件；路径作为独立参数传入，空格/中文/逗号都安全
            return if (select) execDetached("open", "-R", target.absolutePath)
            else execDetached("open", target.absolutePath)
        }
        if (!isLinux) return false
        if (select) {
            val uri = target.toURI().toString()
            val ok = execDetached(
                "dbus-send", "--session",
                "--dest=org.freedesktop.FileManager1",
                "--type=method_call",
                "/org/freedesktop/FileManager1",
                "org.freedesktop.FileManager1.ShowItems",
                "array:string:$uri", "string:"
            )
            if (ok) return true
        }
        val dir = if (target.isDirectory) target else target.parentFile ?: return false
        return execDetached("xdg-open", dir.absolutePath)
    }

    /** 用系统默认应用打开（Linux 走 xdg-open，比 Desktop.getDesktop 更稳） */
    fun openWithDefaultApp(target: File): Boolean {
        if (isMac) return execDetached("open", target.absolutePath)
        if (!isLinux) return false
        return execDetached("xdg-open", target.absolutePath)
    }

    // ---------------------------------------------------------------------------------------------
    // [macOS 移植]
    // ---------------------------------------------------------------------------------------------

    /**
     * 跑一条短命令并取回标准输出；失败 / 超时返回 null。
     * 输出由独立线程读取，避免管道写满或子进程卡住时把调用线程一起拖死。
     */
    fun capture(vararg cmd: String, timeoutMs: Long = 3000): String? = runCatching {
        val p = ProcessBuilder(*cmd)
            .redirectError(ProcessBuilder.Redirect.DISCARD)
            .start()
        val out = StringBuffer()
        val reader = Thread { runCatching { out.append(p.inputStream.bufferedReader().readText()) } }
            .apply { isDaemon = true; start() }
        if (!p.waitFor(timeoutMs, TimeUnit.MILLISECONDS)) {
            p.destroyForcibly()
            return@runCatching null
        }
        reader.join(500)
        if (p.exitValue() == 0) out.toString() else null
    }.getOrNull()

    /** 通知中心横幅。标题与正文走 argv 传入，不拼进脚本文本（文件名里的引号不会破坏脚本） */
    private fun macNotify(title: String, body: String): Boolean = execDetached(
        "osascript",
        "-e", "on run argv",
        "-e", "display notification (item 2 of argv) with title (item 1 of argv)",
        "-e", "end run",
        title, body
    )

    /**
     * 当前运行的 .app 包。jpackage 注入的 `jpackage.app-path` 指向
     * `YunX-Desktop.app/Contents/MacOS/YunX-Desktop`，向上三级即是；开发运行返回 null。
     */
    fun macAppBundle(): File? {
        if (!isMac) return null
        return System.getProperty("jpackage.app-path")
            ?.let { File(it).parentFile?.parentFile?.parentFile }
            ?.takeIf { it.isDirectory && it.name.endsWith(".app") }
    }

    /** 本机硬件 UUID（稳定、不随用户名/电脑名变化），用于派生「普通」档的密钥包裹密钥 */
    fun macHardwareUuid(): String? =
        capture("/usr/sbin/ioreg", "-rd1", "-c", "IOPlatformExpertDevice")
            ?.let { Regex("\"IOPlatformUUID\"\\s*=\\s*\"([^\"]+)\"").find(it)?.groupValues?.get(1) }

    @Volatile
    private var macDarkCache: Pair<Long, Boolean>? = null

    /** 系统是否深色外观。界面重组时会频繁调用，结果缓存 3 秒 */
    fun macIsDarkMode(): Boolean {
        val now = System.currentTimeMillis()
        macDarkCache?.let { (at, dark) -> if (now - at < 3000) return dark }
        // 浅色模式下该键不存在，defaults 以非 0 退出 → capture 返回 null → 判为浅色
        val dark = capture("/usr/bin/defaults", "read", "-g", "AppleInterfaceStyle", timeoutMs = 1000)
            ?.trim().equals("Dark", ignoreCase = true)
        macDarkCache = now to dark
        return dark
    }
}
