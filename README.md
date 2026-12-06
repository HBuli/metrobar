# MetroBar

Metro / Windows Phone 风格的状态栏、通知中心与锁屏，一个 APK 同时是普通应用和 LSPosed 模块。

## 组成

| 模块 | 说明 |
|---|---|
| 状态栏 overlay | 顶部一条，替代系统状态栏；WiFi / 信号 / 电量 / 时间，电量低于 30% 变橙、低于 5% 变红、充电变绿并显示闪电 |
| 通知中心 | 从状态栏下拉跟手展开，含快捷磁贴（Wi-Fi / 蓝牙 / 深色模式 / 振动）、亮度与音量滑块、媒体卡片、通知列表（应用名 + 图标 + 标题 + 时间 + 正文两行 + 动作按钮） |
| 锁屏 | 电源键灭屏 2 秒后覆盖全屏，显示状态栏、媒体信息、大时间 / 星期 / 日期、下次闹钟；上滑解锁 |
| LSPosed hook | ① `com.android.systemui`：把系统状态栏 `alpha=0` 隐藏 ② `com.tuzkituan.metrov`：拦住它每次启动把 `use_system_status_bar` 写回 `true` |

## 自适应

三个绘制层（`StatusBarView` / `PanelView` / `LockView`）都用 **1280×2772 设计坐标**书写，`onDraw` 开头按

```java
float s = Math.min(getWidth() / 1280f, getHeight() / 2772f);
c.save(); c.scale(s, s);
```

整体缩放，触摸事件再 `/ s` 换回设计坐标。状态栏高度取系统 `status_bar_height`，因此任何分辨率都能保持相同比例。

## 构建

```bash
# 依赖：Android SDK build-tools 35、android.jar（API 36）、JDK
export BT=$HOME/android-sdk/build-tools/35.0.0
export AJ=$HOME/android-sdk/platforms/android-36/android.jar
./build.sh
```

产物 `MetroBar.apk`，已签名（`module/build/metrovfix.jks`，口令 `metrov123`）。

## 安装

1. 安装 APK
2. LSPosed 里启用 MetroBar，作用域勾选 `com.android.systemui` 和 `com.tuzkituan.metrov`
3. 授权悬浮窗（`设置 → 应用 → MetroBar → 显示在其他应用上层`）
4. 授权通知使用权（`设置 → 通知 → 通知使用权 → MetroBar`）
5. 授权无障碍（`设置 → 无障碍 → MetroBar`），用于全屏检测
6. 重启手机

## 已知限制

- 全屏检测依赖「横屏 + 应用窗口铺满」，因为系统状态栏被隐藏后 insets 不再可靠
- 右滑删除通知只能删除普通通知；前台服务通知由系统保护，只做本地隐藏
- `pm install -r` 会重置无障碍授权，`BootReceiver` 会用 `su` 自动补回
