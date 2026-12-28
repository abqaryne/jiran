const {createCommuteWorker} = require('../../worker/commute');
const NOW=Date.parse('2026-12-24T08:00:00+08:00');
const part=value=>Buffer.from(JSON.stringify(value)).toString('base64url');
const token=`${part({alg:'none'})}.${part({sub:'viewer',email_verified:true})}.sig`;
const DB='https://firestore.googleapis.com/v1/projects/jiran-mad/databases/(default)/documents';
const name=path=>`projects/jiran-mad/databases/(default)/documents/${path}`;
const str=v=>({stringValue:v}),num=v=>({doubleValue:v});
const docs=()=>({
  'users/viewer':{faculty:str('law')},'users/viewer/private/profile':{hasCar:{booleanValue:true}},
  'listings/l1':{lat:num(3.11297),lng:num(101.66673),status:str('active'),ownerUid:str('host'),coordinateSource:str('area_center_estimate')},
  'listings/l2':{lat:num(3.11297),lng:num(101.66673),status:str('active'),ownerUid:str('host')},
  'listings/l3':{lat:num(3.1016),lng:num(101.6689),status:str('active'),ownerUid:str('host')},
  'rooms/r1':{listingId:str('l1')},'rooms/other':{listingId:str('l9')}});
const memoryKv=()=>{const store=new Map();return {store,get:jest.fn(async key=>store.has(key)?JSON.parse(store.get(key)):null),put:jest.fn(async(key,value)=>{store.set(key,value);})};};
function setup({data=docs(),status=200,ors,env={},now=()=>NOW}={}) {
  const calls={db:[],ors:[]};
  const fetchImpl=jest.fn(async(url,options)=>{
    const body=JSON.parse(options.body);
    if(url.startsWith(DB)) {
      calls.db.push({url,body,auth:options.headers.authorization});
      if(status!==200) return new Response('private rule detail',{status});
      return Response.json(body.documents.map(path=>{
        const key=path.slice(name('').length);
        return data[key]?{found:{name:path,fields:data[key]}}:{missing:path};
      }));
    }
    calls.ors.push({url,body,key:options.headers.Authorization});
    if(ors) return ors(url,body);
    if(url.includes('/matrix/')) {
      const grid=value=>body.sources.map(()=>body.destinations.map(()=>value));
      return Response.json({durations:grid(300),distances:grid(400)});
    }
    return Response.json({routes:[{summary:url.includes('foot')?{duration:1500,distance:1900}:{duration:420,distance:2600}}]});
  });
  const kv=memoryKv();
  const environment={MODE:'production',FIREBASE_PROJECT_ID:'jiran-mad',ORS_API_KEY:'ors-secret',COMMUTE_CACHE:kv,
    COMMUTE_LIMITER:{limit:jest.fn(async()=>({success:true}))},...env};
  const worker=createCommuteWorker({fetchImpl,now});
  const call=async(path,body,{auth=`Bearer ${token}`,method='POST'}={})=>{
    const response=await worker.fetch(new Request(`https://jiran-api.example.workers.dev${path}`,{method,
      headers:{'content-type':'application/json',...(auth?{authorization:auth}:{})},...(method==='POST'?{body:JSON.stringify(body)}:{})}),environment);
    return {status:response.status,body:await response.json(),headers:response.headers};
  };
  return {call,calls,kv,environment};
}
const one={listingId:'l1',roomId:'r1'};

