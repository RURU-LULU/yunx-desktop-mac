<div align="center">

<img src="desktop/src/main/resources/icon.png" width="112" alt="云析图标" />

# 云析桌面版 · Mac 移植

[云析 YunX-Desktop](https://github.com/tidain/YunX-Desktop) 的**非官方** macOS 移植版，支持 Apple 芯片

移植：[亦珂](https://github.com/RURU-LULU) · 协议：[AGPL-3.0](LICENSE) · [原版说明](README-UPSTREAM.md)

</div>

> 这是第三方移植版，不是原作者发布的官方版本，与原作者没有隶属关系。
> Mac 版的问题请提到[本仓库的 Issues](https://github.com/RURU-LULU/yunx-desktop-mac/issues)，不要去打扰原作者。
>
> 本项目免费开源。如果你是花钱买到的，请立即退款。

## 能做什么

粘贴分享链接、视频链接或磁力链接，浏览内容并下载。支持的平台和功能与原版 v1.3.5 相同，见[功能清单](docs/FEATURES.md)。网盘解析、下载逻辑没有改动，只替换了和 Windows 绑定的部分。

## 安装

目前需要自己编译，两条命令完成：

```bash
git clone https://github.com/RURU-LULU/yunx-desktop-mac.git
bash yunx-desktop-mac/build-mac.sh
```

- 需要能联网，并有 5GB 以上空闲磁盘。脚本会把 JDK 17 和依赖下载到项目里的 `.mac-build`，不改系统设置，也不需要管理员密码。
- 完成后安装到 `~/Applications/YunX-Desktop.app` 并自动启动。
- 只跑单元测试：`bash build-mac.sh --test`

## 验证情况

| 项目 | 状态 |
| --- | --- |
| Apple 芯片 Mac 上编译、启动 | 已验证 |
| 磁力链接解析（Gopeed 内核） | 已验证能取到文件信息 |
| 网盘登录、网盘下载、视频预览 | 还没有完整测试，欢迎反馈 |
| Intel Mac | 脚本里做了适配，没有测试过 |

## 和 Windows 版的差别

| 功能 | Mac 上的做法 |
| --- | --- |
| 下载时防休眠 | 系统自带 `caffeinate` |
| 在文件夹中显示 | 访达中选中文件 |
| 下载通知 | 全部完成时发一条系统通知，没有进度条 |
| 深色模式、系统代理 | 读取 macOS 设置；PAC 和只开 SOCKS 时按直连 |
| 登录凭证加密 | 「普通」档，绑定本机硬件编号；「较为严格」档不可用 |
| 视频预览 | 固定用内置播放器 |
| 音视频合轨 | 装了 FFmpeg 就用，没装用内置合轨 |
| 启动位置「自定义」 | 把窗口当前位置记为启动位置 |
| 从本机浏览器导入 Cookie | 不支持，请用内嵌网页登录或手动粘贴 |
| 应用内更新 | 只提示原版有新版本，不提供下载 |

## 磁力下载

第一次使用要先装下载内核：「设置」→「引擎管理」→「从官方下载内核」→「切换到此引擎」。之后把磁力链接粘贴到「解析」页即可。

一直没有速度时，看任务里的「种子」数，为 0 通常说明这条资源当前没人做种。

## 数据与卸载

账号、任务和日志在 `~/.yunx-desktop`。卸载时把 `~/Applications/YunX-Desktop.app` 拖到废纸篓；要连账号和任务一起清除，再删掉 `~/.yunx-desktop`。

## 使用须知

- 仅供个人学习和技术交流，请只下载你有权获取的内容，并遵守当地法律和各平台的用户协议。
- 用第三方工具访问网盘可能触发账号风控。原作者不建议用它登录百度网盘。
- 完整说明见[免责声明](docs/DISCLAIMER.md)。

## 致谢

这个移植版建立在以下项目之上，感谢各位作者：

| 项目 | 作者 | 说明 |
| --- | --- | --- |
| [tidain/YunX-Desktop](https://github.com/tidain/YunX-Desktop) | tidain | Windows 桌面版，本项目直接基于它的 v1.3.5 修改 |
| [CYQawa/YunX](https://github.com/CYQawa/YunX) | CYQawa | 安卓版，云析原作 |
| [Cherry1Jay/yunx-desktop-linux](https://github.com/Cherry1Jay/yunx-desktop-linux) | FairyJJ | Linux 移植版，平台抽象层来自这里 |

应用内「支持开发」页面的赞赏码属于原作者，与 Mac 移植者无关。

## 许可

[GNU AGPL-3.0](LICENSE)。修改与版权声明见 [NOTICE](NOTICE)，Mac 相关改动在代码里以 `[macOS 移植]` 标出。再次分发（包括编译好的应用）时，必须同样以 AGPL-3.0 公开完整源码，并保留原作者署名。
