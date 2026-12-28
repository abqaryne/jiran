const {expandFeed,shuttleFeed,indexFeeds,createTransitPlanner} = require('../src/transit-planner');
const DAY=86400000, date=text=>Date.parse(text+'T00:00:00Z');
const origin={latitude:3.1,longitude:101.66}, destination={latitude:3.12,longitude:101.65};
const now=Date.parse('2026-12-23T08:00:00+08:00'); // a Wednesday
const calendars=[['wd',{start:date('2026-01-01'),end:date('2027-03-31'),days:[false,true,true,true,true,true,false]}]];
const h=(hour,minute=0)=>hour*3600+minute*60;
function bus(extra={}) {
  return {source:{id:'bus',url:'https://example.test/bus',fetchedAt:'2026-12-23T00:00:00Z'},coverage:null,
    stops:[['bus:a','Stop A',3.101,101.66],['bus:m','Stop M',3.11,101.655],['bus:b','Stop B',3.119,101.65]],
    routes:[['bus:T1','T789',3]],calendars,exceptions:[],transferRules:[],
    trips:[['bus:t','bus:T1','wd',[['bus:a',h(8,10),h(8,10),3],['bus:m',h(8,15),h(8,15),3],['bus:b',h(8,20),h(8,20),3]],[]]],...extra};
}
const shuttleData=(extra={})=>({source:'UM timetable',sourceUrl:'https://example.test/um',recordedDate:'2026-12-22',operatingDaysIso:[1,2,3,4,5],
  stops:{pp:{name:'Pantai Permai',latitude:3.1005,longitude:101.66},eng:{name:'Engineering',latitude:3.1195,longitude:101.65}},
  trips:[{route:'C',from:'pp',to:'pp',via:['eng'],depart:'08:05',arrive:'08:30'}],...extra});
const walk=jest.fn(async(from,to)=>from.map(()=>to.map(()=>({durationSeconds:120,distanceMetres:100}))));
const planner=(feeds,extra={})=>createTransitPlanner({feeds,walkMatrix:walk,feederBusFareSen:100,feederBusFareSource:'Sample fare',...extra});
const plan=(feeds,at=now,extra)=>planner(feeds,extra).plan({origin,destination,departure:at});