test('returns the selected mode, one-way time and fare for every mode, and hides unknown fares honestly',async()=>{
  const s=setup();
  const {status,body,headers}=await s.call('/commute',one);
  expect(status).toBe(200);
  expect(headers.get('cache-control')).toBe('no-store');
  expect(body).toMatchObject({dataSource:'estimate',isEstimate:true,status:'ok',selectedMode:'walking',faculty:'law',originPrecision:'area_center',departTime:'2026-12-24T00:00:00.000Z'});
  expect(body.options.map(o=>o.mode)).toEqual(['walking','transit','e_hailing','driving']);
  expect(body.options[0]).toMatchObject({durationSeconds:1500,distanceMetres:1900,perTripCostSen:0,co2GramsPerTrip:0});
  expect(body.options[1]).toMatchObject({status:'available',steps:expect.any(Array)});
  expect(body.options[1].co2GramsPerTrip).toBeGreaterThan(0);
  expect(body.options[2]).toMatchObject({durationSeconds:420,perTripCostSen:566,fareStatus:'known',warnings:['Waiting for pickup is not included.']});
  expect(body.options[3]).toMatchObject({durationSeconds:420,perTripCostSen:null});
});
test('reads with the caller token, so Security Rules decide, and never returns coordinates of the Listing or the key',async()=>{
  const s=setup();
  const {body}=await s.call('/commute',one);
  expect(s.calls.db).toHaveLength(1);
  expect(s.calls.db[0].auth).toBe(`Bearer ${token}`);
  expect(s.calls.db[0].body.documents).toEqual(['users/viewer','users/viewer/private/profile','listings/l1','rooms/r1'].map(name));
  expect(JSON.stringify(body)).not.toMatch(/ors-secret|3\.11297|viewer|latitude/);
});
test('second student from the same place uses the shared cache; keys hold no identity',async()=>{
  const s=setup();
  await s.call('/commute',one);
  const first=s.calls.ors.length;
  expect(first).toBeGreaterThan(0);
  await s.call('/commute',one);
  expect(s.calls.ors).toHaveLength(first);
  for(const key of s.kv.store.keys()) expect(key).not.toMatch(/viewer|l1|r1/);
  for(const [,,options] of s.kv.put.mock.calls) expect(options.expirationTtl).toBeGreaterThan(0);
});
test('a broken cache only costs a lookup',async()=>{
  const broken={get:async()=>{throw new Error('kv');},put:async()=>{throw new Error('kv');}};
  expect((await setup({env:{COMMUTE_CACHE:broken}}).call('/commute',one)).status).toBe(200);
});
test('a corrupt cache entry is not trusted',async()=>{
  const bad={get:async()=>({status:'available',durationSeconds:-5}),put:async()=>{}};
  const {body}=await setup({env:{COMMUTE_CACHE:bad}}).call('/commute',one);
  expect(body.options[0].durationSeconds).toBe(1500);
});
test.each([[null,401],['Basic abc',401],['Bearer not-a-jwt',401]])('no usable token %s: 401 before any read',async(auth,expected)=>{
  const s=setup();
  expect((await s.call('/commute',one,{auth})).status).toBe(expected);
  expect(s.calls.db).toHaveLength(0);
});
test.each([[401,401],[403,403],[500,503]])('database status %s gives %s, no routing call, no detail',async(status,expected)=>{
  const s=setup({status});
  const result=await s.call('/commute',one);
  expect(result.status).toBe(expected);
  expect(JSON.stringify(result.body)).not.toContain('private rule');
  expect(s.calls.ors).toHaveLength(0);
});
test('a Room of another Listing is refused',async()=>{
  const s=setup();
  expect((await s.call('/commute',{listingId:'l1',roomId:'other'})).status).toBe(403);
  expect(s.calls.ors).toHaveLength(0);
});
test('a missing Listing is 404 and a missing faculty asks for the faculty',async()=>{
  expect((await setup().call('/commute',{listingId:'nope',roomId:'r1'})).status).toBe(404);
  const data=docs();data['users/viewer']={};
  expect(await setup({data}).call('/commute',one)).toMatchObject({status:409,body:{error:'faculty-required'}});
});
test('no car: driving is not offered',async()=>{
  const data=docs();delete data['users/viewer/private/profile'];
  expect((await setup({data}).call('/commute',one)).body.options[3]).toMatchObject({status:'unavailable',reason:'vehicle_unavailable'});
});
test.each([{},{listingId:'l1'},{...one,uid:'victim'},{listingId:'../x',roomId:'r1'},{...one,origin:{}},[]])('rejects body %j before reading',async body=>{
  const s=setup();
  expect((await s.call('/commute',body)).status).toBe(400);
  expect(s.calls.db).toHaveLength(0);
});
test('limit reached: 429 without a routing call; limiter key is the verified caller',async()=>{
  const limiter={limit:jest.fn(async()=>({success:false}))};
  const s=setup({env:{COMMUTE_LIMITER:limiter}});
  expect((await s.call('/commute',one)).status).toBe(429);
  expect(limiter.limit).toHaveBeenCalledWith({key:'viewer'});
  expect(s.calls.ors).toHaveLength(0);
});
test.each(['ORS_API_KEY','COMMUTE_LIMITER'])('production without %s answers 503',async field=>{
  expect((await setup({env:{[field]:undefined}}).call('/commute',one)).status).toBe(503);
});
test('one failed provider mode keeps the others',async()=>{
  const s=setup({ors:(url)=>url.includes('driving')?new Response('{}',{status:500}):url.includes('/matrix/')?new Response('{}',{status:500}):Response.json({routes:[{summary:{duration:1500,distance:1900}}]})});
  const {body}=await s.call('/commute',one);
  expect(body.partialProviderFailure).toBe(true);
  expect(body.options[0].status).toBe('available');
  expect(body.options[1]).toMatchObject({status:'unavailable',reason:'provider_unavailable'});
});
test('cards: one routing request for many Listings, one shared origin, order kept',async()=>{
  const s=setup();
  const {status,body}=await s.call('/commute/cards',{listingIds:['l1','l2','l3']});
  expect(status).toBe(200);
  expect(s.calls.ors).toHaveLength(1);
  expect(s.calls.ors[0].body.sources).toHaveLength(2);
  expect(body).toMatchObject({dataSource:'estimate',isEstimate:true,faculty:'law'});
  expect(body.cards).toEqual([
    {listingId:'l1',status:'available',mode:'walking',durationSeconds:300,distanceMetres:400,perTripCostSen:0},
    {listingId:'l2',status:'available',mode:'walking',durationSeconds:300,distanceMetres:400,perTripCostSen:0},
    {listingId:'l3',status:'available',mode:'walking',durationSeconds:300,distanceMetres:400,perTripCostSen:0}]);
  await s.call('/commute/cards',{listingIds:['l3']});
  expect(s.calls.ors).toHaveLength(1);
});
test('cards: no walking path is unavailable, never zero; provider failure is 503',async()=>{
  const none=setup({ors:(url,body)=>Response.json({durations:body.sources.map(()=>[null]),distances:body.sources.map(()=>[null])})});
  expect((await none.call('/commute/cards',{listingIds:['l1']})).body.cards).toEqual([{listingId:'l1',status:'unavailable',reason:'missing_route'}]);
  expect((await setup({ors:()=>new Response('{}',{status:500})}).call('/commute/cards',{listingIds:['l1']})).status).toBe(503);
});
test.each([{listingIds:[]},{listingIds:Array(31).fill('l1')},{listingIds:['l1','l1']},{listingIds:['a/b']},{listingIds:'l1'}])('cards reject %j',async body=>{
  expect((await setup().call('/commute/cards',body)).status).toBe(400);
});
test('other paths and methods',async()=>{
  expect((await setup().call('/commute/else',one)).status).toBe(404);
  expect((await setup().call('/commute',one,{method:'GET'})).status).toBe(405);
});
test('leaving now still works when the clock moves during the request',async()=>{
  let clock=NOW;
  const {status,body}=await setup({now:()=>clock++}).call('/commute',one);
  expect(status).toBe(200);
  expect(body.options[0].status).toBe('available');
});

