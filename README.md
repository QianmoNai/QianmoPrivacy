# 阡陌隐私 0.8.0

这是基于 LSPosed（libxposed API 102）的本地隐私模拟模块，并配套一个 Magisk 全局同步模块。LSPosed 模块在应用进程中替换 Android SDK/Java 读数；Magisk 模块（`QianmoGlobal`）在系统启动完成后把产品字段、构建身份字段和时区写入系统属性，使 Chrome 等应用的 native 读取路径也使用伪装值。0.8.0 的默认机型是 Pixel 4（flame），并在作用域内同时伪装 Build 指纹、主板、硬件、构建号、显示版本、增量版本和安全补丁级别。

仓库同时包含配套检测应用 [nativecheck/](nativecheck/)（原生设备检测，包名 `local.qianmo.nativecheck`），用于对比应用加入作用域前后的读数。

## 当前能力

- LSPosed 作用域内的非隔离应用进程（作用域由用户在 LSPosed 中自行勾选；本仓库不附带个人设备的 scope.list）会在启动时读取配置。
- 应用内可模拟：Build 的 MODEL/MANUFACTURER/BRAND/DEVICE/PRODUCT、FINGERPRINT/BOARD/HARDWARE/ID/DISPLAY/VERSION.INCREMENTAL/VERSION.SECURITY_PATCH、默认语言和地区、运营商、计费网络、Wi-Fi 信息、附近热点、定位和 Android ID。
- 网络净化：在作用域内隐藏 IPv6 链路、WAPI、系统 HTTP 代理和 VPN 传输标记（`ipv6`、`wapi`、`proxy`、`plainNetwork` 四个开关均默认开启）；只影响 Java API，不改变真实路由。
- `QianmoGlobal` 从本应用设置中读取机型、制造商、品牌、设备/产品代号和时区，在 `sys.boot_completed=1` 后延迟写入。除了 `ro.product.*`、`ro.build.product` 和 `persist.sys.timezone`，1.2 还会同步 `ro.build.fingerprint`、各分区构建指纹、`ro.build.id/display.id/version.incremental/version.security_patch`、`ro.product.board`、`ro.product.{system,system_ext,vendor,odm}.{model,device,name,brand,manufacturer}`；关闭/切换配置时会从 `originals.conf` 恢复。
- Chrome 的原生 UA-CH 机型由全局 `ro.product.model` 决定；Chrome 的 `Intl` 时区由全局 `persist.sys.timezone` 决定；Chrome 通过 Google Play 服务获取定位时，若 GMS 在作用域中，本模块的定位钩子会返回预设坐标；但 GMS 注入可能触发 Play Integrity 检测，见下方“Play Integrity 与 Play 商店认证”。

## 实机截图

截图来自实际测试机，已裁掉系统状态栏和底部手势条；地图截图中的账号头像已遮盖。

| 设备身份与定位设置 | 测试配置与网络净化 | NativeCheck 检测界面 |
| --- | --- | --- |
| <img src="docs/images/qianmo-identity.png" width="265" alt="阡陌隐私设备身份与定位设置"> | <img src="docs/images/qianmo-home.png" width="265" alt="阡陌隐私测试配置与网络净化"> | <img src="docs/images/nativecheck.png" width="265" alt="NativeCheck 检测界面"> |

左：设备身份与定位设置，显示机型、时区、语言、Android ID、运营商、Wi-Fi/热点和模拟定位；中：测试配置与网络净化；右：NativeCheck 保存基准/重新检测界面。

### Google Maps 模拟定位

<p align="center">
  <img src="docs/images/maps-location.png" width="300" alt="Google Maps 显示纽约模拟定位">
</p>
<p align="center"><sub>Google Maps 当前页面：定位显示纽约 / Tribeca 一带，对应本模块的模拟定位配置（本机实拍）。</sub></p>

### NativeCheck：语言与时区

<p align="center">
  <img src="docs/images/nativecheck-locale.png" width="300" alt="NativeCheck 语言与时区">
</p>
<p align="center"><sub>NativeCheck 当前页面：默认语言、应用资源语言和多个时区接口均显示 en-US / America/New_York（本机实拍）。</sub></p>

## 已知边界

