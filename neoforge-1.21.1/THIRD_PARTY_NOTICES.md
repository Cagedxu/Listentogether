# Third-Party Notices

「一起听」(Listen Together) 的本体代码以 **GPL-3.0-only** 发布（见根目录 `LICENSE`）。

构建产物中合并或使用了以下开源组件。它们仍然是各自作者的版权作品，并继续适用各自的许可证；除特别说明的本地兼容性修补外，本模组未修改其源代码。

| Component | Version | License | Distribution | Upstream source |
| --- | --- | --- | --- | --- |
| Tritonus Share | 0.3.7.4 | LGPL-2.1 | Forge / Fabric 音频解码 | https://github.com/umjammer/tritonus |
| MP3SPI | 1.9.5.4 | LGPL-2.1 | Forge / Fabric 音频解码 | https://github.com/umjammer/mp3spi |
| VorbisSPI | 1.0.3.3 | LGPL-2.1 | Forge / Fabric 音频解码 | https://github.com/umjammer/vorbisspi |
| JLayer | 1.0.1.4 | LGPL-2.1 | Forge / Fabric 音频解码 | https://github.com/umjammer/jlayer |
| JOrbis | 0.0.17.4 | LGPL-2.1 | Forge / Fabric 音频解码 | https://github.com/umjammer/jorbis |
| jFLAC Codec | 1.5.2 | LGPL-2.1 | Forge / Fabric 音频解码 | https://github.com/umjammer/jflac |
| JAAD (Tianscar fork) | 0.9.4 | Apache-2.0 (as declared by upstream POM) | Forge / Fabric 音频解码 | https://github.com/Tianscar/jaadec |
| JMTC (JavaMediaTransportControls) | 1.0.x | MIT | 源码与 Windows 桥接 DLL | https://github.com/Selemba1000/JavaMediaTransportControls |
| JNA | 5.13.0 | LGPL-2.1 or Apache-2.0 | Fabric 以 nested jar 打包；Forge 由运行环境提供 | https://github.com/java-native-access/jna |

音频解码库的 LGPL-2.1 与 Apache-2.0 完整许可证文本位于：

- `LICENSES/LGPL-2.1.txt`
- `LICENSES/Apache-2.0.txt`

MIT、LGPL-2.1 与 Apache-2.0 的完整许可证文本也在对应的上游仓库中提供。JMTC 的 Windows 桥接 DLL 由上游源码构建，并为媒体会话稳定性做了本地兼容性修补。

## LGPL source availability

The LGPL-2.1 components are redistributed unmodified. Their complete source
code, including the exact released versions, is available from the upstream
repositories listed above. No proprietary code has been added to these
libraries, and their copyright notices remain with their respective authors.

Forge 版会把解码库类文件合并进模组 jar（用于避免 Java Sound SPI 在 Forge Jar-in-Jar 下的 split-package 冲突）；Fabric 版将音频库与 JNA 以 nested jar 形式打包。如果你需要修改或替换这些库，可以使用上述上游源码重新构建对应库后重新打包本模组。

## Not bundled

- 没有附带任何音乐、封面或歌词文件；歌曲由服务器管理员自行提供。
- 没有附带 Minecraft / Mojang 的材质、音效或其他资产。
- 没有附带 Forge 或其他加载器；它们由运行环境提供。

## Trademarks

Minecraft 是 Mojang Studios 的商标。本项目是非官方模组，与 Mojang、Forge 或 Fabric
没有隶属或背书关系。
