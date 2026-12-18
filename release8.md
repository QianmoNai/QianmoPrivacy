# 阡陌隐私 0.8.0 · 方案 A（Pixel 4 一致化）

> 后续更新：QianmoGlobal 1.2 已补充原生构建身份属性覆盖，详见 [release9.md](release9.md)。
>
> 注：以下是开发时的历史记录，作用域数量与测试结果来自开发设备；本仓库不包含该设备的 `scope.list`。

## 变更

- 默认机型从 **Pixel 9 Pro** 改为 **Pixel 4（flame）**，并移除 Pixel 9 Pro 选项。
- 旧配置自动迁移：`choice0=Pixel 9 Pro` 会改为 `Pixel 4`，同时把 maker/brand/device/product 更新为 Google/google/flame/flame，`v0` 设为 0。
- 在作用域应用内新增 Java Build 身份伪装：
  - Build.FINGERPRINT = `google/flame/flame:11/RQ3A.211001.001/7641976:user/release-keys`
  - Build.BOARD = `flame`
  - Build.HARDWARE = `flame`
  - Build.ID = `RQ3A.211001.001`
  - Build.DISPLAY = `RQ3A.211001.001`
  - Build.VERSION.INCREMENTAL = `7641976`
  - Build.VERSION.SECURITY_PATCH = `2021-10-05`
- 这些值与 Pixel 4 的 Android 11 2021-10 版本、Qualcomm SM8150 / Adreno 640 / 6GB RAM 一致；T-Mobile/US/纽约/美国出口也继续沿用。
- QianmoGlobal 本次不改动；它仍只从 lab.xml 同步产品字段（ro.product.model/manufacturer/brand/device/name、ro.build.product）和时区。其余构建字段通过 LSPosed Java 层伪装。

## 验证

- 安装后旧配置迁移成功：lab.xml 中 `choice0=Pixel 4`、`maker=Google`、`brand=google`、`device=flame`、`product=flame`。
- QGlobal 轮询后全局产品字段为 Pixel 4 / Google / google / flame / flame。
- 重启后 NativeCheck 应用内读取：
  - Build.MODEL = Pixel 4
  - Build.MANUFACTURER = Google
  - Build.BRAND = google
  - Build.DEVICE / Build.PRODUCT = flame
  - Build.BOARD / Build.HARDWARE = flame
  - Build.FINGERPRINT = google/flame/flame:11/RQ3A.211001.001/7641976:user/release-keys
  - Build.VERSION.SECURITY_PATCH = 2021-10-05
- Chrome 页面读取：
  - UA-CH `model = Pixel 4`，`platformVersion = 11.0.0`
  - WebGL renderer = `ANGLE (Qualcomm, Adreno (TM) 640, OpenGL ES 3.2)`
  - `Intl` 时区 America/New_York，语言 en-US
- 重启后系统稳定，QianmoLab 未报告新 hook 错误，LSPosed 正常，作用域仍为 287 个包。

## 仍存在的差异

- 真实原生属性仍保留 Xiaomi 值：`ro.build.fingerprint`、`ro.product.board=raphael`、`ro.hardware=qcom`、`ro.build.version.security_patch=2021-10-01`、`ro.product.system.model=Redmi K20 Pro` 等。Java `Build` 字段已改，但原生 `getprop`/文件系统读取仍能发现。
- Pixel 4 与真机仍有硬件差异：
  - 屏幕 1080×2340（Chrome CSS 393×851） vs Pixel 4 1080×2160（约 393×785）
  - 电池 4000mAh vs Pixel 4 2800mAh
  - 传感器数量/厂商和 camera device ID 不同
  - 真机有屏下指纹，Pixel 4 没有指纹传感器；Pixel 4 使用 Face Unlock
  - Build.HOST/TIME、radio、Bootloader 等字段仍为真机值
- 以上差异可能被高等级原生检测或设备规格比对发现；若要继续处理原生属性，需要第二阶段扩展 QianmoGlobal（仅修改安全属性）或 Zygisk 原生 hook，并重新做启动稳定性测试。
