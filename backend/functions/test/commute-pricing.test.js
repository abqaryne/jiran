const {priceRoutes} = require('../src/commute-pricing');
const {calculatePerTripCommute} = require('../src/commute');
const route = (mode,extra={}) => ({mode,status:'available',distanceMetres:6000,durationSeconds:1800,...extra});
const assumptions = () => ({version:'sample-v1',
  e_hailing:{baseSen:300,rateSenPerKm:100,multiplierBasisPoints:12500,pickupSeconds:120,source:'Synthetic sample fare'},
  driving:{fuelMillilitresPerKm:70,fuelSenPerLitre:200,parkingSenPerTrip:100,tollsSenPerTrip:50,source:'Synthetic sample car costs'}});
const run = (routes,config=assumptions()) => priceRoutes({routes,assumptions:config});
test('prices sourced road formulas exactly and adds explicit pickup time',()=>{
  const result=run([route('e_hailing'),route('driving')]);
  expect(result.assumptionVersion).toBe('sample-v1');
  expect(result.modes[2]).toMatchObject({mode:'e_hailing',perTripCostSen:1125,durationSeconds:1920,costSource:'Synthetic sample fare'});
  expect(result.modes[3]).toMatchObject({mode:'driving',perTripCostSen:234,costSource:'Synthetic sample car costs'});
});
test('integrates real cost layer into the per-trip calculator with a literal expected result',()=>{
  const priced=run([route('walking',{durationSeconds:4000}),route('transit',{transitFareSen:250}),route('e_hailing'),
    route('driving',{source:'Google Maps',warnings:['Sample provider warning'],trafficFallback:true})]);
  const result=calculatePerTripCommute({modes:priced.modes});
  expect(result.selectedMode).toBe('walking'); // free walking is the lowest known fare
  expect(result.options.map(o=>o.perTripCostSen)).toEqual([0,250,1125,234]);
  expect(result.options[3]).toMatchObject({costSource:'Synthetic sample car costs',routeSource:'Google Maps',
    warnings:['Sample provider warning'],trafficFallback:true});
  expect(result).not.toHaveProperty('trueMonthlyCostSen');
});
test('missing road assumptions and missing transit fare never become free',()=>{
  const result=run([route('walking'),route('transit'),route('e_hailing'),route('driving')],{version:'unset'});
  expect(result.modes[0].perTripCostSen).toBe(0);
  // The known time stays; only the fare is unknown (PRD Module 4).
  for (const mode of result.modes.slice(1)) {
    expect(mode).toMatchObject({status:'available',durationSeconds:1800,perTripCostSen:null});
    expect(mode).not.toHaveProperty('costSource');
  }
});
test('known zero transit fare wins over fallback; missing fare can use sourced fallback',()=>{
  const config={version:'fallback',transit:{perTripCostSen:300,source:'Synthetic operator sample'}};
  expect(run([route('transit',{transitFareSen:0})],config).modes[1]).toMatchObject({perTripCostSen:0,costSource:'Google Maps transit fare'});
  expect(run([route('transit')],config).modes[1]).toMatchObject({perTripCostSen:300,costSource:'Synthetic operator sample'});
});
test('a transit fare names the source the route gives',()=>{
  expect(run([route('transit',{transitFareSen:100,transitFareSource:'MyRapid FAQ'})]).modes[1]).toMatchObject({perTripCostSen:100,costSource:'MyRapid FAQ'});
  expect(()=>run([route('transit',{transitFareSen:100,transitFareSource:''})])).toThrow();
});
test('travel steps pass through pricing and the calculator',()=>{
  const steps=[{type:'walk',from:'Start',to:'Stop A',durationSeconds:60,distanceMetres:50}];
  const priced=run([route('transit',{steps})]);
  expect(calculatePerTripCommute({modes:priced.modes}).options[1].steps).toEqual(steps);
  expect(()=>run([route('transit',{steps:'walk'})])).toThrow();
});
test('fractional fare rounds half-up after multiplier; fuel uses correct ml/metre units',()=>{
  const config=assumptions();
  config.e_hailing={baseSen:0,rateSenPerKm:1,multiplierBasisPoints:10000,pickupSeconds:0,source:'Sample'};
  config.driving={fuelMillilitresPerKm:1,fuelSenPerLitre:1000,parkingSenPerTrip:0,tollsSenPerTrip:0,source:'Sample'};
  expect(run([route('e_hailing',{distanceMetres:500}),route('driving',{distanceMetres:500})],config).modes.slice(2).map(r=>r.perTripCostSen)).toEqual([1,1]);
});
test('rounds only after a nonidentity multiplier instead of losing fractional sen early',()=>{
  const config=assumptions();
  config.e_hailing={baseSen:0,rateSenPerKm:1,multiplierBasisPoints:12500,pickupSeconds:0,source:'Sample'};
  expect(run([route('e_hailing',{distanceMetres:400})],config).modes[2].perTripCostSen).toBe(1);
});
test('unavailable routes retain reason; absent modes are missing_route',()=>{
  const result=run([{mode:'transit',status:'unavailable',reason:'missing_schedule'}]);
  expect(result.modes[1]).toEqual({mode:'transit',status:'unavailable',reason:'missing_schedule'});
  expect(result.modes[0]).toEqual({mode:'walking',status:'unavailable',reason:'missing_route'});
});
test('preserves explicitly sourced emissions without mutating inputs',()=>{
  const emissionFactor={gramsPerKm:50,source:'Synthetic factor'};
  const input={routes:[route('driving')],assumptions:assumptions()};
  input.assumptions.driving.emissionFactor=emissionFactor;
  const original=JSON.stringify(input);
  expect(priceRoutes(input).modes[3].emissionFactor).toEqual(emissionFactor);
  expect(JSON.stringify(input)).toBe(original);
  expect(run([route('transit',{transitFareSen:250})]).modes[1]).not.toHaveProperty('emissionFactor');
});
test('transit emission config does not force an invented fallback fare',()=>{
  const config={version:'factor-only',transit:{source:'Synthetic factor config',emissionFactor:{gramsPerKm:20,source:'Synthetic factor'}}};
  expect(run([route('transit',{transitFareSen:250})],config).modes[1])
    .toMatchObject({perTripCostSen:250,emissionFactor:config.transit.emissionFactor});
  expect(run([route('transit')],config).modes[1]).toMatchObject({status:'available',perTripCostSen:null});
});
test('retains provider warnings/fallback for downstream display, copying warning array',()=>{
  const warnings=['Use footpaths'];
  const priced=run([route('walking',{warnings,trafficFallback:false}),route('driving',{trafficFallback:true})]);
  expect(priced.modes[0]).toMatchObject({warnings,trafficFallback:false});
  expect(priced.modes[0].warnings).not.toBe(warnings);
  expect(priced.modes[3].trafficFallback).toBe(true);
});
test.each([{source:''},{source:42},{warnings:'text'},{warnings:[42]},{trafficFallback:'true'}])('rejects malformed provider display metadata %j',metadata=>{
  expect(()=>run([route('walking',metadata)])).toThrow();
});
test('driving fixed costs remain exact at safe limit and reject overflowing total',()=>{
  const config=assumptions();
  config.driving.parkingSenPerTrip=Number.MAX_SAFE_INTEGER;
  config.driving.tollsSenPerTrip=0;
  expect(run([route('driving',{distanceMetres:0})],config).modes[3].perTripCostSen).toBe(Number.MAX_SAFE_INTEGER);
  config.driving.tollsSenPerTrip=1;
  expect(()=>run([route('driving',{distanceMetres:0})],config)).toThrow();
});
test.each([
  null,{}, {version:''},{version:'v',e_hailing:{baseSen:0}},
  {version:'v',transit:{perTripCostSen:200,source:''}},
  {version:'v',driving:{...assumptions().driving,fuelSenPerLitre:-1}},
  {version:'v',driving:{...assumptions().driving,emissionFactor:{gramsPerKm:-1,source:'Sample'}}},
  {version:'v',e_hailing:{...assumptions().e_hailing,pickupSeconds:1.5}},
  {version:'v',e_hailing:{...assumptions().e_hailing,multiplierBasisPoints:0}},
])('rejects malformed present configuration before calculations %j',config=>expect(()=>run([],config)).toThrow());
test.each([
  [route('unknown')],[route('driving'),route('driving')],[route('driving',{distanceMetres:-1})],
  [route('transit',{transitFareSen:-1})],[{mode:'transit',status:'unavailable',reason:'guessed'}],
])('rejects malformed routes %j',routes=>expect(()=>run(routes)).toThrow());
test('rejects unsafe fare and pickup arithmetic instead of emitting imprecise values',()=>{
  const config=assumptions();
  config.e_hailing.baseSen=Number.MAX_SAFE_INTEGER;
  expect(()=>run([route('e_hailing')],config)).toThrow();
  expect(()=>run([route('e_hailing',{durationSeconds:Number.MAX_SAFE_INTEGER})])).toThrow();
});
test('e-hailing adds the time and never goes below the minimum fare',()=>{
  const published={version:'v',e_hailing:{baseSen:200,rateSenPerKm:25,rateSenPerMinute:43,minimumSen:500,multiplierBasisPoints:10000,pickupSeconds:0,source:'Sample'}};
  const fare=(distanceMetres,durationSeconds)=>run([route('e_hailing',{distanceMetres,durationSeconds})],published).modes[2].perTripCostSen;
  expect(fare(10000,1800)).toBe(1740); // 200 + 250 + 1290
  expect(fare(1600,234)).toBe(500);    // 200 + 40 + 167.7 = 407.7, below the minimum
  expect(fare(3600,468)).toBe(625);    // 200 + 90 + 335.4 = 625.4
  for (const bad of [{rateSenPerMinute:-1},{minimumSen:1.5}]) {
    expect(()=>run([],{version:'v',e_hailing:{...published.e_hailing,...bad}})).toThrow();
  }
});
test('the e-hailing estimate in the config names its source and what it leaves out',()=>{
  const {version,pricing}=require('../config/commute-assumptions.json');
  const mode=run([route('e_hailing',{distanceMetres:6400,durationSeconds:588})],{version,...pricing}).modes[2];
  expect(mode.perTripCostSen).toBe(781); // 200 + 160 + 421.4
  expect(mode.costSource).toMatch(/January 2023/);
  expect(mode.costSource).toMatch(/not included/);
});
