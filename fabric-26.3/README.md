# 一起听 — Fabric 26.3

这是「一起听」的 Fabric 26.3 移植版，对应 Forge 1.20.1 的 1.3.3。

## 环境

- Minecraft 26.3
- Fabric Loader 0.20.1+
- Fabric API 0.169.4+26.3
- Java 25

## 构建

在 `fabric-26.3` 目录执行：

```bash
./gradlew build
```

产物：

```text
build/libs/Listentogether-1.3.3-fabric.jar
```

客户端与服务端都需要安装；服务器歌曲目录默认是 `config/musicmod/songs/`，歌单保存在 `config/musicmod/playlists.json`。

## 说明

- 界面、3D 歌词、队列、标签编辑、SMTC/音量键、播放模式持久化等功能已移植。
- SMTC 仅在 Windows 启用。
- 本版本已完成针对 Fabric 26.3 API 的编译与打包。
