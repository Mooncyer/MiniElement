# MiniElement

[![CI](https://github.com/Mooncyer/MiniElement/actions/workflows/ci.yml/badge.svg)](https://github.com/Mooncyer/MiniElement/actions/workflows/ci.yml)
[![License: AGPL-3.0-only](https://img.shields.io/badge/License-AGPL--3.0--only-blue.svg)](LICENSE)
[![Latest release](https://img.shields.io/github/v/release/Mooncyer/MiniElement?display_name=tag)](https://github.com/Mooncyer/MiniElement/releases)

MiniElement 是一款专为 Android 智能手表设计的全离线化学知识查询工具，基于 [MiniUI 0.2.3-Beta](https://github.com/Mooncyer/MiniUI) 原生 Kotlin View 全栈框架构建，同时适配手机、平板与车机大屏。

[English README](README_EN.md)

## 核心特性

- **交互式元素周期表（118 种元素）**：硬件加速 2D 网格（18 列 × 7 周期 + 镧系/锕系），支持惯性拖动、双指缩放、双击适配与筛选；列表多维分组浏览；详情页包含矢量电子层示意图（`BohrAtomView`）、理化参数与关联方程式跳转。
- **核验化学方程式库（349 条）**：覆盖人教版初高中全册核心反应（180 条无机、32 条原理与电化学、137 条有机），全部经原子与电荷守恒校验；支持两级筛选、一键复制及与官能团/元素的双向跳转。
- **有机官能团（20 种）与离子检验（26 种）**：完整理化性质、鉴别步骤、干扰排除与关联反应预览；另含冻结表头可缩放 2D 溶解性矩阵（支持表冠/双击滑动/双指缩放与双击复位）、递归下降摩尔质量计算器及常用理化参考手册。
- **手表全栈体验与预见性返回桌面**：统一接入 `MiniSwipeBackLayout`（自动避开周期表与溶解性画布）、`MiniBackDispatcher`、`MiniHomeExit`（退出时同步移除空任务）、`MiniDialogSwipe` 与透明窗口主题；换用新 XML 自适应应用图标。
- **表冠适配与渐进式设置页**：移除旧版 `CrownMode.OPPO` 兼容路径，改用 `MiniUI 0.2.3-Beta` 的 `CrownDispatcher`（`STANDARD` / `VERTICAL_WHEEL` / `ROTARY_ENCODER`）与边界透传；修正元素周期表与溶解性矩阵的表冠缩放方向（顺时针放大、逆时针缩小，锚点为屏幕中心）并补齐双击滑动缩放、双指缩放与双击平滑复位；设置页重构为「外观 / 表冠与交互 / 语言 / 元素周期表 / 关于与更新 / 恢复默认」二级结构，新增零网络 `ACTION_VIEW` 检查更新。
- **生命周期与内存治理**：数据加载完成后即刻回收后台 `loaderExecutor`；补充 `onStop()` 停止画布瞬时动效与 `onTrimMemory()` 清理仓库缓存。
- **科学审计与精简**：修正原《腕上周期表 2.0》中 Cd/In/Pm/Pd/I/Pb/Og 元素参数、离子检验与未配平方程式错误，移除根目录旧参考 APK 产物与电子木鱼彩蛋。

## 下载与安装

请前往 [GitHub Releases](https://github.com/Mooncyer/MiniElement/releases/latest) 下载正式签名的 `MiniElement-v0.1.0-Beta.apk` 与 `SHA256SUMS.txt`：

> **发布命名与分包策略**：如无必要，不再提供 ABI 分包；APK 文件命名应形如 `MiniPic-v0.2.0.apk`（无分包）或 `MiniPic-v0.2.0-armeabi-v7a.apk`（如有分包）。本仓库默认输出单个通用 APK（例如 `MiniElement-v0.1.0-Beta.apk`）。

```bash
sha256sum -c SHA256SUMS.txt
adb install -r MiniElement-v0.1.0-Beta.apk
```

> **重要升级提示**：自 `0.1.0-Beta` 起，`applicationId` 已由 `com.mooncyer.minielement` 变更为 **`mini.element`**（仅变更 APK 包名，保留源码 `namespace`）。**无法从旧版 `0.0.1-Beta`–`0.0.4` 直接覆盖升级，请先卸载旧版后再安装新版。**

## 权限与隐私

- **零权限**：不申请 `INTERNET`、存储或任何敏感权限，数据完全内置离线运行，零广告、零遥测。
- 「检查更新」仅通过系统浏览器打开 Releases 地址，无浏览器时弹窗提供复制链接。

## 技术栈与环境要求

| 项目 | 配置 |
| --- | --- |
| Application ID | `mini.element`（`namespace` 保持 `com.mooncyer.minielement`） |
| 版本 | `0.1.0-Beta`（`versionCode=6`） |
| UI 框架 | [MiniUI 0.2.3-Beta](https://github.com/Mooncyer/MiniUI)（本地 Maven + SHA-256 校验） |
| 最低 / 目标 / 编译 SDK | API 23 / API 30 / API 36 |
| ABI | 通用单包（不含原生 `.so`） |
| 工具链 | Kotlin `2.5.0`、AGP `9.5.3`、Gradle `9.9.4`、JDK 17+、Python 3（离线打包脚本） |

## 从源码构建

`third_party/miniui-0.2.3-Beta/` 已内置 `MiniUI 0.2.3-Beta` 本地 Maven 仓库并在 Gradle 配置期执行 `.sha256` 校验，可完全离线构建（构建期调用 `tools/pack_assets.py` 将可读源数据与文案打包为 `c.bin` 与 `s.bin`）：

```bash
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleRelease
```

Windows PowerShell 可用 `gradlew.bat` 替代 `./gradlew`。CI 在 `*-Beta`、`release/**` 分支或手动触发时启用 `-PrequireReleaseSigning=true` 强制 PKCS#12 正式签名与验签。

## 目录结构

| 目录 | 用途 |
| --- | --- |
| [`app/src/data/`](app/src/data/) | 可读 JSON 源数据集（118 元素 / 349 方程式 / 26 离子 / 20 官能团 / 参考表），构建期打包为 `assets/c.bin` |
| [`app/src/strings/`](app/src/strings/) | 可读中英文案 XML 源，构建期打包为 `assets/s.bin` 与 `S.kt` |
| [`tools/pack_assets.py`](tools/pack_assets.py) | 零第三方依赖离线资源打包脚本（列式编码 + LZMA1 + 字符串表） |
| [`app/src/main/kotlin/`](app/src/main/kotlin/) | Kotlin 原生 View 页面、自定义 2D 画布视图与 LZMA1 解码器 |
| [`app/src/test/`](app/src/test/) | 12 项 JVM 单元测试（含 JSON ↔ 二进制包无损往返校验、摩尔质量计算器、WCAG AA 对比度、表冠缩放方向） |
| [`third_party/miniui-0.2.3-Beta/`](third_party/miniui-0.2.3-Beta/) | 固定版本的 MiniUI 0.2.3-Beta 本地 Maven 仓库与校验文件 |

## 许可证

采用 [GNU Affero 通用公共许可证第 3 版](LICENSE)（`AGPL-3.0-only`）。
原版《腕上周期表》仅作历史概念参考引用，界面组件库采用 [MiniUI 0.2.3-Beta](https://github.com/Mooncyer/MiniUI)（`AGPL-3.0-only`）。
