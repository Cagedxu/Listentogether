# 一起听 — Fabric 26.2

「一起听」的 Fabric 26.2 移植版，对应 Forge 1.20.1 的 1.3.4。包含主题界面、播放队列、歌单、联网标签编辑、歌曲删除、3D 世界歌词、沉浸模式、SMTC / 音量键、播放模式持久化、水下音效与矿洞回音等功能。

## 环境

- Minecraft 26.2
- Fabric Loader 0.19.3+
- Fabric API 0.161.2+26.2
- Java 25

## 构建

在 `fabric-26.2` 目录执行（该工程自带 Gradle 9.5.1 Wrapper）：

```bash
./gradlew build
```

产物：

```text
build/libs/Listentogether-1.3.4-fabric-26.2.jar
```

客户端与服务端都需要安装；服务器歌曲目录默认是 `config/musicmod/songs/`，歌单保存在 `config/musicmod/playlists.json`。

## 说明

- 界面、队列、标签编辑、3D 歌词、沉浸模式、SMTC / 音量键、播放模式持久化、环境音效和播放统计等功能均已移植。
- SMTC 仅在 Windows 启用。
- 已完成 Fabric 26.2 API 适配、编译与打包，并修复了启动及鼠标交互兼容问题；完整游戏内回归验证仍待补充。

## 许可证

模组自身代码为 GPL-3.0-only；内置音频库与其他第三方组件见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) 与 `LICENSES/`。
