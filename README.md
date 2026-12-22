# 对焦包围（FocusBracket 汉化版）

基于 [White8818/FocusBracket](https://github.com/White8818/FocusBracket) 的汉化版本：在索尼 Alpha 相机上通过 [OpenMemories: Framework](https://github.com/ma1co/OpenMemories-Framework) 实现**对焦包围**（焦点堆叠）拍摄的概念验证应用。应用名称已改为「对焦包围」，界面提示全部中文化。

<p align="center"><img src="http://i.imgur.com/oZj9V3M.gif"/></p>

## 安装 ##

用索尼 PMCA 助手（[Sony-PMCA-RE](https://github.com/ma1co/Sony-PMCA-RE)）安装打包好的 APK，或通过 [sony-pmca.appspot.com](https://sony-pmca.appspot.com/apps) 安装。

## 使用 ##

* 把相机切到**手动模式（M）**，调好曝光和构图。
* 启动「对焦包围」，按屏幕提示操作：
  1. 将焦点调至最近处，按确认键（屏幕上的 ↵ 图标）确认；
  2. 将焦点调至最远处，按确认键确认；
  3. 转动拨轮旋转屏幕上的张数转盘选择拍摄张数（当前项停在正上方指针处并高亮，中央大字显示张数），按确认键确认；
  4. 5 秒倒计时结束后自动逐点移动焦点并拍摄，屏幕会显示当前剩余张数；
  5. 拍完显示「完成！」，按确认键可重新开始；拍摄过程中按确认键可中止。
* 按删除（垃圾桶）/ MENU 键退出应用。

仅在 A5100 + 套机镜头上测试过。

## 汉化对照 ##

| 位置 | 原文 | 译文 |
| --- | --- | --- |
| 应用名 / 标题（`strings.xml`） | FocusBracket | 对焦包围 |
| 最近对焦提示 | Set minimum focus distance, ⏎ to confirm | 将焦点调至最近处，按 ⏎ 确认 |
| 最远对焦提示 | Set maximum focus distance, ⏎ to confirm | 将焦点调至最远处，按 ⏎ 确认 |
| 张数选择提示 | Use dial to select number of pictures, ⏎ to confirm | 转动拨轮旋转转盘选择拍摄张数，按 ⏎ 确认 |
| 倒计时 | Starting in %d... | %d 秒后开始... |
| 对焦中 | Focusing... | 正在对焦... |
| 剩余张数 | %d remaining | 剩余 %d 张 |
| 拍摄完成 | ⏎ Done! | ⏎ 完成！ |
| 完成后提示 | Press ⏎ to start over... | 按 ⏎ 重新开始... |
| 错误提示 | ERROR: Focus drive not supported | 错误：相机不支持对焦驱动 |

（表格中的 ⏎ 对应原代码里的 `\uE04C` 按键图标字形，`\uE013` 等图标字形原样保留。）

## 构建 ##

原工程使用 Gradle 2.10 + Android Gradle 插件 2.1.2 + jcenter（已停服），无法在现代 JDK 上直接构建；已更新为 Gradle 7.3.3 + AGP 7.2.2，`compileSdkVersion 28` / `buildToolsVersion 30.0.3`，源码按 UTF-8 编译以支持中文文案。

```bash
export JAVA_HOME=<JDK 17 路径>
./gradlew assembleDebug
# 产物：app/build/outputs/apk/debug/FocusBracket-debug-1.5.apk
```

改动文件：

* `app/src/main/res/values/strings.xml`：应用名与标题改为「对焦包围」
* `app/src/main/java/com/obsidium/focusbracket/FocusActivity.java`：全部界面提示汉化、注释翻译
* `build.gradle`、`app/build.gradle`、`gradle/wrapper/*`：构建工具链升级
* `app/src/main/java/com/obsidium/focusbracket/CountDialView.java`：新增张数「转盘」视图（圆周排布候选张数、指针高亮当前项、切换时平滑旋转）
* `app/src/main/res/layout/activity_focus.xml`：加入转盘视图
* `app/src/main/res/drawable-*/icon.png`：与手机端「对焦合成」同款图标（5 个密度）
* `README.md`：本说明