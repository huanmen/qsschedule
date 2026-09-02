# 泉师地图协作网页

这是基于本地矢量数据的泉州师范学院东海校区地图。网页直接在 Canvas 中绘制建筑平面轮廓、道路、步行路径和地点标识，不请求在线地图瓦片，也不依赖其他地图软件。道路/路径来自 OpenStreetMap，建筑轮廓来自 Overture Maps 的开放建筑数据；地图与所有通过网页新增的地点统一使用 WGS84 坐标。

网页用户可以搜索正式名称或别称、查看地点、定位当前位置、规划校内步行路线，并提交新的地点和别称。提交内容默认进入待确认状态；管理员审核后才会进入正式地点包。

## 本地运行

```powershell
$env:MAP_ADMIN_TOKEN = "本地开发用令牌"
node server.mjs
```

打开 `http://127.0.0.1:19120/`。服务没有第三方依赖，`data/places.json` 是协作地点数据，`data/campus-map.json` 是校园矢量地图。

## 部署与导出

生产环境由 Nginx 提供静态页面，并将 `/qztc/ditu/api/` 转发到 Node 服务。管理员令牌只放在服务器环境变量中，不进入仓库。网页侧的“下载 Android 地点包”会导出已发布地点；“导出协作备份”需要管理员令牌，会包含待审核内容和别称建议。

导出包是独立 JSON，包含 `formatVersion`、`coordinateSystem`、`bounds` 和 `places` 字段，后续可由 Android 端导入或合并到内置地点目录。`scripts/Migrate-QnuGcjCoordinates.mjs` 仅用于把早期错误写入的官方 GCJ-02 目录迁移到 WGS84；新提交的社区地点不应执行这项迁移。
