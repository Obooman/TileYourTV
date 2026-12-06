# TileYourTV 图标出图要求（给生图模型用）

目标：锤子科技 Smartisan OS 那种高清拟物图标。每个图标是**一件实物**，轮廓就是物件自己的轮廓，没有统一的圆角底板。

出好的 PNG 按下表文件名放进 `design/icons/`，`tileyourtv-launcher.html` 会自动用它替换我画的矢量版；没放的继续用矢量版，可以一张一张换。

## 一、交付规格

| 项目 | 要求 |
|---|---|
| 尺寸 | 1024 × 1024，PNG |
| 背景 | **透明**。模型出不了透明就用纯色底（建议 `#2B548C`，和桌面同色，抠图边缘不发白）生成后再抠 |
| 物件占比 | 居中，最长边约占画面 80%（约 820 px），四周留白均匀 |
| 视角 | 正面，略带俯视（约 10°）。全套保持一致 |
| 光源 | 正上方偏左的柔和主光；顶面和朝上的倒角有高光，底部有柔和暗部 |
| 阴影 | 物件正下方一小片柔和的接触阴影可以有；**不要**长投影、不要地面、不要倒影 |
| 文字 | 除表里注明的以外，不要出现任何文字、数字、水印 |
| 数量 | 画面里只有这一件物件，不要陪衬物 |

## 二、通用提示词

每个图标都用同一段风格词，只替换 `{SUBJECT}`。

**正向**

```
{SUBJECT}. Skeuomorphic app icon in the style of Smartisan OS (2014), a single physical object with its own silhouette, no background plate, no rounded-square frame. Hand-polished realistic materials: glazed ceramic, brushed aluminium, glossy injection-molded plastic, walnut wood, kraft paper, glass with soft reflections. Thick, chunky, slightly simplified forms with generous rounded bevels. Soft studio key light from top-left, gentle specular highlights on upper edges, subtle ambient occlusion in recesses. Clean, restrained, premium, product-render quality. Front view with a slight top-down tilt, centered, isolated on a flat solid #2B548C background, 1024x1024.
```

**反向**

```
flat design, line icon, vector outline, cartoon, cel shading, low poly, rounded-square app icon plate, frame, border, text, letters, watermark, logo, multiple objects, scene, table, floor, long shadow, reflection, photo background, noise, grain, blurry, overexposed, busy details, clutter
```

**保持全套一致的办法**

1. 先只出「设置」「时钟」「直播」三张，调到满意，记下模型、采样器、步数、CFG 和种子。
2. 后面所有图标沿用同一套参数；如果工具支持风格参考（IP-Adapter、style reference、`--sref` 之类），把这三张当参考图挂上。
3. 你之前给我的那几张锤子案例图也可以当风格参考，但只参考质感，别让它照抄里面的物件。

## 三、系统和功能图标

文件名就是下表第一列加 `.png`。

