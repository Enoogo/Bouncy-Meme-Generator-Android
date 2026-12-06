<p align="center">
  <img src="docs/banner.png" alt="Q弹表情包 · Bouncy Meme Generator for Android" width="100%">
</p>

<p align="center">
  <img alt="Android 7.0+" src="https://img.shields.io/badge/Android-7.0%2B-3DDC84?logo=android&logoColor=white">
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?logo=kotlin&logoColor=white">
  <img alt="Compose" src="https://img.shields.io/badge/Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white">
  <img alt="version" src="https://img.shields.io/badge/version-1.1.0-6E4BB5">
  <img alt="license" src="https://img.shields.io/badge/license-GPL--3.0-4B8BBE">
</p>

<p align="center">
  把任意一张图变成「Q 弹」的循环回弹 GIF —— 选图、调参、压缩、保存、分享，全部在手机上完成，不联网、不上传。
</p>

---

这是 [Enoogo/Bouncy-Meme-Generator](https://github.com/Enoogo/Bouncy-Meme-Generator)（Python + Tkinter 桌面程序）
的 **Android 重写版**。原版依赖桌面窗口与 Pillow，无法直接打包成 Android 应用，因此这里用
**Kotlin + Jetpack Compose** 重新实现：动画算法、11 项参数定义、参数码格式全部沿用原版，
GIF 编码器（GIF89a / 中位切分调色板 / LZW）也是新写的纯 JVM 实现，不依赖任何原生库。

| 桌面版已有的，这里都有 | 手机端额外做到的 |
| --- | --- |
| 同一张图、同一组参数，逐帧一致的动画 | 从 Aves / 相册 / 文件夹直接选图 |
| `_Q_xxx` 参数码双向互通 | 导出压缩：4 个预设 + 目标体积自动试压 |
| 多图批量编辑，每张图记忆自己的参数 | 保存到任意文件夹、一键分享 |

## 目录

- [它长什么样](#它长什么样)
- [安装](#安装)
- [三分钟上手](#三分钟上手)
- [参数速查](#参数速查)
- [导出压缩](#导出压缩)
- [选图：为什么不是系统文件选择器](#选图为什么不是系统文件选择器)
- [实现细节](#实现细节)
- [与原版的一致性](#与原版的一致性)
- [从源码构建](#从源码构建)
- [项目结构](#项目结构)
- [测试与验证](#测试与验证)
- [常见问题](#常见问题)
- [版本记录](#版本记录)
- [许可证与致谢](#许可证与致谢)

## 它长什么样

<p align="center">
  <img src="docs/demo/loop.gif" alt="应用实际导出的 GIF" width="480">
</p>

<p align="center">
  <sub>↑ 这就是应用 <b>实际导出</b> 的 GIF 文件，不是录屏。源图 512×512，输出画布 1024×512（下压时宽度是舒张的 200%），默认参数，8 帧、480 ms 一轮、无限循环。</sub>
</p>

<p align="center">
  <img src="docs/screenshots/overview.png" alt="四个主要界面" width="100%">
</p>

四个界面从左到右：还没选图时的空状态、编辑与实时预览、选择图片来源、导出压缩。
界面使用 Material 3 组件，Android 12 及以上跟随壁纸动态取色，以下回落到原版紫色。

<details>
<summary>展开看全部 11 项参数的完整列表</summary>

<p align="center">
  <img src="docs/screenshots/params.png" alt="参数列表" width="300">
</p>

参数按「形变 / 节奏 / 缓冲」三组折叠，每组都能单独展开；每项都是「标签 + 单位胶囊 + 数值输入 + 滑块」，
点数值可以直接键入精确数字。

</details>

## 功能

| 能力 | 说明 |
| --- | --- |
| 从手机选图 | 先列出已安装的相册应用（Aves、系统相册、Google 相册…），点进去即可在应用内搜索、按相册筛选；也可走「浏览文件」进任意文件夹。均支持多选 |
| 格式覆盖 | PNG / JPEG / WebP / GIF / BMP / TIFF，动图取第一帧，自动处理 EXIF 旋转，超大图自动降采样 |
| 实时预览 | 图片始终底部居中，下压变宽变矮、上弹回到舒张尺寸，按真实帧序循环播放 |
| 11 项参数 + 4 个单位 | 形变 4 项、节奏 4 项、缓冲 3 项；四个尺寸参数可各自切换 `%` / `px` |
| 多图编辑 | 每张图一个标签，参数独立记忆，可随时切换、删除 |
| 导出压缩 | 4 个预设 + 手动调整（分辨率 / 颜色数 / 抽帧 / 裁边距），也可设定目标体积后自动逐档试压 |
| 保存到指定文件夹 | 系统「选择文件夹」授权任意目录（SAF，重启后仍有效）；未指定时存到 `下载/Q弹表情包` |
| 直接分享 | 生成后一键调起系统分享面板，把 GIF 原文件发给微信 / QQ / 相册等任意应用 |
| 参数码 | 与原版 **双向兼容** 的短码，文件名可带 `_Q_xxxx` 后缀，粘贴即可复刻设置 |
| 接收分享 | 在相册或聊天里对图片「分享到 → Q弹表情包」，直接载入并开始编辑 |

保存与分享互不影响：可以先分享再保存，也可以在保存成功的提示条里直接点「分享」。

## 安装

配好的安装包：**`Bouncy-Meme-Generator-Android-v1.1.0.apk`**（6.4 MB，已签名，minSdk 24）。

1. 把 APK 传到手机（微信文件传输助手 / 数据线 / 网盘均可）。
2. 点击安装，如提示则允许「安装未知来源应用」。
3. 打开后点「选择图片」开始。

> 该 APK 使用本机 debug 密钥签名，侧载安装没有问题；若要上架应用商店，请在
> `app/build.gradle.kts` 里换成自己的 `signingConfig` 后重新打包。

## 三分钟上手

**1. 选图** — 点预览区的「选择图片」、图片条的「添加」或底部的 `+`，弹出图片来源面板：

| 入口 | 适用场景 |
| --- | --- |
| 面板上方列出的应用（Aves、相册、Google 相册…） | 直接跳进该应用，用它自己的搜索、按相册筛选、按日期浏览 |
| 在其他应用中选择 | 由系统列出全部可处理图片的应用 |
| 浏览文件 | 系统文件选择器，可进任意文件夹、SD 卡、网盘 |

<p align="center">
  <img src="docs/screenshots/picker.png" alt="选择图片来源" width="330">
</p>

**2. 调参** — 点数值胶囊可以直接输入精确数字，滑块用于快速试探；切到 `px` 时该参数按像素解释。
左侧预览会立刻按新参数循环播放。

**3. 压缩** — 见下一节。默认「原画质」与原版输出字节一致。

**4. 保存** — 点「保存 GIF」，确认文件名与目录（需要时点「更改文件夹…」选一个目录），
保存成功后提示条会显示完整路径与文件大小，可直接点「分享」。

**5. 分享** — 点「分享」会现场生成并调起系统分享面板，压缩设置同样生效。

## 参数速查

| 参数 | 默认值 | 范围 | 含义 |
| --- | --- | --- | --- |
| 舒张结束的高度 | 100% | 1–4096% 或 1–4096 px | 回弹到位时的图像高度 |
| 舒张结束的宽度 | 100% | 1–4096% 或 1–4096 px | 回弹到位时的图像宽度（% 相对原图宽） |
| 压缩结束的高度 | 49% | 1–100% 或 px | 压到底时的高度（% 相对舒张高度） |
| 压缩结束的宽度 | 200% | 1–800% 或 px | 压到底时的宽度（% 相对舒张宽度） |
| 下压时长 | 60 ms | 20–10000 ms | 从舒张到压缩的时间 |
| 上弹时长 | 90 ms | 20–10000 ms | 从压缩回到舒张的时间 |
| 顶部停顿 | 160 ms | 0 或 20–10000 ms | 舒张结束后停留多久 |
| 底部停顿 | 170 ms | 0 或 20–10000 ms | 压缩结束后停留多久 |
| 起步加速距离 | 10% | 0–100% | 每段动作用于加速的行程比例 |
| 到位减速距离 | 14% | 0–100% | 每段动作用于减速的行程比例 |
| 每段最多过渡帧 | 3 帧 | 1–120 | 下压 / 上弹各自最多生成多少过渡帧 |

所有时长以 10 ms 为步长，停顿填 0 即跳过。默认参数下一轮 480 ms、8 帧。

## 导出压缩

GIF 的体积几乎完全由「像素数 × 帧数 × 颜色熵」决定，所以压缩就是在这三项上做减法。
每个开关都对应编码器里一处真实的改动，不是事后重新采样：

| 手段 | 做了什么 | 影响 |
| --- | --- | --- |
| 分辨率缩放 | 画布与每帧的绘制矩形按比例缩小，源图只预缩放一次 | 面积按平方下降，最有效 |
| 颜色数量 | 中位切分只取 16 / 32 / 64 / 128 / 256 色，全局色表随之变小 | LZW 最小码长从 8 位降到 4–7 位，接近纯收益 |
| 抽帧 | 每 N 帧保留 1 帧，被跳过帧的延时加给保留帧 | 帧数下降，**总时长与节奏不变** |
| 裁掉透明边距 | 每帧只写有内容的矩形（局部帧 + `disposal=2`） | 去掉四周空白，通常再省 10–20% |
| 合并相同姿态 | 相邻帧若尺寸相同就合成一帧并累加延时 | 消除圆整 / 抽帧产生的重复帧 |
| 目标体积 | 从当前画质逐档下探，第一次达标即停 | 最多 7 次真实编码，不做体积估算 |

在应用里它是这样调的：4 个预设一行点选，需要精细控制时展开「高级选项」。

<p align="center">
  <img src="docs/screenshots/compress.png" alt="导出压缩面板" width="330">
</p>

### 实测

同一张图（就是上面那个 GIF）、同一套默认动画参数，只改压缩选项：

<p align="center">
  <img src="docs/demo/sizes.png" alt="不同压缩设置的文件大小" width="100%">
</p>

| 设置 | 体积 | 相对原始 |
| --- | --- | --- |
| 原画质（默认，与桌面版同款） | 76.8 KB | 100% |
| 裁掉透明边距 | 69.5 KB | 90% |
| 16 色 | 45.8 KB | 60% |
| 抽帧 1/2 | 39.2 KB | 51% |
| 缩放 50% | 28.3 KB | 37% |
| 预设「均衡」（85% · 128 色 · 裁边距 · 合并） | 50.9 KB | 66% |
| 预设「更小」（70% · 64 色 · 1/2 帧 · 裁边距 · 合并） | 17.0 KB | 22% |
| 预设「最小」（50% · 32 色 · 1/3 帧 · 裁边距 · 合并） | 7.1 KB | 9% |

<p align="center">
  <img src="docs/demo/smaller.gif" alt="预设更小" width="360">
  <br>
  <sub>预设「更小」：17.0 KB，22%。发微信表情、评论配图基本够用。</sub>
</p>

<p align="center">
  <img src="docs/demo/tiny.gif" alt="预设最小" width="300">
  <br>
  <sub>预设「最小」：7.1 KB，9%。边缘开始有锯齿，但动起来仍然流畅。</sub>
</p>

### 为什么不做像素级帧间差分

GIF 的透明索引含义是「**不绘制**」，不是「擦除」。如果照搬视频编码的思路——只写变化的像素、
其余标记为透明——那么「从有变无」的像素（挤压时上边缘下移留下的那一行）就永远无法变回透明，
画面会拖影。要擦掉内容只能用上一帧的 `disposal=2`，而它清除的范围正是那一帧的矩形，于是矩形
必须覆盖「将被擦掉的像素」，也就必须覆盖整个物体。

所以在透明背景的 GIF 上，可行的最优解是「每帧只存物体所在的矩形」，而不是逐像素差分。这项在
界面上叫 **裁掉透明边距**，是当前写法能达到的上限，没有写成夸大效果的「帧间优化」。

压缩设置是全局的，不参与参数码（`_Q_xxx` 仍然只描述那 11 项动画参数），所以压缩过的文件依然
能和桌面版靠参数码互通。

## 选图：为什么不是系统文件选择器

系统文件选择器（SAF，`ACTION_OPEN_DOCUMENT`）只列出实现了 **DocumentsProvider** 的「文件来源」，
而 Aves 这类相册是在 manifest 里声明 `ACTION_GET_CONTENT` / `ACTION_PICK`，属于「自己带选择界面的
应用」，因此在 SAF 的侧栏里永远找不到它。

所以选图主通道是 `ACTION_GET_CONTENT`：系统会把所有能交出图片的应用列出来，选中 Aves 后直接进入
Aves 自己的界面。为了省去每次过一遍系统的「打开方式」弹窗，面板里还会直接把已安装的相册应用
列出来（`ImagePicker` 通过 `queryIntentActivities` 查询，manifest 中声明了对应的 `<queries>`）。
需要按文件夹或网盘找图时，仍保留 SAF 的「浏览文件」。

## 实现细节

```
 ParamCode --> BounceSettings --+
                                +--> animationPlan --+
 CompressionSettings -----------+                    |
                                                     v
 Uri --> ImageLoader --> Bitmap --> Canvas 逐帧绘制 --> GifEncoder --> File --> Saver / Share
```

| 层 | 做了什么 |
| --- | --- |
| `ImageLoader` | `ImageDecoder`（API 28+）与 `BitmapFactory` 双路解码，互补失败重试；EXIF 方向、超大图降采样、空图检测 |
| `AnimationPlan` | 把 11 项参数换算成「每一帧的宽高 + 时长」，纯 Kotlin 无 Android 依赖，可直接单测 |
| `GifExporter` | 逐帧把 Bitmap 画到一块画布上，量化后立刻送进编码器，**内存里只保留一帧** |
| `GifEncoder` | 手写 GIF89a：中位切分调色板、动态色表尺寸、LZW、局部帧、`disposal=2`、NETSCAPE 循环块 |
| `AutoCompressor` | 从当前画质沿质量阶梯下探，每档真实编码后量体积，命中目标即停 |
| `Saver` | SAF 目录（`DocumentFile`）与 MediaStore 下载目录两条路径，重名自动加 `(2)` |

几个值得说明的实现选择：

- **调色板**：先用最多 384 px 的缩略图做中位切分取色，第 N 号索引留给透明色，逐帧最近邻映射，
  透明阈值 alpha < 128。颜色数下降时色表尺寸随之按 2 的幂收缩，LZW 最小码长从 8 位降到 4–7 位。
- **内存**：4K 图 + 高帧数很容易 OOM，所以单帧像素数与总像素数都有上限，超限会提示降低输出宽度，
  而不是让系统杀进程；导出结束后立即回收中间 Bitmap。
- **预览**：预览不是播放 GIF，而是直接用同一份 `AnimationPlan` 在 Compose Canvas 上画，
  所以「预览看到的」与「导出的」出自同一套几何数据。
- **文件名**：会剔除 `/ \ : * ? " < > |` 等字符，避免 SAF 与 MediaStore 写入失败。

## 与原版的一致性

- `AnimationPlan` 的取整刻意使用 Python 的「四舍六入五成双」（`Math.rint`），所以同一张图、
  同一组参数在两端的画布尺寸、每一帧尺寸与时长完全相同。
- 参数码（`_Q_xxx`）沿用原版的 varint + base36 格式，也支持 `0` 开头的短码；手机生成的码可以
  直接粘进桌面版，反之亦然。默认参数编码出来仍是原版的 `268p`。
- 调色板沿用原版思路（缩略图中位切分 + 透明索引 + 最近邻映射），所以颜色分布与桌面版接近。

## 从源码构建

需要 **JDK 17** 与 **Android SDK**（`compileSdk 35`、`build-tools 34.0.0`）。Gradle 由 Wrapper
提供（8.9），不需要单独安装。

```bash
# 命令行
cd Bouncy-Meme-Generator-Android
echo "sdk.dir=/path/to/Android/Sdk" > local.properties
./gradlew assembleRelease        # 产物 app/build/outputs/apk/release/app-release.apk
./gradlew testDebugUnitTest      # 41 个单元 / 渲染测试
```

Android Studio 直接 `Open` 本目录，等 Gradle Sync 完成，Run `app` 即可。

> `settings.gradle.kts` 里把腾讯云镜像放在了仓库列表最前，方便国内网络。若你在海外或构建时
> 卡在依赖下载，把它挪到最后一行（或删掉）即可回落到 `google()` / `mavenCentral()`。
>
> `local.properties` 是机器相关文件，已在 `.gitignore` 中忽略，由 Android Studio 或上面的命令生成。

## 项目结构

```
Bouncy-Meme-Generator-Android/
├── app/src/main/java/com/enoogo/bmg/
│   ├── MainActivity.kt            入口、选图/选文件夹通道、接收分享
│   ├── core/
│   │   ├── BounceSettings.kt      11 项参数模型、单位与范围、校验、像素换算
│   │   ├── AnimationPlan.kt       缓动曲线与帧计划（与桌面版逐帧一致）
│   │   ├── CompressionSettings.kt 压缩参数、预设、缩放/抽帧/合并与变化矩形
│   │   ├── AutoCompressor.kt      按目标体积逐档试压
│   │   ├── GifEncoder.kt          GIF89a 编码器（中位切分 + LZW + 局部帧）
│   │   ├── GifExporter.kt         逐帧渲染 + 流式编码，内存只保留一帧
│   │   └── ParamCode.kt           参数码编解码（与原版字节级兼容）
│   ├── data/
│   │   ├── ImageLoader.kt         解码、EXIF 方向、降采样、空图检测
│   │   ├── ImagePicker.kt         GET_CONTENT 选图契约 + 已装相册枚举
│   │   ├── Saver.kt               SAF 目录 / MediaStore 保存 / 重名加序号
│   │   └── AppPrefs.kt            默认参数、保存目录、压缩设置的记忆
│   └── ui/
│       ├── EditorScreen.kt        Compose 界面（Material You）
│       ├── EditorViewModel.kt     状态、生成任务、分享与保存流程
│       └── Theme.kt               动态取色与配色回退
├── app/src/test/                  41 个测试 + 基准向量 + 渲染截图
├── docs/                          README 用图（截图、演示 GIF、图表）
├── tools/                         生成基准向量、演示素材与 GIF 校验脚本
└── gradle/                        Gradle Wrapper
```

代码规模：主代码 15 个 Kotlin 文件约 3.8k 行，测试 8 个文件约 900 行。

## 测试与验证

```bash
./gradlew testDebugUnitTest
```

| 测试 | 覆盖内容 |
| --- | --- |
| `ReferenceVectorTest` | 用桌面版 Python 代码生成 160 组参数码与 240 组帧计划作为基准向量（`src/test/resources/vectors.txt`），校验编解码与逐帧几何 |
| `GifExportTest` | Robolectric + 真实 Skia 跑完整导出管线，产出真实 GIF |
| `GifCompressionTest` | 同一动画 6 种压缩设置真实编码，确认每一项都真的变小，并跑一次目标体积搜索 |
| `CompressionTest` | 缩放 / 抽帧 / 合并的尺寸与时长、变化矩形、色表大小、档位排序 |
| `ScreenRenderTest` | 启动真实 Activity、载入图片、把界面渲染成 PNG，回归布局 |
| `DeliveryTest` | FileProvider 分享通道、MediaStore 保存、重名规则 |
| `PickImagesContractTest` | 选图 intent（GET_CONTENT / 多选 / chooser 包装）、多选解析、相册列表过滤 |
| `DemoGifTest` | 渲染 README 里的演示 GIF（保证文档里的数字与图像可复现） |

GIF 的正确性用**独立解码器**交叉验证，不只看「文件能生成」：

```bash
python3 tools/check_gif.py app/build/tmp/demo/original.gif \
                          app/build/tmp/demo/optimize.gif
# IDENTICAL: every frame matches exactly
```

`tools/` 下的脚本都可直接运行：

| 脚本 | 用途 |
| --- | --- |
| `gen_vectors.py` | 调用桌面版 Python 代码生成基准向量（需要 Pillow 与原版仓库） |
| `make_demo_face.py` | 生成演示用的矢量贴图（无第三方素材） |
| `make_readme_art.py` | 生成横幅、演示 GIF 与体积对比图 |
| `frame_shots.py` / `compose_shots.py` | 把测试渲染的截图做成圆角图与总览条 |
| `check_gif.py` | 逐帧解码比对两个 GIF，输出像素级差异 |

## 常见问题

<details>
<summary><b>列表里没有我的相册应用？</b></summary>

面板只列出向系统注册了 `ACTION_GET_CONTENT` / `image/*` 的应用。个别定制 ROM 的相册没有注册，
这时用第二项「在其他应用中选择」，效果相同，只是多一次系统弹窗。
</details>

<details>
<summary><b>保存到自选文件夹后，重启还在吗？</b></summary>

在。通过 SAF 取得的目录权限会被持久化（`takePersistableUriPermission`），下次打开仍是同一个目录。
若该目录被删除或 SD 卡拔出，会自动回落到 `下载/Q弹表情包` 并提示。
</details>

<details>
<summary><b>为什么输出只有 GIF，没有 WebP / APNG？</b></summary>

目标场景是表情包，GIF 的兼容性最好（微信、QQ、各大输入法都能直接识别）。WebP 动图虽然更小，
但在部分聊天软件里会被当成静态图。
</details>

<details>
<summary><b>颜色看起来有断层？</b></summary>

GIF 单帧最多 256 色，渐变较多的图必然出现色带。保持「原画质」（256 色）能减到最轻；
如果只是发评论用，16–64 色的体积收益更划算。
</details>

<details>
<summary><b>大图导出很慢或者提示尺寸过大？</b></summary>

导出是逐帧绘制 + 编码，4K 图会明显变慢，且单帧有像素上限保护。降低「舒张结束的宽度」或减少
「每段最多过渡帧」都能显著提速。
</details>

<details>
<summary><b>参数码怎么用？</b></summary>

右上角菜单 →「参数码…」。复制自己的一串码发给别人，对方粘进去即可得到同样的设置；
文件名里的 `_Q_xxxx` 后缀也是同一个码，改回 `.gif` 前的部分即可。
</details>

## 版本记录

| 版本 | 变更 |
| --- | --- |
| **1.1.0** | 新增导出压缩：4 个预设、分辨率 / 颜色数 / 抽帧 / 裁边距 / 合并姿态、目标体积自动试压 |
| 1.0.1 | 选图改为 `GET_CONTENT`，可直接跳进 Aves 等相册应用；新增来源面板与 `<queries>` 声明 |
| 1.0.0 | 首个版本：Android 重写、11 项参数、参数码、保存与分享 |

## 许可证与致谢

- 本项目是 [Enoogo/Bouncy-Meme-Generator](https://github.com/Enoogo/Bouncy-Meme-Generator)
  的衍生作品，遵循 **GNU GPL v3.0**（见 [`LICENSE`](LICENSE)），原作者版权声明保留。
- 动画算法、参数定义与参数码格式均来自上述项目。
- Android 端实现、Material You 界面与 GIF 编码器为本项目新增。