test('walk, ride and walk: one-way time from now, whole distance and readable steps',async()=>{
  const result=await plan([expandFeed(bus())]);
  expect(result).toMatchObject({status:'available',durationSeconds:22*60,transitFareSen:100,transitFareSource:'Sample fare'});
  expect(result.steps.map(s=>s.type)).toEqual(['walk','bus','walk']);
  expect(result.steps[1]).toMatchObject({line:'T789',from:'Stop A',to:'Stop B',departTime:'2026-12-23T00:10:00.000Z',arriveTime:'2026-12-23T00:20:00.000Z',waitSeconds:480,isEstimated:false});
  expect(result.steps[1].stops.map(s=>s.name)).toEqual(['Stop A','Stop M','Stop B']);
  expect(result.steps.reduce((sum,s)=>sum+s.distanceMetres,0)).toBe(result.distanceMetres);
});
test('emission legs cover the whole distance and name the vehicle type',async()=>{
  const result=await plan([expandFeed(bus())]);
  expect(result.emissionLegs.map(l=>l.factorId)).toEqual(['walking-operational-zero','uk-average-local-bus','walking-operational-zero']);
  expect(result.emissionLegs.reduce((sum,l)=>sum+l.distanceMetres,0)).toBe(result.distanceMetres);
});
test('a line without a published fare keeps its time and has no fare',async()=>{
  expect(await plan([expandFeed(bus({routes:[['bus:T1','780',3]]}))])).toMatchObject({status:'available',transitFareSen:null});
});
test('a day without service is a missing schedule, never a guess',async()=>{
  expect(await plan([expandFeed(bus())],Date.parse('2026-12-26T08:00:00+08:00'))).toEqual({status:'unavailable',reason:'missing_schedule'});
});
test('a walk through a stop is never sold as public transport',async()=>{
  const data=bus();data.stops[2][2]=3.1015;data.stops[2][3]=101.66;data.trips=[];
  data.trips=[['bus:t','bus:T1','wd',[['bus:a',h(23),h(23),3],['bus:b',h(23,5),h(23,5),3]],[]]];
  const near={latitude:3.102,longitude:101.66};
  const result=await planner([expandFeed(data)]).plan({origin,destination:near,departure:now});
  expect(result).toEqual({status:'unavailable',reason:'missing_schedule'});
});
test('no stop within walking range is a missing route and needs no walking lookup',async()=>{
  walk.mockClear();
  expect(await planner([expandFeed(bus())]).plan({origin:{latitude:3.2,longitude:101.9},destination,departure:now})).toEqual({status:'unavailable',reason:'missing_route'});
  expect(walk).not.toHaveBeenCalled();
});
test('shuttle leg: printed departure, arrival no later than the printed end, fare unknown, labelled',async()=>{
  const result=await plan([shuttleFeed(shuttleData())]);
  expect(result).toMatchObject({status:'available',transitFareSen:null,durationSeconds:32*60});
  expect(result.steps[1]).toMatchObject({type:'shuttle',line:'UM Shuttle C',from:'Pantai Permai',to:'Engineering',isEstimated:true});
  expect(result.warnings.join(' ')).toMatch(/UM shuttle.*not run.*(break|holiday)/i);
});
test('a trip with only the free shuttle costs RM0 and names its source',async()=>{
  const {fareSen,fareSource}=require('../config/um-shuttle.json');
  expect(fareSen).toBe(0);
  expect(await plan([shuttleFeed(shuttleData())],now,{shuttleFareSen:fareSen,shuttleFareSource:fareSource}))
    .toMatchObject({status:'available',transitFareSen:0,transitFareSource:fareSource});
});
test.each([['T789',100,'Sample fare; Free shuttle'],['780',null,undefined]])('bus %s then shuttle: fares add up, one unknown leg keeps the total unknown',async(line,fare,source)=>{
  // One feed, because a change is only planned at a stop that both lines share.
  const data=expandFeed(bus({routes:[['bus:T1',line,3],['um-shuttle:C','UM Shuttle C',3]],trips:[
    ['bus:t','bus:T1','wd',[['bus:a',h(8,10),h(8,10),3],['bus:m',h(8,15),h(8,15),3]],[]],
    ['um:t','um-shuttle:C','wd',[['bus:m',h(8,30),h(8,30),3],['bus:b',h(8,40),h(8,40),3]],[]]]}));
  data.routes.get('um-shuttle:C').kind='shuttle';
  const result=await plan([data],now,{shuttleFareSen:0,shuttleFareSource:'Free shuttle'});
  expect(result.steps.filter(s=>s.type!=='walk').map(s=>s.type)).toEqual(['bus','shuttle']);
  expect(result.transitFareSen).toBe(fare);
  expect(result.transitFareSource).toBe(source);
});
test('shuttle does not run on a weekend',async()=>{
  expect(await plan([shuttleFeed(shuttleData())],Date.parse('2026-12-26T08:00:00+08:00'))).toEqual({status:'unavailable',reason:'missing_schedule'});
});
test('a timetable older than the limit is not used',async()=>{
  expect(await plan([expandFeed(bus())],now+130*DAY)).toEqual({status:'unavailable',reason:'missing_schedule'});
});
test('one stale or expired feed does not hide the others',async()=>{
  const old=bus();old.source={...old.source,id:'old',fetchedAt:'2026-01-01T00:00:00Z'};
  for(const key of ['stops','routes']) old[key]=old[key].map(row=>[row[0].replace('bus:','old:'),...row.slice(1)]);
  old.trips=[];
  expect(await plan([expandFeed(old),expandFeed(bus())])).toMatchObject({status:'available'});
});
test('many near stops of one line do not hide a farther stop of another line',async()=>{
  const data=bus();
  data.routes.push(['bus:T2','T999',3]);
  for(let i=0;i<12;i++) data.stops.push([`bus:x${i}`,`Crowd ${i}`,3.12,101.6501+i*0.0001]);
  data.trips.push(['bus:other','bus:T2','wd',data.stops.slice(3).map(([id],i)=>[id,h(20,i),h(20,i),3]),[]]);
  expect(await plan([expandFeed(data)])).toMatchObject({status:'available',steps:[{},{line:'T789'},{}]});
});
const LRT_NOTICE='LRT times for this date are not in our timetable yet, so the LRT is not included.';
function rail(end,extra={}) {
  return {source:{id:'rail',url:'https://example.test/rail',fetchedAt:'2026-12-23T00:00:00Z'},coverage:null,
    stops:[['rail:a','Station A',3.101,101.6601],['rail:b','Station B',3.119,101.6501]],routes:[['rail:K','KJL',1]],
    calendars:[['rail:wd',{...calendars[0][1],end:date(end)}]],exceptions:[],transferRules:[],
    trips:[['rail:t','rail:K','rail:wd',[['rail:a',h(8,4),h(8,4),3],['rail:b',h(8,9),h(8,9),3]],[]]],...extra};
}
test('a trip after the last LRT date says that the LRT is not included',async()=>{
  const result=await plan([expandFeed(bus()),expandFeed(rail('2026-12-22'))]);
  expect(result.steps[1].type).toBe('bus');
  expect(result.warnings).toContain(LRT_NOTICE);
});
test('the last LRT date is still included, by the date in Malaysia',async()=>{
  const feeds=[expandFeed(bus()),expandFeed(rail('2026-12-23'))];
  const result=await plan(feeds);
  expect(result.steps[1].type).toBe('rail');
  expect(result.warnings).not.toContain(LRT_NOTICE);
  // 00:30 on 24 December in Malaysia is still 23 December in UTC.
  const night=bus();night.trips[0][3]=[['bus:a',h(0,40),h(0,40),3],['bus:b',h(0,50),h(0,50),3]];
  expect((await plan([expandFeed(night),feeds[1]],Date.parse('2026-12-24T00:30:00+08:00'))).warnings).toContain(LRT_NOTICE);
});
test('an extra LRT day after the calendar counts as published',async()=>{
  const feeds=[expandFeed(bus()),expandFeed(rail('2026-12-22',{exceptions:[['rail:wd',[[date('2026-12-23'),true]]]]}))];
  expect((await plan(feeds)).warnings).not.toContain(LRT_NOTICE);
});
test('no LRT notice where no station is within walking range',async()=>{
  const far=rail('2026-12-22');for(const stop of far.stops) stop[2]+=0.5;
  expect((await plan([expandFeed(bus()),expandFeed(far)])).warnings).not.toContain(LRT_NOTICE);
});
test.each(['law','fsktm'])('the bundled data finds a ride from Kerinchi to %s on a weekday morning',async faculty=>{
  const data=require('../config/transit-um.json'),faculties=require('../config/faculties.json').faculties;
  const feeds=[...data.feeds.map(expandFeed),shuttleFeed(require('../config/um-shuttle.json'))];
  const result=await planner(feeds).plan({origin:{latitude:3.11297,longitude:101.66673},destination:faculties[faculty],departure:Date.parse('2026-12-24T08:00:00+08:00')});
  expect(result.status).toBe('available');
  expect(result.steps.some(s=>['bus','rail','shuttle'].includes(s.type))).toBe(true);
});
test('every profile faculty has a point inside the UM area',()=>{
  const xml=require('node:fs').readFileSync(require('node:path').join(__dirname,'../../../android/app/src/main/res/values/arrays_profile.xml'),'utf8');
  const keys=[.../name="profile_faculty_keys"[^>]*>([\s\S]*?)<\/string-array>/.exec(xml)[1].matchAll(/<item>(\w+)<\/item>/g)].map(m=>m[1]);
  const {faculties}=require('../config/faculties.json');
  expect(Object.keys(faculties).sort()).toEqual(keys.sort());
  for(const point of Object.values(faculties)) {
    expect(point.latitude).toBeGreaterThan(3.108);expect(point.latitude).toBeLessThan(3.135);
    expect(point.longitude).toBeGreaterThan(101.645);expect(point.longitude).toBeLessThan(101.665);
  }
});
test('a shared index gives the same plan as a fresh one, also after another plan',async()=>{
  const feeds=[expandFeed(bus()),shuttleFeed(shuttleData())],index=indexFeeds(feeds);
  const fresh=await plan(feeds),later=await plan(feeds,now+DAY);
  const shared=await plan(feeds,now,{index});
  expect(await plan(feeds,now+DAY,{index})).toEqual(later);
  await planner(feeds,{index}).plan({origin:destination,destination:origin,departure:now});
  expect(shared).toEqual(fresh);
  expect(await plan(feeds,now,{index})).toEqual(fresh);
});
test('with a shared index the feeds are not read again for each planner',()=>{
  const feeds=[expandFeed(bus())],index=indexFeeds(feeds);
  Object.defineProperty(feeds[0],'trips',{get(){throw new Error('read again');}});
  expect(()=>planner(feeds,{index})).not.toThrow();
});
