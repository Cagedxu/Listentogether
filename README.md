# 一起听 (Listen Together)

> 贡献者：Kuuichi鞭策下的Deekseek 和 joycode

面向 Minecraft 的**全服同步音乐播放器** mod：由服务器统一播放，所有在线玩家同步收听同一首歌；支持 Forge 1.20.1、NeoForge 1.21.1、Fabric 1.20.1、Fabric 26.2 和 Fabric 26.3。

**最新版本：1.4.1**  
[下载 Release](https://github.com/KKKuuichi/Listentogether/releases/tag/v1.4.1) · [问题反馈](https://github.com/KKKuuichi/Listentogether/issues)

---

## 支持平台

| 平台 | Minecraft | 环境 | 构建产物 |
| --- | --- | --- | --- |
| Forge | 1.20.1 | Java 17，Forge 47+ | `build/libs/Listentogether-1.4.1-forge-1.20.1.jar` |
| NeoForge | 1.21.1 | Java 21，NeoForge 21.1.268+ | `neoforge-1.21.1/build/libs/Listentogether-1.4.1-neoforge-1.21.1.jar` |
| Fabric | 1.20.1 | Java 17，Fabric Loader 0.15+，Fabric API 0.92+ | `fabric-1.20.1/build/libs/Listentogether-1.4.1-fabric-1.20.1.jar` |
| Fabric | 26.2 | Java 25，Fabric Loader 0.19.3+，Fabric API 0.161.2+26.2 | `fabric-26.2/build/libs/Listentogether-1.4.1-fabric-26.2.jar` |
| Fabric | 26.3 | Java 25，Fabric Loader 0.20.1+，Fabric API 0.169.4+26.3 | `fabric-26.3/build/libs/Listentogether-1.4.1-fabric-26.3.jar` |

客户端与服务端都需要安装对应平台版本。SMTC 仅 Windows 可用；Forge 1.20.1 提供基准功能，NeoForge 1.21.1、Fabric 1.20.1、26.2、26.3 工程保持同步移植。

## 功能

- **全服同步播放**：播放、暂停、停止、上一首、下一首、进度跳转和播放模式（顺序 / 单曲循环 / 随机）保持同步。
- **播放队列**：显示当前歌曲与即将播放的歌曲，支持点击选取、双击播放、从队列移除歌曲。
- **歌单**：服务器共享歌单支持创建、重命名、删除、增删歌曲和按歌单顺序播放；此外每个玩家有本地「❤ 收藏」与「🕘 最近播放」。
- **歌曲库与标签**：扫描标题、艺术家、专辑、时长、封面、内嵌歌词与同名 `.lrc`；支持 OP 上传、系统文件选择器、多选上传、传输限速和文件命名规则。
- **标签编辑**：独立编辑界面，可修改曲名 / 作者 / 专辑 / 封面 / 歌词，支持在线搜索封面、歌词和歌曲信息；搜索结果支持按来源（网易云、QQ 音乐、酷狗等）筛选；进入编辑界面时会生成同名 `.lrc` 文件，保存标签后自动删除。
- **歌词**：HUD 歌词、详情页滚动歌词、双语翻译、逐字/逐词动画、点击跳转；支持 **3D 世界歌词**（手绘抖动、暖白发光、离屏跟随屏幕边缘）与 **罗马音显示**（由独立仓库 [Listentogether-Romaji](https://github.com/KKKuuichi/Listentogether-Romaji) 提供）。
- **沉浸模式**：按 `F9` 手动进入/退出；将游戏画面作为动态背景，隐藏常规 HUD，显示大封面、歌曲信息、左侧控制按钮和右侧滚动歌词。长时间不操作会自动进入沉浸模式，默认关闭，可在设置中开启。
- **Windows 媒体控制**：SMTC 支持系统媒体面板显示封面、歌曲信息和播放控制；音量键在游戏前台时直接调整模组音量。
- **播放状态持久化**：退出时保存播放模式，下次启动恢复。
- **环境音效**：水下低通、矿洞回音、下界 / 末地回音，可在设置中分别开关。
- **播放统计**：记录歌曲播放次数；在游戏内达成对应进度。
- **多语言与主题**：浅色 / 深色主题；中文（普通话 / 繁體）、英文、日文、韩文、俄文、法文核心界面本地化。
- **管理员上传**：支持 Windows 系统文件选择器和无头环境路径输入；服务器可配置无人播放行为、传输限速与歌曲目录。

## 使用说明

- 默认打开播放器按键：`F8`（可在控制设置中修改）。
- 沉浸模式：`F9`；`Esc`、`W/A/S/D` 等操作可退出或唤回常规界面。
- `F9` 手动进入与挂机自动进入是两个独立行为；“挂机自动进入沉浸模式”在设置中默认关闭。
- 歌曲由服务器管理员自行提供；本 mod 不包含音乐、封面或歌词文件。

## 构建

### Forge 1.20.1

```bash
./gradlew build
```

产物：`build/libs/Listentogether-1.4.1-forge-1.20.1.jar`

### NeoForge 1.21.1

NeoForge 1.21.1 使用 ModDevGradle 2.0.151、Java 21 和 NeoForge 21.1.268：

```bash
cd neoforge-1.21.1
./gradlew build
```

产物：`neoforge-1.21.1/build/libs/Listentogether-1.4.1-neoforge-1.21.1.jar`

### Fabric 1.20.1

```bash
./gradlew -p fabric-1.20.1 build
```

产物：`fabric-1.20.1/build/libs/Listentogether-1.4.1-fabric-1.20.1.jar`

### Fabric 26.2

26.2 使用 Gradle 9.5.1 和 Java 25，请使用该工程自己的 Gradle Wrapper：

```bash
cd fabric-26.2
./gradlew build
```

产物：`fabric-26.2/build/libs/Listentogether-1.4.1-fabric-26.2.jar`

### Fabric 26.3

26.3 使用 Gradle 9.8.2 和 Java 25，请使用该工程自己的 Gradle Wrapper：

```bash
cd fabric-26.3
./gradlew build
```

产物：`fabric-26.3/build/libs/Listentogether-1.4.1-fabric-26.3.jar`

更多移植与验证记录见 [PORTING.md](PORTING.md)。

## 配置与存储

- Forge / NeoForge：客户端与服务端配置位于 `config/`；服务器歌曲目录默认 `config/musicmod/songs/`，歌单默认 `config/musicmod/playlists.json`。
- Fabric：配置使用 `config/musicmod-client.properties` 与 `config/musicmod-server.properties`；歌曲与歌单目录默认同上。
- 本地缓存：`musicmod_cache/`（收藏、最近播放、已下载歌曲、罗马音缓存等）。

## 开源与第三方组件

- 本 mod 自身代码：**GNU General Public License v3.0 only**，见 [LICENSE](LICENSE)。
- 3D 世界歌词的交互与视觉设计参考了 [DangoMusic](https://github.com/Sorihiko/DangoMusic)（GPL-3.0）；本项目为独立实现，未复制其源代码。
- 音频解码库、JNA 与 JMTC 等第三方组件见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。音频库以 LGPL-2.1 / Apache-2.0 等许可分发。
- Forge / NeoForge 版将部分音频解码库合并进 mod jar；Fabric 版使用 nested jar。各平台保留相应许可证、版权声明与源码地址。

## 致谢

感谢所有上游音频库、Fabric / Forge 社区以及提供反馈与测试的玩家。
