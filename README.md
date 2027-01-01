# FindYou · 家人互助

FindYou 是一款面向孩子、老人和家人的中文 Android 应用。添加一个信任的号码后，使用者可以打开拨号界面、向家人求助或报平安。家人也可以通过短信请求对方回复。双方无需注册账号，对方无需安装 FindYou。

> 紧急情况下请优先拨打当地紧急电话。FindYou 不会自动呼救，也无法确认对方是否收到或看到了短信。

<p>
  <img width="30%" alt="首次使用时的中文首页" src="docs/images/home.png">
  <img width="30%" alt="深色模式下已设置家人电话的首页" src="docs/images/night.png">
  <img width="30%" alt="可移除位置的求助短信预览" src="docs/images/message.png">
</p>

界面截图由 Compose 在 Robolectric 中渲染，使用虚构号码和示例坐标。

## 在手机上使用

1. 点「添加家人电话」，输入中国大陆手机号、带区号的座机号，或带 `+` 和国家或地区代码的国际号码。要收发短信，请选用支持短信的号码。「修改」中可以更换或删除号码。
2. 点「给家人打电话」打开拨号应用。点「发短信求助」「报平安」或「请家人报平安」可预览短信。核对收件人和内容后，点「打开短信」，在系统应用中确认发送。系统应用可能不支持预填内容，发送前请再次检查。运营商可能收取费用。
3. 求助或报平安时可以点「添加位置」。授权大致位置即可尝试定位，也可选择精确位置。预览中会显示时间、经纬度和可用的精度信息。可以移除位置、取消定位或不加位置继续。请求家人报平安时不会附带发起人的位置。
4. 「让手机响铃」用于让附近的人注意到这台手机。响铃或振动最长 10 秒，可立即停止。遵守系统静音、振动和勿扰设置，不更改音量。
5. 「查看本机通话和短信」会打开本机电话或短信应用，方便本人和家人一起查看。部分设备需要手动进入系统应用。

### 数据和权限

- 仅保存一个家人号码，使用应用私有目录下的 Preferences DataStore。没有账号、服务器、广告、分析 SDK 或网络权限。应用已关闭系统备份，并通过 XML 规则排除号码文件。
- 仅声明振动和前台定位的 Android 系统权限。定位按次发起，最长等待 20 秒，拒绝权限不会影响求助短信或拨号。可在系统设置中撤销权限。
- 不保存位置历史。预览中的位置会在两分钟后、应用转入后台、关闭预览或更换收件人时移除。打开短信应用后，草稿及后续通信由该应用和运营商处理，FindYou 无法撤回。
- 为保护号码和位置，Android 13 及以上关闭最近任务缩略图，Android 8–12 通过安全窗口限制截屏和录屏。
- **从 1.x 升级**时需要重新添加号码。旧版号码和开关只在进程内存中保存。新版移除了通信监听服务和自动转发，无法远程读取手机、触发响铃、拨号或跟踪位置。

## 开发与构建

最低支持 Android 8.0（API 26）。使用 JDK 21、Android SDK Platform 37.2 和 Build Tools 37.0.0。Android Studio 需要支持 Android Gradle Plugin 9.5。命令行构建使用仓库内带校验和的 Gradle Wrapper，无需全局安装 Gradle。

在 SDK Manager 中安装上述组件，配置 `JAVA_HOME` 和 `ANDROID_HOME`，或在未纳入版本控制的 `local.properties` 中指定 `sdk.dir`。在仓库根目录运行以下命令，Windows 下将 `./gradlew` 替换为 `gradlew.bat`。

```sh
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
./gradlew :app:installDebug
adb shell am start -W -n com.example.hp.findyou/.MainActivity
```

第一条命令不需要设备。首次运行需联网获取 Gradle、Google Maven 和 Maven Central 依赖，包括 Robolectric 的 Android 运行库。后两条命令需要已授权的测试机或模拟器。

- 调试 APK 在 `app/build/outputs/apk/debug/app-debug.apk`，测试和 Lint 报告在 `app/build/reports/`。
- `./gradlew :app:assembleRelease` 启用 R8 和资源压缩，默认生成未签名 APK。发布签名由维护者在仓库外管理。保留原包名 `com.example.hp.findyou`，版本号升至 2。覆盖旧安装需要使用原签名证书。
- GitHub Actions 在推送和拉取请求时执行单元测试、Lint 与调试构建，不发布应用。

## 代码导航

项目保持单 Activity、单应用模块。构建脚本使用 Kotlin DSL 和版本目录，AGP 内置 Kotlin 支持，界面使用 Jetpack Compose 和 Material 3。入口在 `app/src/main/kotlin/com/example/hp/findyou/`。

| 位置 | 责任 |
| --- | --- |
| `MainActivity.kt` | 组装依赖、注册权限回调、处理系统应用跳转及生命周期 |
| `HomeState.kt`、`HomeViewModel.kt` | 以只读 StateFlow 提供界面状态，管理联系人、短信预览、定位和响铃的取消及超时 |
| `ui/` | 通过生命周期感知的状态收集渲染首页、对话框和日夜主题，用户操作以 HomeAction 上送 |
| `data/` | 校验和规范化号码，通过 ContactRepository 持久化并区分未设置与读取失败 |
| `device/` | 封装平台定位、铃声、振动及系统 Intent |
| `MessageComposer.kt` | 从资源生成短信正文，预览与交给系统的正文共用同一份文本 |

测试位于 `app/src/test/kotlin/`。参见[回归验证清单](docs/verification.md)了解权限、系统应用交接和真机检查方法。
