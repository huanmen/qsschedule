/* Browser-only adapter. Map edits use a separate key from other local tools. */
window.CampusNative={
  readEdits:()=>localStorage.getItem('qnu-replica-map-edits'),
  writeEdits:value=>{try{localStorage.setItem('qnu-replica-map-edits',value);return '';}catch{return '浏览器存储不足';}},
  requestKeyboard(){}, requestRedraw(){},
  requestLocation(){window.CampusApp?.status('网页演示不获取手机定位，请在地图上选择起点。');},
  openNavigation(){window.CampusApp?.status('外部地图导航由 Android App 提供；此处可使用校内步行路线。');},
  chooseLocation(value){const p=JSON.parse(value);window.CampusApp?.status('已选择：'+p.name);},
  exportEdits(value){const u=URL.createObjectURL(new Blob([value],{type:'application/json'})),a=document.createElement('a');a.href=u;a.download='校园地点编辑.json';a.click();setTimeout(()=>URL.revokeObjectURL(u),1000);},
  importEdits(){window.CampusApp?.status('此预览支持在地图内编辑地点；外部地点文件导入请在手机 App 中操作。');}
};
