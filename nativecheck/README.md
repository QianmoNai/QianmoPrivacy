# 原生设备检测（NativeCheck）1.2

包名：`local.qianmo.nativecheck`

这是 [阡陌隐私](../README.md) 的配套本地检测应用。它用 Android SDK 在自己的进程中读取设备信息，不申请联网权限，也不读取其他应用的数据；通过保存本地基准和对比 58 项读数，用来观察把本应用加入阡陌隐私 LSPosed 作用域前后的差异。

## 与阡陌隐私搭配测试

### 准备

- 需要安装并启用阡陌隐私（LSPosed）以及可选的 QianmoGlobal（Magisk）。QianmoGlobal 只在需要验证全局原生属性时启用；如果启用，请在基准和对比时保持相同配置，并等它完成应用。
- 基准和对比必须使用**同一个 NativeCheck APK、同一个包名、同一个签名、同一个 Android 用户**。更换 APK 签名、卸载重装或切换用户都会改变 Android ID 等读数。
- 两次测试的定位、电话状态等权限状态应保持一致。NativeCheck 的权限说明在界面右上角。

### 步骤

1. **保存基准**：在 LSPosed 中确保 `local.qianmo.nativecheck` **未**勾选到阡陌隐私作用域，强制停止 NativeCheck 后冷启动，按需授予权限，点击「保存为基准」。如果启用 QianmoGlobal，先等待其设置生效。
2. **配置阡陌隐私**：在阡陌隐私中启用要验证的机型、语言/地区、定位、网络净化等开关。如果同时使用全局模式，等待 QianmoGlobal 完成同步。
3. **加入作用域**：在 LSPosed 中把 `local.qianmo.nativecheck` 加入阡陌隐私作用域，然后强制停止 NativeCheck 并冷启动。
4. **重新检测**：打开 NativeCheck，点击「重新检测」，对比 Build 身份、网络/VPN、定位、Wi-Fi、标识符等读数。已经保存的基准会一直保留到被替换或清除应用数据。

只点「重新检测」不会重新加载作用域或模块配置；切换作用域、修改阡陌隐私配置后都需要冷启动 NativeCheck。

### 结果怎么读

- **有变化**：当前读数与基准不同。网络、时间、系统状态或权限变化也可能造成差异。
- **新增读数**：基准没有返回、当前有返回。
- **无结果**：系统限制、空值、缺少权限或超时。
- 本测试只覆盖上层 Android SDK 公开接口，不代表所有 native、NDK、特权调用或第三方应用检测。读数变化只说明发生了差异，不等于某个应用一定会如何判定。

NativeCheck 会把基准保存在应用私有 SharedPreferences，报告保存在私有目录 `files/report.json`，并关闭 Android 自动备份。标识符、SSID 和 BSSID 使用每次安装随机生成的本地盐值和 SHA-256 做对比，报告中隐藏摘要，只保留“相同/变化”的结论。定位只在应用前台请求，至多等待约 6 秒，界面只显示与预设中心的距离范围，不保存坐标。

## 权限

- `ACCESS_NETWORK_STATE`、`ACCESS_WIFI_STATE`：读取网络、Wi-Fi 和 VPN 场景。
- `ACCESS_COARSE_LOCATION`、`ACCESS_FINE_LOCATION`：验证定位读数；不授权时显示无结果。
- `READ_PHONE_STATE`：读取电话状态相关字段；Android 可能进一步限制 IMEI、SIM 序列号和设备序列号。

## 构建

需要 Python 3、JDK 17、Android SDK Platform 30 的 `android.jar` 和 Android Build Tools 34。设置：

- `JAVA_HOME_LOCAL`（或 `JAVA_HOME`）：JDK 根目录；
- `ANDROID_BT`：包含 `aapt2.exe`、`zipalign.exe` 和 `lib/` 的 Build Tools 目录；
- `ANDROID_JAR`：API 30 的 `android.jar` 路径。

然后在本目录运行 `python build.py`。首次构建会在当前目录生成 `key.jks` 和 `pw` 并输出 `NativeCheck.apk`；不要提交这两个签名文件。自行构建的 APK 签名与开发者原有安装不同，不能直接覆盖旧包；请从基准开始一直使用同一签名的 APK。

本目录只包含 NativeCheck 源码，不包含已构建 APK、测试报告、基准数据或开发者签名密钥。
