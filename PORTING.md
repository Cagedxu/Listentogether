# 多加载器 / 多版本移植方案

## 目标矩阵

| 目标 | 加载器 | Minecraft | 状态 |
| --- | --- | --- | --- |
| 基准 | Forge | 1.20.1 | 可用；当前功能基准 |
| 移植 | Fabric | 1.20.1 | 可用；已同步 Forge 1.4.0 主要功能 |
| 移植 | Fabric | 26.2 | 已完成编译、打包并发布；启动/鼠标兼容问题已修复，完整回归验证待补充 |
| 移植 | Fabric | 26.3 | 已完成编译与打包；运行时回归验证待补充 |
| 计划 | Fabric | 1.21.1 | **已暂停**（用户要求先不做） |
| 移植 | NeoForge | 1.21.1 | 已完成编译与打包；游戏内运行验证待补充 |

> 1.21.1 生态主流为 NeoForge；NeoForge 1.21.1 已完成编译与打包，Fabric 1.21.1 仍按要求暂停。

## 当前工程结构

```text
musicmod/                    # Forge 1.20.1（基准工程）
fabric-1.20.1/               # Fabric 1.20.1 独立构建
  src/main/java/com/musicmod/compat/   # Fabric 兼容层
  src/main/java/com/musicmod/network/  # Fabric 通信层
fabric-1.21.1/               # Fabric 1.21.1（已暂停）
neoforge-1.21.1/             # NeoForge 1.21.1 独立构建（Java 21 / NeoForge 21.1.268）
fabric-26.2/                 # Fabric 26.2 独立构建（Loom 1.17.21 / Gradle 9.5.1）
  src/main/java/com/musicmod/compat/   # 26.2 兼容层与 26.3 共用结构
  src/main/java/com/musicmod/network/  # 26.2 Payload 通信
fabric-26.3/                 # Fabric 26.3 独立构建
  src/main/java/com/musicmod/compat/   # 26.3 兼容层
  src/main/java/com/musicmod/network/  # 26.3 Payload 通信
```

