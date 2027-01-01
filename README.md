# AI 语音切换 (Voice Assistant Switcher)

一款专为 **Xiaomi HyperOS / Android** 设计的**零 Root** 物理电源键 AI 语音助手一键切换工具。  
在 **Google Gemini**、**ChatGPT**、**超级小爱**、**Perplexity**、**Meta AI** 等所有支持 `VoiceInteractionService` 的语音助手之间毫秒级热切换——同时内置透明桥接服务，让 **超级小爱** 与 Gemini / ChatGPT 共用同一个物理电源键通道。

<p align="center">
  <img src="docs/icon-preview.png" width="420" alt="App Icon Preview" />
</p>

<p align="center">
  <img src="docs/ui-main.png" width="280" alt="Main UI (Google Blue)" />
  &nbsp;&nbsp;&nbsp;&nbsp;
  <img src="docs/ui-permissions.png" width="280" alt="Permission Details Dialog" />
</p>

## 核心特性

- **统一谷歌蓝极简界面**：三层视觉层级（当前高亮选中态 / 亮色启用态 / 浅灰停用态），不刺眼、一眼分辨当前长按电源键绑定项。
- **开关停用留灰 + 长按隐藏**：
  - 点击右侧胶囊开关仅切换 **启用 / 停用**（关闭后留在原位并置灰、自动移出控制中心磁贴循环，不会突然消失）；
  - **长按卡片** 弹出菜单选择「从主页隐藏此 AI」，随时可在右上角 **`⚙ 管理`** 中一键恢复。
- **超级小爱统一电源键桥接（零 Root）**：
  - 内置不可见透明的 `XiaoAiBridgeVoiceService`，自动将物理电源键事件（`power_button_long_press=5` + `long_press_power_key=launch_google_search`）秒级转发至超级小爱 `VoiceService`；
  - 超级小爱与 Gemini / ChatGPT 走完全相同的 AOSP 数字助理通道，无需反复修改小米私有键值、无需 Root。
- **零 Root 精准权限体检与逐项说明**：
  - 直接通过 `PackageManager` 与澎湃 OS `AppOpsManager.checkOpNoThrow(10020/10021)` 实时读取真实权限状态；
  - 顶部汇总本软件所需的 **2 项权限**（`WRITE_SECURE_SETTINGS`、`WRITE_SETTINGS`），每行标注助手精确计数（系统特权应用 `2/2`、普通第三方 AI `3/3`），点击即可查看逐项权限原因并直达小米权限开关页。
- **多种快捷切换入口**：
  - 应用主页点击卡片即刻热切 + 顶部「唤起对话」实测；
  - 控制中心 **`AI 语音切换`** 快捷磁贴（在已启用且未隐藏的助手间循环）；
  - 桌面图标长按快捷菜单（一键切 Gemini / ChatGPT / 超级小爱）。

## 安装与授权（一次性 ADB 命令）

1. 从 [Releases](../../releases) 下载最新 `ai-voice-switcher-v1.0.0.apk` 并安装到手机。
2. 通过 ADB 授予免 Root 切换所需的系统权限（**仅需执行一次**，之后完全零 Root 运行）：

```sh
adb shell pm grant com.antigravity.voiceswitcher android.permission.WRITE_SECURE_SETTINGS
adb shell appops set com.antigravity.voiceswitcher WRITE_SETTINGS allow
```

3. *(澎湃 OS 必看)* 若使用 ChatGPT、Perplexity、Meta AI 等非系统特权语音助手，需在小米权限管理中打开 **「后台弹出界面 (10021)」** 和 **「锁屏显示 (10020)」**。在本软件内点击对应助手的 `权限 x/3 ›` 即可一键直达该设置页。

## 本地编译

使用 Android SDK `build-tools`（`aapt2` / `d8` / `zipalign` / `apksigner`）与 JDK 17+ 即可零 Gradle 依赖秒级编译：

```sh
chmod +x build.sh
ANDROID_SDK_ROOT=/path/to/android-sdk ./build.sh
```

输出产物位于 `build/ai-voice-switcher-release.apk`。

## 目录结构

```text
app/src/main/
├── AndroidManifest.xml
├── java/com/antigravity/voiceswitcher/
│   ├── MainActivity.java                 # 统一谷歌蓝 UI、开关留灰、长按隐藏、权限详情弹窗
│   ├── AssistantManager.java             # 零 Root 助理扫描/热切换/AppOps 精准检测
│   ├── AssistantItem.java                # 语音助手元数据模型
│   ├── PermissionHealth.java             # 权限计数、缺失项与说明模型
│   ├── AssistantTileService.java         # 控制中心快捷磁贴
│   ├── QuickSwitchActivity.java          # 桌面图标长按快捷切换入口
│   ├── XiaoAiBridgeVoiceService.java     # 超级小爱统一电源键桥接服务
│   ├── XiaoAiBridgeSessionService.java   # 透明桥接会话转发
│   └── XiaoAiBridgeRecognitionService.java
└── res/
    ├── drawable-nodpi/ic_launcher_art.png # 极光渐变磨砂白标 108dp 自适应底图
    ├── mipmap-anydpi-v26/ic_launcher.xml
    ├── mipmap-*/ic_launcher.png           # 全密度桌面图标
    └── xml/                               # voice_interaction_service / shortcuts
```

## License

MIT
