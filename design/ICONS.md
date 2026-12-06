# TileTV 图标绘制需求

TileTV 首页的图标统一用位图（PNG）。每个图标在启动器里只解码一次、缓存一次，滚动和选中时直接贴图，没有任何实时矢量计算或阴影计算，在电视芯片上开销最低。

## 交付规格（所有图标一致）

| 项目 | 要求 |
|---|---|
| 格式 | PNG，RGBA，**透明背景** |
| 尺寸 | 1024 × 1024 母版（启动器构建时缩成 256 × 256 WebP） |
| 物件占比 | 物件居中。方形物件约占 820 px，圆形物件直径约 860 px，四周留白均匀 |
| 光源 | 统一：左上方柔和主光，顶面有细微高光 |
| 阴影 | **不要画投影**。统一投影由构建脚本按透明通道生成，保证每个图标的阴影一致 |
| 底板 | **不要底板、外框、圆角方块**，物件本身就是图标 |
| 文字 | 除非下表注明，图标上不要出现文字 |
| 视角 | 正面或略带俯视（约 10°），所有图标保持同一视角 |
| 命名 | 用下表「文件名」列，放进 `design/icons/`，效果图会自动换成你的 PNG |

### 通用风格提示词（每个图标都加在前面）

> Skeuomorphic app icon in the style of early-2010s realistic phone launcher icons. A single physical object, photorealistic materials (brushed metal, glossy plastic, paper, wood, glass), soft key light from the top-left, subtle specular highlights, crisp edges, centered, slight top-down view (about 10°), transparent background, no drop shadow, no background plate, no frame, no text unless specified. 1024×1024 PNG.

## 一、系统和功能图标（必须做）

| # | 文件名 | 首页名称 | 画什么 | 补充描述 |
|---|---|---|---|---|
| 1 | `settings.png` | 设置 | 精密金属齿轮 | 拉丝不锈钢，14 个齿，中心有轴和几颗螺丝 |
| 2 | `hdmi.png` | HDMI 1 / 2 / 3 | HDMI 插头 | 黑色磨砂外壳加金属接头，线缆朝右下弯出；不要写数字，编号由启动器叠加 |
| 3 | `av.png` | AV | 红白黄三根莲花插头 | 三根并排，金属头朝上 |
| 4 | `live-tv.png` | 直播 / 电视 | 复古木壳电视机 | 胡桃木外壳，蓝色发光弧面屏，右侧两个旋钮，顶上 V 形天线 |
| 5 | `player.png` | 本地播放器 / 影视 | 电影场记板 | 黑板面上有粉笔画的格线，顶部黑白斜条纹拍板半张开 |
| 6 | `music.png` | 音乐 | 黑胶唱机 | 白色机身，黑胶唱片，红色唱片标签，银色唱臂 |
| 7 | `photos.png` | 相册 | 两张叠放的拍立得照片 | 一张风景、一张夕阳，各自微微倾斜 |
| 8 | `cast.png` | 投屏 | 小型家用投影仪 | 白色机身，镜头在左侧，镜头里有蓝色反光 |
| 9 | `games.png` | 游戏 | 游戏手柄 | 深灰亮面塑料，十字键，四色按键，两个摇杆 |
| 10 | `browser.png` | 浏览器 | 指南针 | 金属外圈，白色表盘，红白指针 |
| 11 | `store.png` | 应用商店 | 牛皮纸购物袋 | 带绳提手，正面贴一枚红色星形圆贴纸 |
| 12 | `files.png` | 文件管理 | 牛皮纸文件夹 | 里面露出两三张白纸 |
| 13 | `calendar.png` | 日历 | 台历 | 顶部红色页眉加两个金属活页圈；**页面留空**，日期和星期由启动器实时绘制 |
| 14 | `clock.png` | 时钟 | 圆形挂钟 | 金属外圈，深色表盘，白色刻度；**不要画指针**，指针由启动器实时绘制 |
| 15 | `weather.png` | 天气 | 太阳和云 | 立体的白色云朵挡住半个金黄色太阳 |
| 16 | `kids.png` | 儿童 | 三块木头字母积木 | 红 A、蓝 B、绿 C 堆在一起（这里需要字母） |
| 17 | `karaoke.png` | K 歌 | 复古话筒 | 银色网罩，黑色手柄 |
| 18 | `all-apps.png` | 全部应用 | 小木抽屉柜 | 三层抽屉，铜把手 |
| 19 | `badge.png` | （通用底座） | 空的釉面圆角徽章 | 白色陶瓷质感圆角方块，**中间留空**。没有专属图标的应用，启动器把它自己的图标压进这个底座 |

## 二、常用第三方应用（按你电视上实际装的挑）

品牌应用不换成别的物件，而是把**品牌 logo 做成一个立体实物**，保留品牌原色，让人一眼认出。

提示词模板：

> A physical 3D object version of the {品牌} logo: {物件描述}. Keep the brand's exact colors and shape so it is instantly recognizable. Glossy enamel / glass material, soft top-left light.

| 文件名（包名） | 应用 | 物件建议 |
|---|---|---|
| `com.google.android.youtube.tv.png` | YouTube | 红色亮面圆角块，白色播放三角像是嵌进去的陶瓷 |
| `com.netflix.ninja.png` | Netflix | 红色丝带折成的 N，像一块织带 |
| `com.amazon.amazonvideo.livingroom.png` | Prime Video | 蓝色玻璃牌，银色笑脸箭头 |
| `com.disney.disneyplus.png` | Disney+ | 深蓝丝绒底上的银色金属字 |
| `com.spotify.tv.android.png` | Spotify | 绿色胶木圆盘，三道黑色凹槽声波 |
| `org.xbmc.kodi.png` | Kodi | 蓝色立体玻璃 logo |
| `com.ktcp.video.png` | 云视听极光 | 品牌 logo 做成亮面立体徽章 |
| `com.gitvdemo.video.png` | 银河奇异果 | 同上 |
| `com.hunantv.license.png` | 芒果 TV | 同上 |
| `com.xiaodianshi.tv.yst.png` | 云视听小电视（B 站） | 粉色小电视做成实物玩具 |

包名以你电视上的为准，可以用下面的命令列出电视上装了哪些应用：

```bash
adb shell pm list packages -3
```

## 自检清单（每张图交付前）

1. 背景是真透明，不是白底或棋盘格图案。
2. 没有投影、没有底板。
3. 光从左上来，跟其他图标放在一起不突兀。
4. 物件大小跟 `settings.png` 放在一起看差不多。
5. 缩到 128 px 还能认出是什么。
