# 校园地图资源

`campus-map.json` 是由项目外部提供的 OpenStreetMap XML 数据生成的紧凑矢量资源。应用运行时只读取这个本地资源，不依赖在线地图服务或其他地图应用。

来源范围：`118.660,24.862,118.678,24.878`

重新生成：

```powershell
powershell -ExecutionPolicy Bypass -File scripts/Convert-OsmCampusMap.ps1 `
  -InputPath C:\path\to\map.osm `
  -OutputPath android/feature/timetable/src/main/assets/campus/campus-map.json
```

地图数据 © OpenStreetMap contributors，遵循 ODbL 1.0。应用内仍保留该署名。
