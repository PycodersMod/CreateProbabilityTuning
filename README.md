# CreateProbabilityTuning

## 支持目标

| Loader | Minecraft | 工程目录 |
|---|---|---|
| Forge | 1.20.1 | [forge/1.20.1](forge/1.20.1/) |
| NeoForge | 1.21.1 | [neoforge/1.21.1](neoforge/1.21.1/) |

为 Create（机械动力）相关内容提供成功率、失败率可配置的加工概率调校。

- [开发者介绍](introduction.md)
- [v1.0.0 更新日志](v1.0.0.md)
- [Forge 1.20.1 配置指南](configuration.md)

## 1.20.1 构建

进入 `forge/1.20.1/` 后运行 Gradle Wrapper：

```sh
./gradlew clean build
```

Windows PowerShell：

```powershell
.\gradlew.bat clean build
```

## 概率配置格式

配置文件位于游戏实例的 `config/create_probability_tuning.json`。每条配方使用 `success_probability` 和 `failure_probability` 两个二元组：第一项是初始概率，第二项用数组表示每次加工后的离散增量，或用字符串表示关于 `n` 的连续增量函数。数组末项会在列表用尽后重复。`failure_probability` 是成功概率判定失败后，将未成功结果分配为“失败（消耗输入）”的条件概率；其余部分为“未命中（保留输入并记录加工次数）”。`max_n` 大于零时，第 N 次仍先判定成功，若未成功则强制判为失败。

示例见 [`forge/1.20.1/src/main/resources/examples/create_probability_tuning.example.json`](forge/1.20.1/src/main/resources/examples/create_probability_tuning.example.json)。
