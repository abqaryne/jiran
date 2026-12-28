const {createOrsClient} = require('../src/ors-client');
const A={latitude:3.1,longitude:101.65}, B={latitude:3.12,longitude:101.66};
const reply=(body,status=200)=>jest.fn(async()=>new Response(JSON.stringify(body),{status}));
const client=(fetchImpl,extra={})=>createOrsClient({apiKey:'test-key',fetchImpl,...extra});

test('route sends lon/lat with the key in a header and returns whole seconds and metres',async()=>{
  const fetchImpl=reply({routes:[{summary:{distance:2500.4,duration:1800.2}}]});
  await expect(client(fetchImpl).route('foot-walking',A,B)).resolves.toEqual(
    {status:'available',durationSeconds:1801,distanceMetres:2500,source:'openrouteservice.org by HeiGIT, map data OpenStreetMap contributors'});
  const [url,options]=fetchImpl.mock.calls[0];
  expect(url).toBe('https://api.heigit.org/openrouteservice/v2/directions/foot-walking/json');
  expect(url).not.toContain('test-key');
  expect(options.headers.Authorization).toBe('test-key');
  expect(JSON.parse(options.body).coordinates).toEqual([[101.65,3.1],[101.66,3.12]]);
});
test('same start and end has an empty summary and is a zero-length route',async()=>{
  await expect(client(reply({routes:[{summary:{}}]})).route('foot-walking',A,A)).resolves.toMatchObject({durationSeconds:0,distanceMetres:0});
});
test.each([2009,2010])('no route (code %s) is a missing route, not an outage',async code=>{
  await expect(client(reply({error:{code,message:'x'}},404)).route('foot-walking',A,B)).resolves.toMatchObject({status:'unavailable',reason:'missing_route'});
});
test.each([[429,'resource-exhausted'],[403,'unavailable'],[500,'unavailable']])('HTTP %s is a sanitized %s error',async(status,code)=>{
  const error=await client(reply({error:'secret upstream text test-key'},status)).route('foot-walking',A,B).catch(e=>e);
  expect(error.code).toBe(code);
  expect(error.message).not.toMatch(/secret|test-key/);
});
test.each([{},{routes:[]},{routes:[{summary:{distance:-1,duration:5}}]},{routes:[{summary:{distance:'1',duration:5}}]}])('malformed body fails %j',async body=>{
  await expect(client(reply(body)).route('foot-walking',A,B)).rejects.toMatchObject({code:'unavailable'});
});
test('matrix returns seconds and metres per pair and null where there is no path',async()=>{
  const fetchImpl=reply({durations:[[60.5,null]],distances:[[80.4,null]]});
  await expect(client(fetchImpl).matrix('foot-walking',[A],[B,A])).resolves.toEqual([[{durationSeconds:61,distanceMetres:80},null]]);
  const body=JSON.parse(fetchImpl.mock.calls[0][1].body);
  expect(body).toMatchObject({sources:[0],destinations:[1,2],metrics:['duration','distance']});
});
test('matrix rejects a wrong shape and too many cells before any request',async()=>{
  await expect(client(reply({durations:[[1]],distances:[[1]]})).matrix('foot-walking',[A],[B,A])).rejects.toMatchObject({code:'unavailable'});
  const fetchImpl=jest.fn();
  await expect(client(fetchImpl).matrix('foot-walking',Array(60).fill(A),Array(60).fill(B))).rejects.toMatchObject({code:'invalid-argument'});
  expect(fetchImpl).not.toHaveBeenCalled();
});
test('invalid profile, coordinates or key never reach the provider',async()=>{
  const fetchImpl=jest.fn();
  await expect(client(fetchImpl).route('flying',A,B)).rejects.toMatchObject({code:'invalid-argument'});
  await expect(client(fetchImpl).route('foot-walking',{latitude:91,longitude:0},B)).rejects.toMatchObject({code:'invalid-argument'});
  expect(()=>createOrsClient({fetchImpl})).toThrow(expect.objectContaining({code:'failed-precondition'}));
  expect(fetchImpl).not.toHaveBeenCalled();
});
test('a slow provider times out and an aborted caller stops',async()=>{
  const hang=jest.fn((url,{signal})=>new Promise((_,reject)=>signal.addEventListener('abort',()=>reject(new Error('aborted')))));
  await expect(client(hang,{timeoutMs:20}).route('foot-walking',A,B)).rejects.toMatchObject({code:'deadline-exceeded'});
  const controller=new AbortController();controller.abort();
  await expect(client(hang).route('foot-walking',A,B,{signal:controller.signal})).rejects.toMatchObject({code:'cancelled'});
});