罗马音拓展已拆分为独立仓库：[KKKuuichi/Listentogether-Romaji](https://github.com/KKKuuichi/Listentogether-Romaji)。

## 移植版本

- **Forge 1.20.1**：根目录工程，功能基准；Java 17。
- **Fabric 1.20.1**：Java 17，Fabric Loader 0.15+，Fabric API 0.92+；已同步 1.4.0 的主要 UI、队列、标签、3D 歌词、SMTC / 音量键、播放持久化、环境音效和沉浸模式。
- **Fabric 26.2**：Java 25，Fabric Loader 0.19.3+，Fabric API 0.161.2+26.2，Loom 1.17.21，Gradle 9.5.1；已完成编译和打包，并修复了摄像机/鼠标 Mixin 签名与 26.2 鼠标按键编号兼容问题。
- **Fabric 26.3**：Java 25，Fabric Loader 0.20.1+，Fabric API 0.169.4+26.3，Loom 1.19.7，Gradle 9.8.2；已完成编译、打包和发布。
- **NeoForge 1.21.1**：Java 21，NeoForge 21.1.268+，ModDevGradle 2.0.151，Gradle 9.8.2；已完成编译与打包，待真实客户端 / 服务端回归验证。
- **Fabric 1.21.1**：按用户要求暂停；阶段成果不保证可用。

## Fabric 1.20.1

- Loom + official Mojang mappings + Fabric API；
- Fabric 入口：`MusicModFabric` / `MusicModFabricClient`；
- 配置层从 `ForgeConfigSpec` 换成轻量 `ConfigSpec`（properties 文件）；
- 网络层改为 Fabric `s2c` / `c2s` 通道，内部包重新分派；
- 事件改为 Fabric API：生命周期、玩家加入/离开、tick、命令、HUD、按键、连接/断开；
- 音频库改为 Fabric nested jar（`include`），jaad 核心内联但排除 SPI；保留 LGPL / Apache 许可证；
- 增加自定义 WAV reader，并改为下载完成后从文件播放，避开 mp3spi 对 WAV 的误判；
- 已验证 WAV / MP3 / OGG / FLAC / M4A 下载与播放、双客户端同步、暂停位置、歌单持久化（1.0.0 时期记录）。

## Fabric 26.2 / 26.3

26.3 使用全新的未混淆运行时名称与客户端渲染/输入 API，工程在独立目录维护：

- Minecraft `26.3`，Java `25`，Fabric Loader `0.20.1`，Fabric API `0.169.4+26.3`；
- Loom `1.19.7`，Gradle `9.8.2`；根目录旧 wrapper 为 Gradle 8.8，不能用于 26.3；
- 使用 `net.minecraft.resources.Identifier`、`GuiGraphicsExtractor`、`LegacyScreen` 兼容层、新的输入事件和 `KeyMapping`；
- 网络改用 Fabric 26.3 的 `CustomPacketPayload` / `PayloadTypeRegistry` / `ServerPlayNetworking` / `ClientPlayNetworking`；
- 存档数据改用 `SavedDataType`；
- SMTC / 音量键使用 Windows native 与 JNA；
- 已完成：
  - Forge 1.4.0 的界面、主题、队列、歌单、标签编辑、在线搜索、歌曲删除、播放统计、环境音效、3D 歌词、沉浸模式、播放持久化等功能移植；
  - 客户端 / 服务端编译；
- Fabric 26.3 构建产物 `Listentogether-1.4.1-fabric-26.3.jar`；Fabric 26.2 构建产物 `Listentogether-1.4.1-fabric-26.2.jar`。
- 待补充：
  - 在真实 26.3 客户端中进行完整游戏内回归（歌词、SMTC、标签、上传、沉浸模式）；
  - 联机双客户端同步验证；
  - 如发现 API 行为差异，继续修正兼容层。

## NeoForge 1.21.1

- ModDevGradle 2.0.151、NeoForge 21.1.268、Java 21；
- 入口使用 `@Mod` 构造器注入 `IEventBus` / `ModContainer`，事件总线改为 NeoForge，配置规范改为 `ModConfigSpec`；
- 网络改为可选的单通道 `CustomPacketPayload` / `StreamCodec`，通过内部包装保留原有 1.20.1 数据包编号与客户端本地回退逻辑；
- 键位、HUD、相机事件与配置界面按 NeoForge 1.21.1 API 适配；
- 已完成 `compileJava` 与 `build`，产物 `neoforge-1.21.1/build/libs/Listentogether-1.4.1-neoforge-1.21.1.jar`；
- 待补充：真实客户端 / 服务端游戏内回归、联机同步与音频 / 3D 歌词 / 沉浸模式验证。

## Fabric 1.21.1 计划（暂停）

### Fabric 1.21.1

- 升级 Loom / Minecraft / Fabric API / Java 21；
- 网络从 1.20.1 channel API 改为 `CustomPacketPayload` + `StreamCodec`；
- 处理客户端渲染 API：`renderBackground` 签名、`ResourceLocation` 工厂、`GuiGraphics` 绘制差异；
- 用 version overlay 维护差异，不复制整个 GUI。

## 关键风险

1. **客户端类隔离**：Fabric 专用服务器已能启动，但仍需确保 GUI / 按键 / HUD 类不会被服务端加载。
2. **音频 SPI**：Fabric nested jar 的 ServiceLoader 行为仍依赖运行环境；文件播放会按扩展名直接选择 reader。
3. **26.3 API 行为**：编译通过不代表渲染、输入、网络 payload 行为全部正确；26.3 需要实际游戏内验证。
4. **1.21.1 网络层**：1.20.1 与 1.21.1 的 payload API 差异大，不能直接复制。
5. **LGPL 合规**：Forge 版合并音频类文件，Fabric 版使用 nested jar；两者都需保留 notices 与源码地址。
6. **测试成本**：编译 / 启动通过不等于功能通过；三个目标都要实际联机验证。
