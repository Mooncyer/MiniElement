# MiniElement

MiniElement┃一款专为 Android 手表设计的全离线化学知识查询工具，基于 [MiniUI 0.2.0-Beta](https://github.com/Mooncyer/MiniUI) 原生 View 组件库重写重构。

[English README](README_EN.md)

## 核心特性

- **全离线、零权限、零广告**：不请求任何联网或存储权限，数据完全内置，冷启动迅速，安装包极小。
- **交互式元素周期表（118 种元素）**：
  - 硬件加速 2D 网格视图（标准 18 列 × 7 周期 + 镧系/锕系），支持惯性拖动（`OverScroller`）、双指缩放、双击适配与按类别/放射性筛选；
  - 列表分组浏览（全部 / 类别 / 周期 / 族 / 分区 / 物态）；
  - 完整元素详情页：静态矢量电子层示意图（`BohrAtomView`）、简写/完整电子排布、氧化态、理化参数、发现年份、中英双语简介及关联方程式跳转。
- **化学方程式库（77 条）**：全部经原子与电荷守恒校验，按钠、铝、铁、铜、氮、硫、氯、碳硅与经典反应分组，区分适用与不适用的离子方程式。
- **离子检验（26 种阴阳离子）**：含试剂、步骤、现象、焰色提示与干扰排除说明。
- **有机官能团（18 种）**：含结构式、基团式量、极性、溶解性、典型反应、特征鉴别试验与安全提示。
- **溶解性表**：支持按阳离子/阴离子反查及带冻结表头的 2D 完整矩阵（室温约 20°C）。
- **摩尔质量计算器**：递归下降化学式解析器，支持括号 `()`/`[]`、结晶水（`·`/`.`）与 Unicode 下标，输出总摩尔质量与各元素质量占比。
- **常用参考手册**：金属活动性顺序、焰色反应、常用酸碱指示剂与基础理化常数。
- **手表与大屏适配**：最小设计宽度 `200dp`（兼容圆屏 14%/16% 安全留白），并按可用净宽平滑扩展为 2–4 列（手机 / 平板 / 车机）。
- **OPPO Watch 表冠适配**：集成 MiniUI `CrownDispatcher`，默认 `OPPO` 模式（兼容 `REL_WHEEL` 多轴映射并绕开不兼容 RSB），支持在周期表网格内切换纵向 / 横向 / 缩放控制，也可切换 `STANDARD` 模式与灵敏度（`dp/unit`）。
- **主题与多语言**：默认深色（OLED）并完整适配浅色模式与跟随系统，元素与溶解性徽标均通过 WCAG AA（≥ 4.5:1）对比度单测；完整支持简体中文与英文（支持应用内手动切换）。
- **性能与兼容性**：`minSdk 23`（Android 6.0）、`targetSdk 30`（Android 11），纯 Kotlin + 原生 View，零第三方运行时栈，静止页面零重绘，物理动画基于时间戳驱动，自然适配 60Hz 与 120Hz 屏幕；无原生 `.so`，同时兼容 `armeabi-v7a` 与 `arm64-v8a`。
- **0.0.2-Beta 动效升级**：升级至 `MiniUI 0.2.0-Beta`（返回与全屏弹窗退场改用 `standardEasing`，`push`/`pop` 具备残留清理与 Z 序加固），修复元素详情页“上一个元素”滑入方向反转（`FADE_PREV`），并为溶解性表及各类筛选/分组切换接入轻量交叉淡入（`MiniTransitions.swapContent`）。

## 相比原版《腕上周期表 2.0》的纠错与补全

原版 APK 停止维护且存在大量缺失与 AI 生成错误，本项目重构时已全面审计修复，例如：
- 补全原版 **44–118 号元素**缺失的中文简介、密度与物理参数，并补充全套 **118 种元素英文数据与拼音**。
- 修正 **Cd (48)** 电负性误填为电离能（`8.95` → `1.69`）、**In (49)** 电离能错位、**Pm (61)** 中文名误标为“镨”（已修正为“钷”）、**Pd (46)** 壳层分布、**I (53)** 熔点（`133.55°C` → `113.7°C`）、**Pb (82)** 沸点（`1479°C` → `1749°C`）、**Og (118)** 预测物态与半衰期等错误。
- 修正原版 **SO₄²⁻** 离子检验误抄 NO₃⁻ 铜/浓硫酸方程式、**Ca²⁺** 碳酸钠溶解误写、**Fe³⁺** 普鲁士蓝电荷不守恒、**SO₃²⁻** 氧化还原未配平、**NO₃⁻** 方程式混写等错误。
- 修正原版 `na8`、`na11`、`na17`、`na19–na21`、`al4–al19` 等多条未配平或虚构离子方程式，并新增 Fe、Cu、N、S、Cl、C/Si 及经典反应；清理并完善 18 种有机官能团。
- 移除原版已失效的联网账号/AI/社区接口与多余敏感权限（如 `MANAGE_EXTERNAL_STORAGE`、`REQUEST_INSTALL_PACKAGES`），保留“电子木鱼”无音频触感彩蛋（在“关于”页面连续点击版本号 5 次触发）。

## 从源码构建

需要 JDK 17+ 与 Android SDK Platform 36（Build Tools 36.0.0）。`third_party/miniui-0.2.0-Beta/` 已内置经 SHA-256 校验的 `MiniUI 0.2.0-Beta` Maven 交付包，可离线构建。

```bash
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleRelease
```

在推送 `*-Beta`、`release/**` 分支或手动触发 `workflow_dispatch` 时，CI 会使用 GitHub Actions Secrets（`MINIELEMENT_SIGNING_STORE_BASE64`、`MINIELEMENT_SIGNING_STORE_PASSWORD`、`MINIELEMENT_SIGNING_KEY_ALIAS`、`MINIELEMENT_SIGNING_KEY_PASSWORD`）通过 `-PrequireReleaseSigning=true` 构建并校验 PKCS#12 正式签名 APK，作为审查附件上传。

## 许可证

本项目采用 [GNU Affero 通用公共许可证第 3 版](LICENSE)（`AGPL-3.0-only`）。
界面组件库使用 [MiniUI 0.2.0-Beta](https://github.com/Mooncyer/MiniUI)（`AGPL-3.0-only`）。
