# DismissTag

DismissTag 是一个 Android LSPosed 模块。按应用独立设置语言与地区、时区、SIM 和部分隐私选项。系统虚拟定位集中在首页的 Root 页面。

## 安装与使用

1. 从 [GitHub Releases](https://github.com/givsk983/Dismiss-Tag/releases/latest) 下载并安装带版本号的 APK。APK 使用调试签名，覆盖安装需要沿用原签名。
2. 在 LSPosed 管理器中启用模块，并将需要配置的应用加入作用域。
3. 打开 DismissTag（坐忘道），从已安装应用中按名称搜索并选择，查看它是否已在 LSPosed 中勾选，再启用并保存配置。
4. 强行停止并重新打开目标应用，让它读取新配置。

需要让多个应用共用配置时，在首页点「新建模板」，填写名称和配置并保存。按应用名称或包名搜索，勾选所需应用，再点「保存关联」。之后可从首页打开模板修改配置或重新勾选应用。每个应用使用一个模板，取消勾选或删除模板后会恢复该应用原有的独立配置。目标应用需要在 LSPosed 管理器中勾选，变更配置或关联后需要重新启动目标应用。

在应用配置页可以通过「一键应用地区预设」同时设置运营商、语言与地区和时区，保存后可以逐项调整。

首页「已配置」列出保存过的应用，包括配置已关闭的应用。应用列表在本机读取，LSPosed 勾选状态在返回配置应用时刷新。框架不可用时，已记下的配置条目仍可查看，勾选状态显示为未知。

## Root 系统定位与基站

1. 打开首页的「系统定位与基站 · Root」，在地图上点选或手动输入 WGS84 坐标。旧版按应用或模板保存的定位设置不再生效，更新后重启设备以重新加载模块。
2. 点「开始 / 更新定位」并在 Root 管理器中授权。模块通过 Android 系统定位服务发布模拟位置，覆盖系统提供的 GPS、网络及可用的 fused 定位提供器。系统的位置开关和调用方权限仍然适用，定位结果带有 Android 的模拟标记。
3. 需要同步 LTE 小区时，在 LSPosed 勾选「系统框架」和「电话服务（com.android.phone）」并重启。首页设置自己的 [OpenCellID API Key](https://docs.opencellid.org/docs/getting-started/first-lookup)，开启「定位时同步附近 LTE 小区」。开始或更新定位时查询选定坐标 900 米内的 LTE 记录，使用查询结果中距离最近的有效小区。小区位置为众包估计值，缺失的 PCI 或 EARFCN 保留为未知。无数据或查询失败时只发布定位。
4. 点「停止定位」可停用同步的小区、移除模拟提供器并恢复开始前的模拟定位授权。若进程被强行停止，重新打开此页，点「恢复系统定位设置」。Root 操作保留原有 SELinux 模式与策略。LTE 模拟作用于受支持的 Android 电话服务查询与回调，实际无线连接仍由调制解调器管理。

系统定位在 Root 授权后立即发布，LTE 匹配随后进行。如果应用仍显示原地址，在「系统定位与基站 · Root」点「检查系统定位」，查看各提供器的最近位置是否有模拟标记，以及位置更新的时间。检查仅在点按时请求前台位置权限，界面只显示模拟标记和更新时间。高德等地图应用也可能使用 Wi-Fi、基站或缓存独立定位。

谷歌地图等应用可通过 Google Play 获取融合定位。使用此类应用时，可在同一页面打开「同步 Google Play 融合定位」，再点「开始 / 更新定位」。首次同步需要向 DismissTag 授予使用期间的位置权限，选择大致位置即可。这个开关会影响使用该服务的应用，停止定位时退出 Google Play 模拟模式。「检查系统定位」也会显示 Google Play 融合定位结果。系统可用性、定位权限和模拟标记仍然适用。

## 应用定位隐私

在 LSPosed 作用域中勾选需要保护的应用。在 DismissTag 打开该应用或其关联模板，启用配置，勾选「设备隐私」里的「保护真实位置」，保存后强行停止并重新打开目标应用。

开启后，模块在目标进程中过滤 Android `LocationManager` 的缓存和回调、通过常见 Intent 附件读取的位置以及 Google 融合定位的 `LocationResult`，保留带 Android 模拟标记的位置。该开关还限制原始卫星定位消息、Wi-Fi 扫描与接入点标识、附近基站查询和回调、蓝牙设备扫描。需要提供模拟位置时，在「系统定位与基站 · Root」启动虚拟定位。

地图应用可能拒收模拟位置，也可能继续显示以前的蓝点。应用自有缓存、账号地址和服务端根据 IP 推算的位置由各应用处理。需要在系统权限层限制目标应用访问传感器时，可在 Android 的应用权限中停用「位置」和「附近设备」。

### 地图来源

- OpenStreetMap 可显示联网街道底图。主源不可用时会尝试 OpenStreetMap France 的 HOT 底图，联网地图均不可用时显示离线陆地轮廓和预设城市。可以重试底图或直接使用城市预设。离线概览的陆地轮廓来自 [Natural Earth 1:110m Land](https://github.com/nvkelso/natural-earth-vector/blob/v5.1.2/geojson/ne_110m_land.geojson)。
- 点「高德地图」可以配置自己的 Web 端（JS API）Key 和安全密钥（jscode），随后使用[高德官方选址组件](https://lbs.amap.com/api/lightmap/guide/picker/)。凭据存于本机，加载选址时由高德验证。也可打开[高德坐标拾取器](https://lbs.amap.com/tools/picker)并粘贴「经度,纬度」，此方式不用在应用内配置 Key。
- 选择高德位置后，应用对中国大陆区域的 GCJ-02 坐标做近似反算，保存为 WGS84。区域判定使用 [Natural Earth 1:50m Admin 0](https://github.com/nvkelso/natural-earth-vector/blob/v5.1.2/geojson/ne_50m_admin_0_countries.geojson) 的近似轮廓，边境附近的坐标需核对。

## 运行与构建

- Android 8.0 或更高版本，LSPosed Modern API 101+，并启用远程配置支持。
- 手动检查更新时，应用会连接 GitHub。
- 从源码构建需要 JDK 17 或以上、Android SDK 36 和 Android NDK 27.0.12077973。Windows 下请从纯 ASCII 路径运行 `gradlew.bat :app:assembleDebug`，输出文件位于 `app/build/outputs/apk/debug/app-debug.apk`。

[libxposed Modern API](https://github.com/libxposed/api) · [远程配置服务](https://github.com/libxposed/service)

## SIM 详细身份

开启「伪装 SIM 与运营商」后，可展开详细身份，分别填写运营商名称（SPN）、MCC/MNC、两位 ISO 国家码、IMSI、ICCID、手机号（MSISDN）、GID1 与 GID2。运营商字段留空沿用地区预设，身份字段留空保持隐藏；IMSI 前缀必须匹配运营商代码。相关 TelephonyManager、SubscriptionInfo、部分 UICC 接口及运营商系统属性使用同一份配置。双卡使用相同的伪装值，保留实际卡槽、连接与权限状态；不改变实体 SIM，也不绕过系统的号码读取权限。eSIM EID 继续隐藏。

界面采用坐忘道意象：墨绿底色、旧纸卡面、朱砂强调、红中麻将牌与法帖分节，支持浅色和深色模式。

SIM 配置回归检查可运行 `powershell -ExecutionPolicy Bypass -File tests/run-sim-checks.ps1`，使用本机 JDK 和 Android SDK，无需连接手机。

## 使用范围

请仅在有权管理的设备和应用中使用，并遵守相关服务规则。配置的适用范围取决于 Android 接口、系统权限和框架版本；不改变实体 SIM 或网络侧信息，不保证第三方服务的兼容性或账号状态。

