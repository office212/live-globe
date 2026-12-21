const fs=require('fs'),vm=require('vm');
const ctx={window:{},self:{}};ctx.globalThis=ctx;vm.createContext(ctx);
vm.runInContext(fs.readFileSync('vendor/topojson-client.min.js','utf8'),ctx);
const topojson=ctx.topojson||ctx.window.topojson||ctx.self.topojson;
const topo=JSON.parse(fs.readFileSync('vendor/countries-110m.json','utf8'));
const obj=topo.objects.countries;
const borders=topojson.mesh(topo,obj,(a,b)=>a!==b);
const coast=topojson.mesh(topo,obj,(a,b)=>a===b);
// borders.bin: int32 lineCount, then per line: int32 n, n*(float32 lon, float32 lat); first block borders, then coast
function lines(ml){return ml.coordinates;}
const parts=[];
function pushLines(ls){const h=Buffer.alloc(4);h.writeInt32LE(ls.length);parts.push(h);for(const l of ls){const b=Buffer.alloc(4+l.length*8);b.writeInt32LE(l.length,0);l.forEach((p,i)=>{b.writeFloatLE(p[0],4+i*8);b.writeFloatLE(p[1],8+i*8);});parts.push(b);}}
pushLines(lines(borders));pushLines(lines(coast));
fs.writeFileSync('android/app/src/main/assets/borders.bin',Buffer.concat(parts));
// shapes.bin: int32 countryCount; per country: int32 numericId, int32 ringCount; per ring int32 n, n*(lon,lat)
const fc=topojson.feature(topo,obj);const sp=[];const hh=Buffer.alloc(4);let cnt=0;
for(const f of fc.features){ if(f.id==null)continue; const polys=f.geometry.type==='Polygon'?[f.geometry.coordinates]:f.geometry.type==='MultiPolygon'?f.geometry.coordinates:[]; const rings=polys.flat();
 const b=Buffer.alloc(8);b.writeInt32LE(+f.id||0,0);b.writeInt32LE(rings.length,4);sp.push(b);
 for(const r of rings){const rb=Buffer.alloc(4+r.length*8);rb.writeInt32LE(r.length,0);r.forEach((p,i)=>{rb.writeFloatLE(p[0],4+i*8);rb.writeFloatLE(p[1],8+i*8);});sp.push(rb);} cnt++;}
hh.writeInt32LE(cnt);fs.writeFileSync('android/app/src/main/assets/shapes.bin',Buffer.concat([hh,...sp]));
console.log(borders.coordinates.length,coast.coordinates.length,cnt, fc.features.slice(0,3).map(f=>f.id));