| 文件名 | 桌面名称 | `{SUBJECT}` 填什么 |
|---|---|---|
| `tv` | 直播 | A small retro walnut-wood television set, convex glowing blue glass screen, two metal knobs on the right, V-shaped antenna on top, four short feet |
| `hdmi` | HDMI 1 / 2 | An HDMI cable plug standing upright, matte black molded grip, polished metal connector tip with gold contacts visible, short cable curving away at the bottom. No text, no numbers |
| `av` | AV | Three RCA plugs standing side by side, yellow, white and red glossy grips, metal tips pointing up |
| `clapper` | 影视 | A film clapperboard, black slate with faint chalk grid lines, black-and-white striped clapper stick half open. No text |
| `music` | 音乐 | A white glazed ceramic rounded-square record player seen from above, a black vinyl record with a red label recessed into its top |
| `photos` | 相册 | Two instant-film photo prints stacked and slightly rotated, the top one showing a sunset landscape |
| `cast` | 投屏 | A compact white home projector seen from the front, large glass lens with blue reflections on the left, cooling vents on the right |
| `game` | 游戏 | A game controller, glossy dark grey plastic, D-pad, four colored buttons (yellow, red, green, blue), two analog sticks |
| `browser` | 浏览器 | A round compass, polished metal bezel, white dial, red and white needle, domed glass |
| `store` | 应用商店 | A kraft paper shopping bag with rope handles, a round red star sticker on the front |
| `files` | 文件 | A manila kraft file folder, slightly open, a few white paper sheets sticking out |
| `cal` | 日历 | A desk tear-off calendar block, red header band, two metal binder rings on top, **completely blank white page** (the date is drawn by the launcher) |
| `clock` | 时钟 | A white glazed ceramic rounded-square desk clock, recessed dark charcoal dial, two white hands at 10:10, one thin red second hand, no numerals |
| `weather` | 天气 | A puffy glossy white cloud partly covering a golden sun |
| `settings` | 设置 | A precision machined gear, brushed stainless steel, 14 teeth, center hub with small bolts |
| `all` | 全部应用 | A small wooden chest of three drawers, brass handles |
| `usb` | U 盘 | A USB flash drive lying diagonally, glossy blue body, metal connector |
| `wifi` | 网络 | A white home Wi-Fi router with two black antennas and three small green LEDs |
| `remote` | 遥控与配件 | A slim black TV remote control lying diagonally, round D-pad ring, a red power button |
| `clean` | 清理 | A straw broom with a wooden handle and a red binding, held diagonally |
| `sleep` | 睡眠定时 | A glossy golden crescent moon with three small four-point stars |
| `movie` | 电影 | A red-and-white striped popcorn bucket overflowing with popcorn |
| `radio` | 电台 | A vintage cream bakelite radio with a round speaker grille, a tuning dial window, two metal knobs and a carry handle |
| `sport` | 体育 | A basketball, pebbled orange leather with black seams |
| `news` | 新闻 | A folded newspaper, front page with a headline block and a small photo. Only the word NEWS as the masthead |
| `ktv` | K 歌 | A handheld stage microphone held diagonally, chrome mesh head, black handle |
| `kids` | 儿童 | Three wooden alphabet toy blocks stacked, a red letter A, a blue letter B, a green letter C |
| `fit` | 健身 | A dumbbell lying diagonally, knurled steel handle, black rubber-coated plates |
| `cam` | 视频通话 | A retro compact camera seen from the front, black leatherette body, chrome top plate, large glass lens |
| `home` | 智能家居 | A small toy-like house, white walls, red gable roof, one window glowing warm yellow, a wooden door |
| `badge` | （通用底座） | An empty round white glazed ceramic badge with a slightly recessed blank center. Nothing inside |

`badge` 是给没有专属图标的应用用的：启动器会把那个应用自己的图标压进中间。

## 四、第三方应用

品牌图标要求「把 logo 本身做成一件实物、保留品牌原色」。生图模型画不准 logo，会把字和图形画歪，所以这一类**不要用文生图直接出**，用下面的办法：

1. 找官方 logo 的平面图（品牌官网的 press / brand 页面）。
2. 用图生图或 ControlNet（canny / depth）以它为底，重绘强度 0.45–0.6，让模型只加厚度和材质，不改形状。
3. 提示词模板：

```
A physical 3D object version of this logo: {OBJECT}. Keep the exact shape and the exact brand colors. Thick, chunky, with rounded bevels, glossy enamel finish, soft top-left studio light. Skeuomorphic app icon in the style of Smartisan OS, no background plate, isolated on a flat solid #2B548C background.
```

| 文件名 | 应用 | `{OBJECT}` 填什么 |
|---|---|---|
| `youtube` | YouTube | a thick glossy red rounded-rectangle block with a white ceramic play triangle set into it |
| `netflix` | Netflix | the letter N folded from a thick red satin ribbon |
| `prime` | Prime Video | a blue glass plaque with the white wordmark and the smile arrow embossed |
| `spotify` | Spotify | a green bakelite disc with three black curved grooves |
| `kodi` | Kodi | four chunky blue glass diamond tiles arranged as the logo |
| `bili` | 小电视 | a pink toy television with two antennas and a simple white face |
| `plex` | Plex | a thick gold chevron mounted on a black disc |
| `vlc` | VLC | an orange traffic cone with two white stripes |
| `twitch` | Twitch | a chunky purple speech-bubble block with a white face and two purple bars |
| `jellyfin` | Jellyfin | a rounded triangular ring in a purple-to-blue gradient glass, a smaller solid triangle inside |

你电视上实际装的其他应用（云视听极光、银河奇异果、芒果 TV 等）照同一个办法做，文件名告诉我，我加进应用表。

## 五、交付前自检

1. 背景真透明（放到深色和浅色底上各看一眼，边缘没有白边或蓝边）。
2. 没有底板、外框、文字、水印。
3. 和 `settings.png`、`clock.png` 并排放：光的方向一致，物件大小相近，质感是一家的。
4. 缩到 128 px 还能一眼认出是什么。
5. 物件没有被画面边缘裁掉。
