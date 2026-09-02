# 校园地图资源

`campus-map.json` 是本地矢量资源。道路、步行路径和校园边界来自 OpenStreetMap；建筑平面轮廓来自 Overture Maps 的开放建筑数据。应用运行时只读取这个本地资源，不依赖在线地图服务或其他地图应用。

`places.json` 是与网页协作地图同步的校内地点目录，包含建筑、学院、34 个已核验的 A/B/C 区独立宿舍楼、餐厅、场馆、出入口和常用别称。Android 导航从该目录解析目的地；目录缺失时才回退到 `CampusRouteGraph` 中的最小内置映射。

来源范围：`118.660,24.862,118.678,24.878`

重新生成道路底图：

```powershell
powershell -ExecutionPolicy Bypass -File scripts/Convert-OsmCampusMap.ps1 `
  -InputPath C:\path\to\map.osm `
  -OutputPath android/feature/timetable/src/main/assets/campus/campus-map.json
```

补入建筑轮廓：

```powershell
uvx --from overturemaps overturemaps download `
  --bbox=118.660,24.862,118.678,24.878 `
  --type=building -f geojson -o C:\temp\qnu-overture-buildings.geojson

node scripts/Merge-OvertureCampusBuildings.mjs `
  android/feature/timetable/src/main/assets/campus/campus-map.json `
  C:\temp\qnu-overture-buildings.geojson `
  android/feature/timetable/src/main/assets/campus/campus-map.json `
  web/campus-map/data/places.json
```

完成后将该文件同步到 `web/campus-map/data/campus-map.json`。数据包保留 OpenStreetMap 与 Overture Maps Foundation 的署名。

同步地点目录：

```powershell
Copy-Item web/campus-map/data/places.json android/feature/timetable/src/main/assets/campus/places.json
```