describe('transit route page',()=>{
  // Kerinchi to Law at 08:00 on a weekday, on the real timetable.
  test('lists every leg with stops, departures, total time and fare from one shared plan',async()=>{
    const s=setup();
    const {status,body}=await s.call('/transit-route',one);
    expect(status).toBe(200);
    expect(body).toMatchObject({dataSource:'estimate',isEstimate:true,status:'available',faculty:'law',originPrecision:'area_center',
      departTime:'2026-12-24T00:00:00.000Z',origin:{latitude:3.11297,longitude:101.66673},destination:{latitude:expect.any(Number)}});
    const rides=body.steps.filter(step=>step.type!=='walk');
    expect(rides.length).toBeGreaterThan(0);
    expect(body.transferCount).toBe(rides.length-1);
    for(const ride of rides) {
      expect(ride.stops.length).toBeGreaterThan(1);
      expect(ride.stops[0]).toEqual({name:ride.from,latitude:expect.any(Number),longitude:expect.any(Number)});
      expect(Date.parse(ride.departTime)).toBeGreaterThanOrEqual(NOW);
      expect(Date.parse(ride.arriveTime)).toBeGreaterThanOrEqual(Date.parse(ride.departTime));
    }
    expect(Date.parse(body.arriveTime)-NOW).toBe(body.durationSeconds*1000);
    expect(body.fareStatus).toBe(body.perTripCostSen===null?'unavailable':'known');
    const list=(await s.call('/commute',one)).body.options[1];
    expect(body).toMatchObject({durationSeconds:list.durationSeconds,perTripCostSen:list.perTripCostSen});
  });
  test('no scheduled trip is said plainly, without steps',async()=>{
    const {status,body}=await setup({now:()=>Date.parse('2026-12-24T03:00:00+08:00')}).call('/transit-route',one);
    expect(status).toBe(200);
    expect(body).toMatchObject({status:'unavailable',reason:'missing_schedule',steps:[]});
    expect(body.durationSeconds).toBeUndefined();
  });
  test('the same checks as the commute list come before any routing call',async()=>{
    const s=setup({status:403});
    expect((await s.call('/transit-route',one)).status).toBe(403);
    expect((await s.call('/transit-route',{listingId:'l1'})).status).toBe(400);
    const other=setup();
    expect((await other.call('/transit-route',{listingId:'l1',roomId:'other'})).status).toBe(403);
    const full=setup({env:{COMMUTE_LIMITER:{limit:async()=>({success:false})}}});
    expect((await full.call('/transit-route',one)).status).toBe(429);
    for(const run of [s,other,full]) expect(run.calls.ors).toHaveLength(0);
  });
  test('provider failure is an error, not "no route"',async()=>{
    expect((await setup({ors:()=>new Response('{}',{status:500})}).call('/transit-route',one)).status).toBe(503);
  });
});

