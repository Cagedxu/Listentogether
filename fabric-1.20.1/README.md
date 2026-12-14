# 一起听 — Fabric 1.20.1

这是「一起听」的 Fabric 1.20.1 移植版，对应 Forge 1.20.1 的 1.3.3。
包含主题界面、播放队列、联网标签编辑、3D 世界歌词、SMTC/音量键、
播放模式持久化、水下音效与矿洞回音。

## 环境

- Minecraft 1.20.1
- Fabric Loader 0.15+
- Fabric API 0.92+
- Java 17+

## 构建

在仓库根目录执行：

```bash
./gradlew -p fabric-1.20.1 build
```

产物：

```text
fabric-1.20.1/build/libs/Listentogether-1.3.3-fabric.jar
```

客户端与服务端都需要安装；服务端的歌曲目录默认为 `config/musicmod/songs/`，
歌单保存在 `config/musicmod/playlists.json`。

## 与 Forge 版的差异

- 配置改为 UTF-8 properties：
  - `config/musicmod-client.properties`
  - `config/musicmod-server.properties`
- 网络使用 Fabric 的 `musicmod:s2c` / `musicmod:c2s` 通道。
- 没有 Mod Menu 配置入口；仍可从播放器界面进入设置，经典界面底部也有配置按钮。
- 音频库以 Fabric nested jar 形式打包；jaad 核心类内联但排除其 SPI，避免 WAV 被误判。
- 网络歌曲沿用当前音频管线的流式/缓存策略。
- 3D 歌词、SMTC 与音量键都需要客户端运行环境；SMTC 仅 Windows 启用。
- 罗马音功能由独立拓展 `fabric-romaji` 提供，需另行安装。

## 已验证（1.0.0 时期记录）

在 Fabric 专用服务器 + Fabric 开发客户端上实际联机测试：

- `compileJava` / `build` 通过；
- 专用服务器启动、客户端连接、模组初始化正常；
- 客户端 cache miss 下载 2.1 MB WAV，落盘后正确识别为 `PCM_SIGNED 44100Hz 16bit stereo`；
- 12 秒 WAV 正常播放至结束，并自动进入下一轮播放；
- `/music pause` 在 0:09 暂停，等待 3 秒仍保持 0:09，恢复后从 0:11 继续；
- 歌单创建、添加歌曲、查看、播放全部成功，`playlists.json` 正确持久化；
- MP3（51 KB）、OGG、FLAC、M4A 均完成下载与实际播放，格式识别正确：
  - MP3：`MPEG1L3 44100Hz stereo`
  - OGG：`VORBISENC 44100Hz stereo`
  - FLAC：`FLAC 44100Hz 16bit stereo`
  - M4A：`PCM_SIGNED 44100Hz 16bit stereo`
- 双客户端（SyncA / SyncB）同时连接：同一首歌在 `18:59:11` 同时开始，`18:59:24` 同时结束，并同步进入下一轮。

## 可选补充验证

- 上传界面、HUD、歌词在联机下的完整路径；
- 非 OP 的只读操作与 OP 权限路径。

> 双客户端验证使用 `build.gradle` 中的 `runClient2` 任务与独立 `run2/` 目录。

## 许可证

模组自身代码为 GPL-3.0-only；内置音频库为 LGPL-2.1 / Apache-2.0，详见
`THIRD_PARTY_NOTICES.md` 与 `LICENSES/`。
