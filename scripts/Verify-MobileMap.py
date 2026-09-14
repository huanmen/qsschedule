"""Local map geometry regression; uses public campus data and a disposable browser."""
import argparse
import json
from pathlib import Path
from playwright.sync_api import sync_playwright

parser = argparse.ArgumentParser()
parser.add_argument('--url', default='http://127.0.0.1:19124/mobile.html')
parser.add_argument('--inspect', action='store_true')
args = parser.parse_args()
output = Path(__file__).resolve().parents[1] / 'output' / 'map-regression'
output.mkdir(parents=True, exist_ok=True)
with sync_playwright() as p:
    browser = p.chromium.launch(headless=True)
    page = browser.new_page(viewport={'width': 393, 'height': 760}, device_scale_factor=1, is_mobile=True, has_touch=True)
    errors = []
    page.on('pageerror', lambda error: errors.append(str(error)))
    page.goto(args.url, wait_until='networkidle')
    page.wait_for_function('window.CampusApp && window.__mapEditor')
    page.screenshot(path=str(output / 'initial.png'))
    initial = page.evaluate('''() => {
      const pin=document.querySelector('.map-pin'), rect=pin.getBoundingClientRect();
      return {pin:[rect.width,rect.height],color:getComputedStyle(pin).backgroundColor,mapHeight:document.querySelector('#map').clientHeight};
    }''')
    page.evaluate("CampusApp.setDestination('俊秀图书馆'); __mapEditor.setRoutePoint('start','map-science');")
    page.wait_for_function('Boolean(__mapEditor.route)')
    page.locator('#fit-route').click()
    measurements=[]
    for bearing in [0, 90, 180, 270, 37]:
        page.evaluate('(b) => {campusMap.setBearing(b);campusMap.panBy([30,-20],{animate:false});}', bearing)
        page.wait_for_timeout(100)
        measurements.append(page.evaluate('''() => {
          const route=CampusApp.inspect().route, map=campusMap, r=map.getContainer().getBoundingClientRect();
          const expected=(route.displayPoints||route.points).map(p=>map.latLngToContainerPoint(p));
          function distance(p,a,b){const dx=b.x-a.x,dy=b.y-a.y,l=dx*dx+dy*dy;
            const t=l?Math.max(0,Math.min(1,((p.x-a.x)*dx+(p.y-a.y)*dy)/l)):0;
            return Math.hypot(p.x-a.x-t*dx,p.y-a.y-t*dy);}
          const line=document.querySelector('path[stroke="#1682ea"]'), matrix=line.getScreenCTM(), len=line.getTotalLength();
          let max=0;
          for(let i=0;i<=60;i++){const p=line.getPointAtLength(len*i/60).matrixTransform(matrix);p.x-=r.x;p.y-=r.y;
            max=Math.max(max,Math.min(...expected.slice(1).map((b,j)=>distance(p,expected[j],b))));}
          return {bearing:map.getBearing(),error:max,length:len};
        }'''))
    page.screenshot(path=str(output / 'rotated.png'))
    print(json.dumps({'initial':initial,'geometry':measurements,'errors':errors},ensure_ascii=True))
    if not args.inspect:
        assert not errors, errors
        assert initial['pin']==[14,14] or initial['pin']==[18,18], initial
        assert initial['mapHeight']>=500, initial
        assert all(m['error'] < 2 for m in measurements), measurements
    browser.close()