describe('commute from the student\'s own Unit (E7.3)',()=>{
  const unit={householdId:'h1'};
  const members=(...uids)=>({arrayValue:{values:uids.map(str)}});
  const home=(extra={})=>({...docs(),
    'households/h1':{status:str('active'),memberUids:members('roomie','viewer'),areaId:str('kerinchi'),...extra},
    'areas/kerinchi':{lat:num(3.11297),lng:num(101.66673)},'areas/far':{lat:num(3.2),lng:num(101.7)}});
  const both=['/commute/unit','/commute/unit/transit-route'];
  test('a member gets the same options as for a Room at the same place',async()=>{
    const s=setup({data:home()});
    const {status,body,headers}=await s.call('/commute/unit',unit);
    expect(status).toBe(200);
    expect(headers.get('cache-control')).toBe('no-store');
    expect(body).toEqual((await setup().call('/commute',one)).body);
  });
  test('a member gets the same public transport route as for a Room at the same place',async()=>{
    const {status,body}=await setup({data:home()}).call('/commute/unit/transit-route',unit);
    expect(status).toBe(200);
    expect(body.steps.length).toBeGreaterThan(0);
    expect(body).toEqual((await setup().call('/transit-route',one)).body);
  });
  test('reads only with the caller token; the answer names no member, Household or coordinates',async()=>{
    const s=setup({data:home()});
    const {body}=await s.call('/commute/unit',unit);
    expect(s.calls.db.map(call=>call.auth)).toEqual([`Bearer ${token}`,`Bearer ${token}`]);
    expect(s.calls.db.map(call=>call.body.documents)).toEqual([
      ['users/viewer','users/viewer/private/profile','households/h1'].map(name),['areas/kerinchi'].map(name)]);
    expect(JSON.stringify(body)).not.toMatch(/viewer|roomie|h1|3\.11297|latitude/);
    for(const key of s.kv.store.keys()) expect(key).not.toMatch(/viewer|roomie|h1/);
  });
  test('a Household with a Listing starts from the building of the Listing, not from the area',async()=>{
    const s=setup({data:home({areaId:str('far'),listingId:str('l2')})});
    const {body}=await s.call('/commute/unit/transit-route',unit);
    expect(body.origin).toEqual({latitude:3.11297,longitude:101.66673});
    expect(body.originPrecision).toBe('unspecified');
  });
  test.each(both)('%s: someone outside the Household is refused even if the database would answer',async path=>{
    const s=setup({data:home({memberUids:members('roomie','other')})});
    expect(await s.call(path,unit)).toMatchObject({status:403,body:{error:'access-denied'}});
    expect(s.calls.db).toHaveLength(1);
    expect(s.calls.ors).toHaveLength(0);
  });
  test.each(both)('%s: a refusal by the Security Rules is 403 without a routing call',async path=>{
    const s=setup({data:home(),status:403});
    expect((await s.call(path,unit)).status).toBe(403);
    expect(s.calls.ors).toHaveLength(0);
  });
  test.each([
    ['a closed Household',{status:str('closed')},409,'household-closed'],
    ['no area and no Listing',{areaId:undefined},409,'area-required'],
    ['an area ID that is a path',{areaId:str('../users/roomie')},409,'area-required'],
    ['an area that does not exist',{areaId:str('gone')},404,'not-found']])('%s: %s',async(label,extra,status,error)=>{
    const s=setup({data:home(extra)});
    expect(await s.call('/commute/unit',unit)).toMatchObject({status,body:{error}});
    expect(s.calls.ors).toHaveLength(0);
  });
  test('an unknown Household is 404 and a missing faculty asks for the faculty',async()=>{
    expect((await setup({data:home()}).call('/commute/unit',{householdId:'nope'})).status).toBe(404);
    expect(await setup({data:{...home(),'users/viewer':{}}}).call('/commute/unit',unit)).toMatchObject({status:409,body:{error:'faculty-required'}});
  });
  test('the car in the own profile decides driving',async()=>{
    const data=home();delete data['users/viewer/private/profile'];
    expect((await setup({data}).call('/commute/unit',unit)).body.options[3]).toMatchObject({mode:'driving',reason:'vehicle_unavailable'});
  });
  test.each([{},{householdId:'../x'},{...unit,uid:'victim'},{...unit,areaId:'far'},{listingId:'l1',roomId:'r1'},[],null])('rejects body %j before reading',async body=>{
    for(const path of both) {
      const s=setup({data:home()});
      expect((await s.call(path,body)).status).toBe(400);
      expect(s.calls.db).toHaveLength(0);
    }
  });
  test.each(both)('%s: the request limit of the caller holds',async path=>{
    const limiter={limit:jest.fn(async()=>({success:false}))};
    const s=setup({data:home(),env:{COMMUTE_LIMITER:limiter}});
    expect((await s.call(path,unit)).status).toBe(429);
    expect(limiter.limit).toHaveBeenCalledWith({key:'viewer'});
    expect(s.calls.ors).toHaveLength(0);
  });
});

