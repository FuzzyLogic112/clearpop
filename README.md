# 静屏 · ClearPop

[![Language: Kotlin](https://img.shields.io/badge/Language-Kotlin-7F52FF?logo=kotlin&logoColor=white)](#目录结构)
[![Android: 8.0+](https://img.shields.io/badge/Android-8.0%2B%20Rootless-3DDC84?logo=android&logoColor=white)](#下载与安装)
[![Privacy: Zero Network](https://img.shields.io/badge/Privacy-0%20Network%20Permission-15803D)](#零联网隐私保证)
[![License: MIT](https://img.shields.io/badge/License-MIT-F59E0B)](LICENSE)

**零联网权限、免 Root、不占 VPN 槽位** 的原生 Kotlin + Jetpack Compose 安卓弹窗与开屏广告拦截 App。

装完开启系统无障碍服务即可开箱使用，自动跳过开屏广告、关闭应用内活动/推广弹窗、更新/好评打扰与青少年模式提示，并支持悬浮「指哪拦哪」可视化抓控件添加自定义规则。

**安卓安装包下载（GitHub Releases 已签名 `.apk`）：https://github.com/FuzzyLogic112/clearpop/releases/latest**

---

## 界面预览（原生 Jetpack Compose · 冰雾磨砂多画风）

![静屏 ClearPop 安卓端多画风界面预览](docs/preview.png)

---

## 核心特性

- **物理级零联网隐私保证**：`AndroidManifest.xml` 彻底**不声明 `INTERNET` 与 `ACCESS_NETWORK_STATE` 权限**，每次 CI 构建都会对最终 `.apk` 二进制执行 `aapt2 dump permissions` 强校验；App 内「设置 → 本机实时零联网权限自检」也可随时查验。
- **开箱即用 4 类精准弹窗策略**：
  1. **开屏广告秒跳**：识别「跳过 / 跳过 3s / Skip / 关闭广告」及主流开屏资源 ID，严格限制字数与控件尺寸，绝不误点聊天消息。
  2. **应用内弹窗广告关闭**：识别高置信广告关闭描述/资源 ID 与带促销语境的关闭钮，自动避开左上角导航返回区。
  3. **更新与好评打扰**：仅在同窗口检测到「发现新版本 / 给个好评」等语境时才点击「暂不更新 / 以后再说 / 残忍拒绝」。
  4. **青少年模式提示**：仅在检测到「青少年模式 / 未成年人模式」语境时才点击「我知道了」，绝不误点银行或系统风险确认窗。
- **五道防误点护栏**：系统桌面/设置/输入法/银行默认安全白名单、输入框聚焦编辑自动暂停、规则冷却防抖（默认 `1200ms`）、单页点击爆发上限（防止死循环）、拦截日志一键「加白名单」反悔。
- **悬浮「指哪拦哪」自定义规则采集**：可选开启（默认不索要悬浮窗权限），支持 **精确控件 ID**、**关键词 + 上下文约束**、**屏幕比例坐标（`dispatchGesture`）** 三层规则，且优先于内置规则执行。
- **4 套冰雾磨砂原生画风 + 快捷控管**：内置 **冰瓷冰雾 / 侘寂青瓷 / 曜石冰雾 / 沙漠钛金** 4 套 Compose 材质画风，支持下拉状态栏 `TileService` 快捷磁贴一键暂停/恢复，以及通过系统 SAF（零存储权限）导出/导入 JSON 规则备份。

---

## 下载与安装

1. 前往 **[GitHub Releases](https://github.com/FuzzyLogic112/clearpop/releases/latest)** 下载最新 `ClearPop-v*-android.apk`（已完成 v2/v3 签名，支持 Android 8.0 及以上免 Root 设备）。
2. 安装后打开 **静屏 · ClearPop**，点击首页 **「前往开启无障碍」**，在系统无障碍列表中启用 **「静屏弹窗拦截服务」**。
3. 可按需在首页点「打开系统电池/应用详情」设为无限制防系统杀后台，或在下拉状态栏编辑按钮中添加 **「静屏拦截」** 快捷开关。

---

## 零联网隐私保证

- 不声明 `android.permission.INTERNET`、`ACCESS_NETWORK_STATE`、`READ_EXTERNAL_STORAGE` 等敏感权限。
- 不占用系统 VPN 槽位，不影响任何网络加速或代理软件。
- 所有拦截日志、自定义规则与白名单均仅存于设备本地 Room 数据库与 DataStore 中。

---

## 本地构建与测试

环境要求：JDK 17+（推荐 JDK 21）、Android SDK（API 35）

```bash
git clone https://github.com/FuzzyLogic112/clearpop.git
cd clearpop

# 运行 70 项 JVM 核心单元测试（含李跳跳规则导入/表达式/hashCode/返回键、FastQuery 计划器、状态栏防刷屏免疫、8款热门 App 精准规则、Manifest 零联网断言）
./gradlew testDebugUnitTest

# 运行 Android Lint 静态检查与构建
./gradlew lintDebug assembleDebug
```

### 已验证项
- `./gradlew testDebugUnitTest`：7 个测试文件 / **70 项核心单元测试全部通过**（含李跳跳格式 JSON 导入与 `= / + / - / &` / `GLOBAL_ACTION_BACK` / 坐标范围 / `hashCode` 包名引擎、`FastQuery` 原生直查计划器、非阻塞合流后台扫描、状态栏事件免疫防刷屏、8 款热门 App 精准规则、XML DOM 级 `LAUNCHER` 入口校验与零联网断言）。
- `./gradlew lintDebug` & `assembleRelease`：GitHub Actions（`ubuntu-latest` + JDK 21 + Android SDK 35）全绿通过，且经 `aapt2 dump badging` 实测确认 `launchable-activity: io.github.fuzzylogic112.clearpop.MainActivity`、经 `aapt2 dump permissions` 实测最终 APK 二进制 **0 网络权限**、`apksigner verify` v1/v2/v3 签名校验通过。
- *未实测说明*：界面预览图 `docs/preview.png` 为按 Compose 组件结构绘制的视觉展示图；实机已在小米澎湃OS 真机打开验证主界面与悬浮窗授权，多品牌全量弹窗场景仍持续迭代中。

---

## 目录结构

```text
clearpop/
├── .github/workflows/
│   ├── ci.yml                     # push/PR 自动运行单测、Lint 与 APK 零联网权限核验
│   └── release.yml                # 打 tag 自动编译、v2/v3 签名并发布 APK 到 GitHub Releases
├── app/src/main/
│   ├── AndroidManifest.xml        # 严禁声明 INTERNET 权限；注册无障碍服务与快捷磁贴
│   └── java/io/github/fuzzylogic112/clearpop/
│       ├── core/                  # 纯 Kotlin 拦截引擎（无 Android 依赖，100% JVM 可单测）
│       ├── data/                  # Room 本地数据库与 DataStore 偏好设置
│       ├── service/               # 无障碍服务、节点快照映射、悬浮采集球与快捷磁贴
│       └── ui/                    # Jetpack Compose 4 套冰雾画风与 4 大主页面
├── app/src/test/                  # 70 项 JVM 单元测试
├── docs/preview.png               # 原生界面预览图（右下角标注编程语言）
├── .gitattributes                 # 确保 GitHub 右侧 Languages 准确主显 Kotlin
├── LICENSE                        # MIT License
└── README.md
```

---

## 开源参考与致谢

本项目核心理念参考并致敬以下优秀开源项目（全部采用原生自主编写，严格遵循开源协议）：
- [zfdang/Android-Touch-Helper](https://github.com/zfdang/Android-Touch-Helper)（MIT）：零联网无障碍三层规则（控件 ID / 关键词 / 坐标）思路
- [gkd-kit/gkd](https://github.com/gkd-kit/gkd)（GPL-3.0）：现代 Kotlin/Compose 无障碍节点匹配与弹窗规则分层理念

## License

[MIT](LICENSE)
