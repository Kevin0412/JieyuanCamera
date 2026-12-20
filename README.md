# 界园相机 · Jieyuan Camera

| 输入 | 界园滤镜 |
|:--:|:--:|
| ![中国园林原图](samples/input/china.jpg) | ![处理后](samples/output/china.jpg) |

图片来自 danielbuechele，已缩放和调色，详见 [CC BY 2.0 署名](samples/China-license.txt)。

一款受《明日方舟》「岁的界园志异」启发的 Android 同人相机。取景时就能看到界园滤镜，也可以导入照片慢慢调色。图像处理和人像定位均在本机完成。

**[下载 Android 安装包](https://github.com/Kevin0412/JieyuanCamera/releases/latest)**　·　[查看样片](samples/output)　·　[编译与验证](#编译与验证)　·　[素材与许可](NOTICE.md)

| 实时取景 | 多人特效 | 贴纸库 | 保存回执 |
|:--:|:--:|:--:|:--:|
| ![取景](docs/preview.png) | ![人像](docs/portrait.png) | ![贴纸](docs/stickers.png) | ![投钱](docs/coins.png) |

截图来自 Android 模拟器，双人场景用 NASA 公开样片拼接验证。项目与游戏官方无隶属关系。

## 开始使用

需要 Android 10 或更高版本和 OpenGL ES 3.0。到 Releases 下载文件名以 .apk 结尾的安装包。公开版包名为 `cn.jieyuan.camera.release`，可与早期本地测试版并存，设置和预设独立保存。

- **取景**　轻触对焦测光，上下滑动调整曝光，双指变焦。可选择系统开放的镜头。若倍率变化但构图不变，可在设置里启用兼容变焦。前置镜像开关决定照片和视频的导出方向。
- **调色**　调整强度、品红、青绿、曝光、暗角和颗粒。按住顶部半圆对比原图。品红与青绿色的映射结合了周边亮度和画面位置，手机和桌面程序共用 [GLSL](shader/garden.glsl)。
- **拍摄**　支持照片、录像、音量键快门和倒计时。照片优先使用设备支持的 RAW_SENSOR 流，条件不满足时使用 YUV。预览和录像使用相机视频流。不同手机的白平衡与曝光会影响成片。
- **人像**　点「特效」开始本机定位，最多分别设置四个人。点缩略图叠加，再点取消，长按调整。生命条、技力条、弹药和元素损伤环共用大小和上下位置，头顶图标另成一组。不透明度可分别调节。弹药替换技力条，可以搭配停止提示。就绪时技力固定为满，充能显示已攒次数和下一次进度，停止搭配技力条时显示橙色剩余时间。循环速度仅用于取景演示。点「全部清除」停止检测。冷启动时人像特效关闭。
- **贴纸与相框**　607 个贴纸条目，支持搜索、收藏、导入透明图和保存组合。单指移动，双指旋转缩放。相册修图支持 35 步撤销和重做，保存时创建副本。
- **主题**　长按快门换钱面，设置中可更换操作区背景，关闭主题或保存时的投钱回执。回执使用三枚钱面和钱文，可轻触跳过。

## 照片与隐私

应用不声明联网权限，无需登录。相机权限用于取景，麦克风权限用于录音，拒绝麦克风后仍可无声录制。导入使用系统文件选择器。照片写入 `Pictures/Jieyuan`，视频写入 `Movies/Jieyuan`。人脸与姿态坐标不写入预设。自定义贴纸、背景和组合仅保存在应用私有目录。

相册预览使用缩小图，保存时重新解码，长边上限 6000 像素、总计上限 2400 万像素。多摄、RAW 和帧率依赖厂商开放的 Camera2 能力。快速移动、遮挡或人物交叉时，跟踪可能短暂丢失或交换位置。

## 编译与验证

### Android

Linux、JDK 17、Android SDK Platform 35、Build Tools 34.0.0、zip、unzip。仓库包含离线构建需要的两个 AAR、模型、字体与主题资源。

```sh
export ANDROID_HOME="$HOME/android-sdk"
./build.sh
bash lab/check-battle.sh
python3 lab/check-art.py
python3 lab/check-layout.py
```

布局检查依赖 NumPy 和 Pillow。脚本输出 `dist/Jieyuan.apk`。默认使用本地调试证书，自行编译时签名不同，不能直接覆盖本仓库发布包。独立签名可设置 `JIEYUAN_KEYSTORE` 和 `JIEYUAN_PASSWORD_FILE`，两者均为本地文件路径。请勿提交密钥或密码。也可以用 Android Studio 打开项目，选用 Gradle 8.9 和 AGP 8.7.3。

### 桌面滤镜

需要 C++17、OpenCV 4、EGL、OpenGL ES 3、pkg-config 和 Mesa。在仓库根目录运行。

```sh
bash lab/build.sh
lab/run garden samples/input/china.jpg build-example.jpg 1 1
```

最后两个数分别控制滤镜强度和颗粒倍率。九组公开输入和输出在 [samples](samples/) 中。训练脚本与完整配对评测需要自行准备数据，仓库不包含私人原片、参考成片或设备日志。

## 贡献和授权

反馈问题时请提供版本、手机型号、Android 版本和复现步骤，附图前请遮盖私人内容。原创代码按 [MIT](LICENSE) 开源。游戏相关素材、表情、字体、模型及样片分别适用其权利人的条款，见[来源与许可](NOTICE.md)。
