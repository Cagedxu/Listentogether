# 一起听 — Fabric 1.20.1

「一起听」的 Fabric 1.20.1 移植版，对应 Forge 1.20.1 的 1.4.0。包含主题界面、播放队列、歌单、联网标签编辑、歌曲删除、3D 世界歌词、沉浸模式、SMTC / 音量键、播放模式持久化、水下音效与矿洞回音等功能。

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
fabric-1.20.1/build/libs/Listentogether-1.4.0-fabric-1.20.1.jar
```

不需要安装根目录的 Forge 版本；客户端与服务端都需要安装对应的 Fabric 版本。服务器歌曲目录默认为 `config/musicmod/songs/`，歌单保存于 `config/musicmod/playlists.json`。

## 与 Forge 版的差异

- 配置改为 UTF-8 properties：
  - `config/musicmod-client.properties`
  - `config/musicmod-server.properties`
- 网络使用 Fabric 的 `musicmod:s2c` / `musicmod:c2s` 通道。
- 没有 Mod Menu 配置入口；可从播放器界面进入设置。
- 音频库以 Fabric nested jar 形式打包；JAAD 核心类内联但排除其 SPI，避免 WAV 被误判。
- SMTC 与音量键需要 Windows 客户端环境。
- 罗马音显示由独立仓库 [Listentogether-Romaji](https://github.com/KKKuuichi/Listentogether-Romaji) 提供，需另行安装。

## 验证状态

- 1.0.0 时期在 Fabric 专用服务器 + 开发客户端上验证过 WAV / MP3 / OGG / FLAC / M4A 下载与播放、双客户端同步、暂停位置、歌单持久化和 `/music` 命令。
- 1.4.0 已完成编译与打包；1.4.0 新功能的完整联机回归仍待补充。

## 许可证

模组自身代码为 GPL-3.0-only；内置音频库与其他第三方组件见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) 与 `LICENSES/`。