- 系统语言 / ICU 语言环境不随本模块全局修改。当前预设 en-US 与系统一致；应用的 Java 语言和 Chrome 的 `navigator.language` 会随模块配置变化，但 `Intl` 语言环境仍由系统语言决定。
- 系统级 Android ID、IMEI、设备序列号等不写入全局数据；应用通过 Java 接口读取时由本模块替换，系统/native 直接读取仍可能得到原值。
- 模块不处理隔离进程（如 Chrome 渲染进程）和 system_server。
- QianmoGlobal 1.2 已覆盖常见原生构建/产品身份属性，但原生层仍可能看到真实：`ro.hardware=qcom`、`ro.product.first_api_level=28`、`ro.build.host`、`ro.build.user/date`、`ro.vendor.build.security_patch`、`ro.miui.*`、`ro.boot.hwc=CN` 等；直接读取 `/system/build.prop`、`/proc`、`/sys` 或硬件特征也不会被 Java/QGlobal 伪装覆盖。`tun0`/IPv6 原生网络痕迹仍需单独的 Zygisk 原生模块。
- Pixel 4 配置仍有无法自然匹配的硬件差异：屏幕 1080×2340、4000mAh 电池、传感器/相机数量和屏下指纹与 Pixel 4 不同。
- 热点和定位仍受目标应用自身定位权限限制。
- 新安装的应用不会自动加入 LSPosed 作用域；需要重新勾选或执行 `lspctl scope add`。本仓库不保存个人应用列表，需要自行配置作用域。
- 修改配置后需结束并重新打开目标应用；QianmoGlobal 会在开机完成后先等待 5 秒再应用产品/构建身份字段与时区，避免启动期属性修改导致 MIUI 启动循环。Java Build 伪装在重新打开目标应用后生效。修改全局 `ro.build.*` 可能影响 Play Integrity、Google 服务或 OTA，需要按自己的环境验证。

## Play Integrity 与 Play 商店认证

- LSPosed 把本模块注入 `com.google.android.gms` 时，会进入 Play Integrity 的 DroidGuard 检测链，可能导致 `MEETS_DEVICE_INTEGRITY`/`MEETS_STRONG_INTEGRITY` 失败，Play 商店显示未认证。
- 如果目标是 Play 商店认证，建议从作用域中移除 `com.google.android.gms`，保留 `com.android.vending`、`com.google.android.gsf` 和其他应用。代价是 GMS 的定位/网络伪装不再由本模块提供。实测移除 GMS 后 BASIC/DEVICE/STRONG 可以全部通过。
- 本仓库不包含 PIF、Tricky Store、keybox 或其他完整性伪装组件；那些属于独立项目，不应提交到本仓库。

### 推荐的外部搭配：PlayIntegrityFork + Tricky Store

以下项目是我们在实测中用于恢复 Play 商店“Device is certified”的第三方组件，**不在本仓库内**，请自行阅读各自 README、许可证和风险说明：

