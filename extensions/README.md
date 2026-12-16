# 罗马音扩展

主模组不内置罗马音引擎。安装对应版本的扩展后，即可在歌曲详情页和设置中启用罗马音显示。

| 目录 | Minecraft | 加载器 | 构建产物 | 构建命令 |
| --- | --- | --- | --- | --- |
| `romaji-forge-1.20.1` | 1.20.1 | Forge | `ListentogetherRomaji-1.0.0-forge-1.20.1.jar` | `.\gradlew.bat -p extensions\romaji-forge-1.20.1 build` |
| `romaji-fabric-1.20.1` | 1.20.1 | Fabric | `ListentogetherRomaji-1.0.0-fabric-1.20.1.jar` | `.\gradlew.bat -p extensions\romaji-fabric-1.20.1 build` |
| `romaji-fabric-26.2` | 26.2 | Fabric | `ListentogetherRomaji-1.0.0-fabric-26.2.jar` | `fabric-26.2\gradlew.bat -p extensions\romaji-fabric-26.2 build` |
| `romaji-fabric-26.3` | 26.3 | Fabric | `ListentogetherRomaji-1.0.0-fabric-26.3.jar` | `fabric-26.3\gradlew.bat -p extensions\romaji-fabric-26.3 build` |

`fabric-1.21.1` 已按用户要求暂停维护，不提供扩展构建。

扩展需要依赖对应版本的 `musicmod` 主模组；`compileOnly` 指向各自主工程构建出的 jar。
