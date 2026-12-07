<div align="center">

# NetMusic

基于 [Godwin9527/Mei](https://github.com/Godwin9527/Mei)（其源自 [ljyh223/Mei](https://github.com/ljyh223/Mei)）二次开发的网易云音乐第三方播放器（Android）

<img src="./screenshot/logo.png" width="120px" style="border-radius:12px"/>

![Android](https://img.shields.io/badge/Platform-Android-green?logo=android)
![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack%20Compose-blue)
![License](https://img.shields.io/badge/License-Apache%202.0-orange)
![Version](https://img.shields.io/badge/Version-2.4.3-blue)

</div>

## 关于 NetMusic

NetMusic 是 [Godwin9527/Mei](https://github.com/Godwin9527/Mei) 的个人定制分支，而 Godwin9527/Mei 又源自原作者 [ljyh223/Mei](https://github.com/ljyh223/Mei)。本分支保留上游完整的播放、歌词、音源与界面能力，并在此之上做了本仓库自用的功能补充与问题修复。

上游 Mei 面向 Android 的音乐播放器，围绕日常听歌、歌单管理和歌词阅读设计，支持手机和平板并根据可用空间调整页面布局。本分支沿用这套架构，改动集中在「云盘播放」「平板体验」「构建发布」三块，详细清单见下一节。

## 本仓库相对上游的改动

### 新增功能

- **我的云盘播放**：音乐库页顶部新增「我的云盘」入口，登录后可浏览网易云云盘歌曲列表，支持点击播放、播放全部、下拉刷新与分页加载。播放复用应用既有的播放引擎，体验与普通歌单一致。
- **应用内自更新**：设置中的「检查更新」已指向本仓库的 Release，发布新版本后可直接在应用内下载并覆盖安装，无需手动卸载重装。

### 问题修复

- **歌单详情崩溃**：上游 `PlaylistDetail` 模型将 `subscribed` 声明为非空布尔，而接口对部分歌单返回 `null`，进入歌单详情即崩溃。已改为可空并给出默认值。
- **云盘列表解析失败**：云盘接口 `/weapi/v1/cloud/get` 的 `data` 实际是数组、歌曲包在 `privateCloud` / `simpleSong` 嵌套结构中，且部分歌曲的 `ar`（歌手）、`id`、`dt` 可能为 `null`。已按真实返回结构重写模型，全字段可空容错。
- **平板/宽屏下播客入口消失**：播客区块此前只在手机布局渲染，平板布局没有对应入口。已在平板布局补上。
- **平板/宽屏下无法自定义音乐库排序**：排序入口按钮被 `if (!tablet)` 挡住，且平板布局的区块顺序是写死的、不读取排序配置。已放出入口，并让平板布局按用户设置的区块顺序渲染。

### 构建与发布

- **APK 瘦身**：为 debug 构建开启与 release 相同的 R8 代码压缩与资源收缩，包体由约 128 MB 降至约 44 MB（debug 仍保留符号表，故大于上游 release 包的约 23 MB）。同时补充 kotlinx.serialization 的 keep 规则，避免压缩误裁导致解析崩溃。
- **固定签名**：CI 改用仓库内固定的 keystore 签名（此前 GitHub Actions 每次运行都会重新生成 debug keystore，导致签名变化、无法覆盖安装、应用私有数据被清空）。签名固定后，升级可直接覆盖安装，播放记录与订阅不再丢失。
- **产物按 ABI 拆分**：构建产物拆分为 `arm64-v8a` 与 `x86_64` 两个独立下载项，按需下载，不必同时下载另一架构。
- **应用标识调整**：应用名称改为 NetMusic，启动图标替换为自定义图标。

## 同步上游

上游发布新版本时，有三种方式把改动合进来，按自动化程度从低到高排列：

**1. GitHub 网页「Sync fork」（最简单）**

仓库首页点 `Sync fork` → `Update branch`。适用于上游改动与本分支改动没有冲突的情况。

**2. 定时自动检查（已内置）**

`.github/workflows/sync-upstream.yml` 每天自动检查一次 `Godwin9527/Mei`：

- 没有新提交 → 直接跳过，不产生任何噪音；
- 有新提交且能干净合并 → 自动创建分支并开一个名为「同步上游」的 PR，等一键合并；
- 有新提交但存在冲突 → 不改动任何分支，开一个 Issue 列出冲突文件，等待手动处理。

也可以在 Actions 页面手动点 `Run workflow` 立即检查一次。

**3. 全自动合并（不推荐，默认不开启）**

如果希望上游有新提交就直接合并到 `main`，把 `sync-upstream.yml` 里的开 PR 步骤换成直接 `git push origin HEAD:main` 即可。本项目保留了人工确认这一步：上游改动常与「云盘播放」「平板布局」两处定制重叠，自动合并有可能语义上覆盖掉定制逻辑而编译仍能通过，编译不报错但功能退化。

合并上游后如需要发新版：递增 `app/build.gradle.kts` 中的 `versionCode` / `versionName`，推送到 `main` 即会触发编译，随后发布 Release，应用内「检查更新」即可覆盖安装。

## 功能与特色（继承自上游）

### 播放与音频

- **LX 自定义音源**：支持从本地文件或链接导入 JS 脚本，管理多个音源的启用状态和顺序。网易云音源不可用或仅提供试听时，可按设置尝试备用音源。
- **智能歌曲过渡**：根据歌曲的节拍和小节强拍尝试衔接，也可选择固定时长淡化。
- **USB 独占播放**：通过 USB 直连音频设备播放；提供参数均衡器、频响曲线、预设和混响设置。
- **本地与下载**：扫描本地音乐，管理下载音质、保存位置和音乐缓存。

### 封面、歌词与播放器

- **动态封面**：支持匹配 Apple Music 和网易云的动态封面，可分别选择来源；无可用动态封面时回退至静态封面。
- **歌词体验**：支持逐字歌词、翻译和音译，可点击歌词跳转播放进度，也可开启桌面歌词。
- **ColorOS 锁屏歌词**：向支持的系统提供歌词数据，实际显示取决于系统版本及兼容情况。
- **播放器个性化**：提供不同播放器样式、动态背景、封面样式、进度条和播放操作设置。

### 发现与界面

- **音乐发现**：浏览推荐、每日推荐、排行榜，搜索歌曲、歌手、专辑与歌单，使用听歌识曲。
- **音乐库与歌单**：浏览自建和收藏歌单、最近播放及本地音乐，支持歌单歌曲排序。
- **手机与平板适配**：根据可用窗口空间调整歌单、播放器和设置页面布局。
- **主题外观**：支持动态主题、主题色、玻璃材质及动画设置。

动态封面、备用音源和歌词的可用性取决于内容及服务；USB 独占播放取决于设备兼容性，启用后部分音效和歌曲过渡不可用。请仅导入可信来源的音源脚本。

## 安装

从本仓库的 [Releases](https://github.com/ZHAOSHANHE33/Mei/releases) 页面下载适合设备架构的 APK：

| 架构 | 适用设备 |
| --- | --- |
| `arm64-v8a` | 绝大多数现代安卓手机 |
| `x86_64` | 模拟器、少数 Intel 平板 |

应用最低支持 Android 10（API 29）。

> 首次从上游 Mei 或其他签名版本切换过来时，因签名不同需先卸载再安装；此后的版本均可在应用内「设置 → 检查更新」直接覆盖安装。

## 登录网易云音乐

在应用中打开 **设置 → 账号 → 扫码登录**，使用网易云音乐 App 扫描二维码并确认。只有一台设备时，可以先截取二维码，再从网易云音乐 App 的扫一扫相册中识别。

如果扫码不可用，也可以在同一页面手动填写 `MUSIC_U`：只填写字段的值，不要包含 `MUSIC_U=`、`cookie=`、分号、空格或其他字段。填写后可使用"测试 Cookie"检查登录状态。

手动获取时，可登录网易云音乐网页版，在浏览器开发者工具的网络请求中找到 `MUSIC_U` 并复制其值。Cookie 相当于账号凭据，请妥善保管，不要将其分享或提交到公开仓库。Cookie 失效时需要重新获取。

## 界面预览

<table>
  <tr>
    <td><img src="./screenshot/2026-10-28/home.jpg" width="200"></td>
    <td><img src="./screenshot/2026-10-28/find.jpg" width="200"></td>
    <td><img src="./screenshot/2026-10-28/library.jpg" width="200"></td>
  </tr>
  <tr>
    <td><img src="./screenshot/2026-10-28/player_cover.jpg" width="200"></td>
    <td><img src="./screenshot/2026-10-28/player_lyric.jpg" width="200"></td>
    <td><img src="./screenshot/2026-10-28/player_comment.jpg" width="200"></td>
  </tr>
  <tr>
    <td><img src="./screenshot/2026-10-28/player_dynamic_cover.jpg" width="200"></td>
    <td><img src="./screenshot/2026-10-28/player_pure_cover.jpg" width="200"></td>
    <td><img src="./screenshot/2026-10-28/setting.jpg" width="200"></td>
  </tr>
</table>

## 从源码构建

项目使用 Gradle Wrapper。构建前请准备 JDK 21、Android SDK、NDK、CMake 3.22.1，以及 Rust 和 Cargo；原生 USB 模块的工具链与目标架构要求见 [Rust USB 构建说明](app/src/main/rust/mei-usb-core/README.md)。

```bash
./gradlew :app:assembleDebug
```

本仓库的 CI 使用 `.github/workflows/beta-build.yml` 构建 debug 包，签名密钥以 base64 形式存放于 `android/debug.keystore.b64`，构建时解码到 `app/debug.keystore` 并由 `signingConfigs.ciDebug` 显式引用。

项目结构与各功能的修改入口见 [整体架构与修改入口](docs/architecture.md)。正式发布与测试包的构建流程分别见 [正式发布构建](docs/release-build.md) 和 [Beta 构建](docs/beta-build.md)。

## 开源致谢

本项目基于 [Godwin9527/Mei](https://github.com/Godwin9527/Mei) 二次开发，Godwin9527/Mei 又基于原作者 [ljyh223/Mei](https://github.com/ljyh223/Mei)。感谢两位作者及所有上游贡献者。上游项目采用 [Apache License 2.0](LICENSE)，本分支同样遵循该协议。

上游及其他项目：

- [Godwin9527/Mei](https://github.com/Godwin9527/Mei)：本分支的直接上游，云盘、平板布局、播客等能力均来自这里。Godwin9527 持续发布 2.3.x 版本，本仓库跟随其更新。
- [ljyh223/Mei](https://github.com/ljyh223/Mei)：Mei 的原创项目，本项目的根源。
- [amll-ttml-db](https://github.com/Steve-xmh/amll-ttml-db)：歌词数据。
- [accompanist-lyrics-ui](https://github.com/6xingyv/accompanist-lyrics-ui.git)：歌词组件。
- [qrcDecrypt](https://github.com/TLittlePrince/qrcDecrypt)：QRC 解密算法。
- [BeatNet](https://github.com/mjhydri/BeatNet)：用于智能过渡的节拍与小节强拍识别；模型署名和转换说明见 [THIRD_PARTY_NOTICES](THIRD_PARTY_NOTICES)。
- [MeiloX](https://github.com/NEORUAA/MeiloX)：迷你播放器与底栏交互参考。
- [NeriPlayer](https://github.com/cwuom/NeriPlayer)：USB 原生音频传输参考。

其他第三方组件及其许可说明见项目中的 [THIRD_PARTY_NOTICES](THIRD_PARTY_NOTICES)。

---

NetMusic 是基于 Mei 的个人定制分支，持续跟进上游并维护自用改动。

NetMusic 2026 · 基于 Mei（Godwin9527）· 原创作者 ljyh223