- **[PlayIntegrityFork（PIFork）](https://github.com/osm0sis/PlayIntegrityFork)**：通过 GMS DroidGuard 伪装 Build/系统属性，负责 `<A13` Play Integrity 的基础/设备完整性；可用其 `autopif4.sh --strong` 生成 Pixel Canary 指纹。
- **[Tricky Store](https://github.com/5ec1cff/TrickyStore)**：负责 KeyAttestation/keybox 伪装；配合 PIFork 和有效 keybox 可尝试通过 STRONG。
- **[TAKR keybox](https://keybox.kowx712.cc/)**：公共 RKP keybox 来源；keybox 会到期或被吊销，需要定期更换。
- **[Play Integrity API Checker](https://github.com/1nikolas/play-integrity-checker-app)**：查看 BASIC/DEVICE/STRONG 实际结果；也可在 Play 商店 → 设置 → 关于 → Play Protect 认证 查看最终状态。
- 参考讨论：[XDA PIFork 帖](https://xdaforums.com/t/module-play-integrity-fork-pifork.4761120/)、[XDA Tricky Store 帖](https://xdaforums.com/t/tricky-store-bootloader-keybox-spoofing.4683446/)。

注意：使用上述组件时，仍然需要把 `com.google.android.gms` 移出阡陌隐私作用域，否则 DroidGuard 可能检测到 LSPosed 注入而无法通过 DEVICE/STRONG；对应的 GMS 定位/网络伪装会失效。

### 实机认证结果

<p align="center">
  <img src="docs/images/play-certified.png" width="300" alt="Play 商店 Play Protect 认证：Device is certified">
</p>
<p align="center"><sub>Play 商店 → 设置 → 关于 → Play Protect 认证：Device is certified（本机实拍）</sub></p>

## 整机模式安装

1. 构建并安装 `QianmoPrivacy.apk`（0.8.0），在支持 API 102 的 LSPosed 中启用「阡陌隐私」。
2. 在 LSPosed Manager 中为需要保护的应用勾选作用域；本仓库不附带个人设备的应用列表。若需要 Chrome/GMS 定位覆盖可把 GMS 加入作用域；若需要 Play 商店完整性认证，请不要把 GMS 加入作用域（见上方说明）。
3. 将 `global/qianmo_global/` 打包为 Magisk 模块（可在 `global/` 下运行 `python build_zip.py` 生成 zip），安装后重启手机。模块会等到 `sys.boot_completed=1` 之后再写入当前配置，并在启动后持续读取设置文件进行同步。
4. 打开「阡陌隐私」修改配置。LSPosed 模块的应用内读数会在重新打开应用后生效；`QianmoGlobal` 会在下一次轮询中更新系统属性和时区。
5. 需要完全撤掉整机伪装时，在 Magisk 中停用 `QianmoGlobal`，并在 LSPosed 中停用「阡陌隐私」，然后重启。

`QianmoGlobal` 是独立的 Magisk 模块，不随 APK 一起打包。它读取 `/data/user/0/local.qianmo.privacy/shared_prefs/lab.xml` 中的 `master`、`model`、`zone`、`choice0`、`maker`、`brand`、`device`、`product`、`choice1` 等设置。关闭「启用测试配置」会使其恢复原始系统属性和时区。

## 网页 JavaScript

点主界面底部「网页 JS」打开离线测试页。点右上角 Chrome 可在 Google Chrome 打开同一张本地页。该页先读取浏览器原值，再在页面文档内模拟预设，用于验证文档内 JS 行为；浏览器原生 UA-CH 机型和 Intl 时区由系统属性决定，不在网页脚本内修改。

## 与 NativeCheck 搭配测试

仓库的 [nativecheck/](nativecheck/) 是配套的“原生设备检测”应用。它没有联网权限，在自身进程中通过 Android SDK 读取设备读数，支持保存基准和重新检测。完整说明见 [nativecheck/README.md](nativecheck/README.md)，简要流程：

1. 在 NativeCheck **未加入**阡陌隐私 LSPosed 作用域时冷启动，在权限状态一致的情况下点击「保存为基准」。
2. 在阡陌隐私中启用要验证的配置；如果同时使用 QianmoGlobal，等内容生效。
3. 把 `local.qianmo.nativecheck` 加入阡陌隐私作用域，强制停止并冷启动 NativeCheck。
4. 在 NativeCheck 中点击「重新检测」，对比 Build、网络/VPN、定位、Wi-Fi、标识符等读数。

注意：

- 两次对比必须使用相同的包名、签名和 Android 用户；卸载重装或更换签名会改变 Android ID 等读数。
- 只点「重新检测」不会重新加载 LSPosed 作用域或模块配置，切换作用域或修改配置后必须冷启动 NativeCheck。
- QianmoGlobal 的全局属性在基准和对比时都会生效；它和 NativeCheck 的应用级变化应分开理解。
- NativeCheck 仅反映它实际读取到的读数变化，不代表所有 native 或第三方检测的结论。

## 构建

使用 Windows、Python 3、JDK 17、Android Build Tools 34 和 API 30 的 android.jar。必须先设置 `JAVA_HOME_LOCAL`（为 JDK 根目录）或 `JAVA_HOME`、`ANDROID_BT`（Build Tools 目录）、`ANDROID_JAR`（android.jar 文件路径），再运行 `python build.py`。脚本从 Maven Central 和 Google Maven 下载并校验 libxposed 102.0.0 的 api、service、interface 和 D8 8.9.35。

首次构建自动生成本地测试证书，请妥善保管 `key.jks` 和 `pw`，但不要把它们提交到 Git。仓库不包含个人设备的 `scope.list`，也不包含已构建 APK 或签名密钥。完整采样验证需要使用同一签名、同一 Android 用户的 NativeCheck；可按 [nativecheck/README.md](nativecheck/README.md) 自行构建。参考 [libxposed API](https://github.com/libxposed/api) 和 [服务库](https://github.com/libxposed/service)。版本变更与 Pixel 4 一致化详情见 [release8.md](release8.md)，QianmoGlobal 1.2 的扩展见 [release9.md](release9.md)。