describe('commute from an Evaluation (E9.1)',()=>{
  const path='/commute/evaluation',ask={evaluationId:'e1'};
  const members=(...uids)=>({arrayValue:{values:uids.map(str)}});
  const data=(extra={})=>({...docs(),'unitEvaluations/e1':{createdByUid:str('viewer'),lat:num(3.11297),lng:num(101.66673),...extra},
    'groups/g1':{memberUids:members('friend','viewer'),targetEvalId:str('e1'),status:str('confirmed')},
    'groups/g2':{memberUids:members('friend'),targetEvalId:str('e1')},
    'groups/moved':{memberUids:members('friend','viewer'),targetEvalId:str('e2')},
    'groups/none':{memberUids:members('friend','viewer')},
    'groups/ended':{memberUids:members('friend','viewer'),targetEvalId:str('e1'),status:str('dissolved')}});
  test('the creator gets the same options as for a Room at the same place, without coordinates or IDs',async()=>{
    const s=setup({data:data()});
    const {status,body}=await s.call(path,ask);
    expect(status).toBe(200);
    expect(body).toEqual((await setup().call('/commute',one)).body);
    expect(s.calls.db.map(call=>call.auth)).toEqual([`Bearer ${token}`]);
    expect(JSON.stringify(body)).not.toMatch(/viewer|e1"|3\.11297|latitude/);
  });
  test('a member of its Group gets the trip to their own faculty',async()=>{
    const {status,body}=await setup({data:data({createdByUid:str('friend'),groupId:str('g1')})}).call(path,ask);
    expect(status).toBe(200);
    expect(body.faculty).toBe('law');
  });
  test.each([
    ['of someone else',{createdByUid:str('friend')}],
    ['of a Group the caller is not in',{createdByUid:str('friend'),groupId:str('g2')}],
    ['of a Group that chose another Unit',{createdByUid:str('friend'),groupId:str('moved')}],
    ['of a Group without a Target Unit',{createdByUid:str('friend'),groupId:str('none')}],
    ['of a Group that ended',{createdByUid:str('friend'),groupId:str('ended')}],
    ['of a Group that is gone',{createdByUid:str('friend'),groupId:str('gone')}],
    ['with a Group ID that is a path',{createdByUid:str('friend'),groupId:str('../users/viewer')}]])('an Evaluation %s is refused without a routing call',async(label,extra)=>{
    const s=setup({data:data(extra)});
    expect(await s.call(path,ask)).toMatchObject({status:403,body:{error:'access-denied'}});
    expect(s.calls.ors).toHaveLength(0);
  });
  test('a refusal by the Security Rules is 403, an unknown Evaluation 404, a missing faculty 409',async()=>{
    expect((await setup({data:data(),status:403}).call(path,ask)).status).toBe(403);
    expect((await setup({data:data()}).call(path,{evaluationId:'nope'})).status).toBe(404);
    expect(await setup({data:{...data(),'users/viewer':{}}}).call(path,ask)).toMatchObject({status:409,body:{error:'faculty-required'}});
  });
  test('a place that cannot exist never reaches the routing service',async()=>{
    const s=setup({data:data({lat:num(123)})});
    expect(await s.call(path,ask)).toMatchObject({status:409,body:{error:'area-required'}});
    expect(s.calls.ors).toHaveLength(0);
  });
  test.each([{},{evaluationId:'../x'},{...ask,lat:3.1},{householdId:'h1'},null])('rejects body %j before reading',async body=>{
    const s=setup({data:data()});
    expect((await s.call(path,body)).status).toBe(400);
    expect(s.calls.db).toHaveLength(0);
  });
});
