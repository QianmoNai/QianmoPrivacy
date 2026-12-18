# QianmoGlobal 1.2 · 原生构建身份扩展

> 注：以下是开发时的历史记录，作用域数量与测试结果来自开发设备；本仓库不包含该设备的 `scope.list`。

## 变更

QianmoGlobal 从 1.1 升级到 1.2，在启动完成后同时写入原生构建/产品身份属性，覆盖 LSPosed Java 钩子之外的 `getprop`/JNI 检测路径：

- `ro.build.fingerprint`
- `ro.bootimage.build.fingerprint`
- `ro.vendor.build.fingerprint`
- `ro.system.build.fingerprint`
- `ro.system_ext.build.fingerprint`
- `ro.product.build.fingerprint`
- `ro.odm.build.fingerprint`
- `ro.build.id`
- `ro.build.display.id`
- `ro.build.version.incremental`
- `ro.build.version.security_patch`
- `ro.product.board`
- `ro.build.flavor`
- `ro.build.description`
- `ro.product.{system,system_ext,vendor,odm}.{model,device,name,brand,manufacturer}`

其中指纹、构建号和补丁来自机型预设：Pixel 4 对应 Android 11 `RQ3A.211001.001` / `7641976` / `2021-10-05`，Lab 预设使用各自的 `LAB*` 值。产品分区字段使用配置中的 maker/brand/device/product，因此当前显示：

```text
ro.build.fingerprint = google/flame/flame:11/RQ3A.211001.001/7641976:user/release-keys
ro.build.id          = RQ3A.211001.001
ro.build.display.id  = RQ3A.211001.001
ro.build.version.incremental = 7641976
ro.build.version.security_patch = 2021-10-05
ro.product.board     = flame
ro.build.flavor      = flame-user
ro.build.description = flame-user 11 RQ3A.211001.001 7641976 release-keys
```

`originals.conf` 增加了真实构建字段和 `ro.product.board`；关闭总开关或模型开关时，服务会恢复原始产品字段、构建字段和时区。`post-fs-data.sh` 仍为空操作，所有修改都在 `sys.boot_completed=1` 并等待 5 秒后进行，避免早期修改系统属性触发 MIUI 启动循环。

## 验证

重启后：

- `getprop ro.product.model/manufacturer/brand/device/name` = Pixel 4 / Google / google / flame / flame
- `ro.product.system/vendor/odm/system_ext` 的 model/device/name/brand/manufacturer 均已变为 Pixel 4 / flame / flame / google / Google
- 所有分区 `build.fingerprint` 已变为 `google/flame/flame:11/RQ3A.211001.001/7641976:user/release-keys`
- 安全补丁 `ro.build.version.security_patch` = `2021-10-05`
- `ro.product.board` = `flame`；`ro.build.flavor` = `flame-user`
- NativeCheck 的 Build 字段仍显示 Pixel 4 对应值
- Chrome UA-CH `model=Pixel 4`、`platformVersion=11.0.0`，WebGL=Adreno 640，时区/语言不变
- 重启后 LSPosed 正常、作用域仍为 287、QianmoGlobal 日志显示 `identity=on`，没有新的 crash buffer 记录

## 仍未覆盖的原生属性

- `ro.hardware=qcom`（为避免影响 HAL/硬件加载，本次未全局修改）
- `ro.product.first_api_level=28`
- `ro.build.host=c5-xm-ota-bd022.bj`
- `ro.build.user=builder`
- `ro.build.date=Mon Oct 25 22:15:56 CST 2021`
- `ro.vendor.build.security_patch=2021-10-01`
- `ro.miui.ui.version.name=V125`、`ro.miui.region=CN`、`ro.boot.hwc=CN` 等 MIUI/地区属性
- `/system/build.prop`、`/proc`、`/sys` 文件内容和真实硬件特征
- `tun0`、IPv6 链路本地地址和 WebRTC 原生候选地址仍需 Zygisk 原生模块才能进一步隐藏

## 风险

- 修改全局 `ro.build.fingerprint`、`ro.build.version.security_patch` 等可能影响 Play Integrity、Google 服务、Play Store/OTA 行为。本次只验证了启动、系统属性、Chrome 和 NativeCheck，未测试 Play Integrity 裁决。
- 某些系统服务在 QGlobal 应用属性前就已启动并缓存旧值，可能仍使用真实值。
- 如果在 Magisk 中停用 QianmoGlobal，重启后原生构建字段会回到真机值；0.8.0 的 Java Build 钩子仍会继续在作用域内生效。
