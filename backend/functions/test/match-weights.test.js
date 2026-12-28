const {weightsFromChoices,readChoices} = require('../../scripts/match-weights.cjs');
const {rankMatches} = require('../src/match');
const {weights,version} = require('../config/match-weights.json');
const before={sleep:2000,cleanliness:2000,noise:1000,cooking:1000,smoking:1500,pets:1500,budget:1000};
const sum=values=>Object.values(values).reduce((total,value)=>total+value,0);

test('a factor that the survey offered gets its share of the choices; the others keep their weight',()=>{
  // 6500 is left after noise, cooking and pets. Four choices: 2, 1, 1, 0.
  expect(weightsFromChoices([['Cleanliness','Budget match'],['Cleanliness','Sleep schedule']],before))
    .toEqual({sleep:1625,cleanliness:3250,noise:1000,cooking:1000,smoking:0,pets:1500,budget:1625});
});
test('neither the order of the choices nor the order of the students matters',()=>{
  const rows=[['Cleanliness','Budget match','Gender'],['Smoking and vaping','Cleanliness'],['Sleep schedule']];
  const result=weightsFromChoices(rows,before);
  expect(sum(result)).toBe(10000);
  expect(weightsFromChoices(rows.map(row=>[...row].reverse()).reverse(),before)).toEqual(result);
});
test('an option that the score does not use changes nothing',()=>{
  const plain=[['Cleanliness'],['Budget match']];
  expect(weightsFromChoices([['Gender','Cleanliness','Guests'],['Budget match','Same faculty or class days']],before))
    .toEqual(weightsFromChoices(plain,before));
});
test('points lost to rounding go to the largest remainders, then to the first factor',()=>{
  // 6500 / 3 = 2166.67 each, so two points are left.
  expect(weightsFromChoices([['Sleep schedule'],['Cleanliness'],['Smoking and vaping']],before))
    .toMatchObject({sleep:2167,cleanliness:2167,smoking:2166,budget:0});
});
test('the counts of the survey of 28 December 2026 give the weights in the config',()=>{
  // Counts only (38 UM students); the answers themselves stay out of the repository.
  const counts={'Cleanliness':34,'Smoking and vaping':21,'Budget match':20,'Sleep schedule':15,'Gender':26,'Guests':7,'Same faculty or class days':6};
  const rows=Object.entries(counts).flatMap(([choice,count])=>Array.from({length:count},()=>[choice]));
  expect(weightsFromChoices(rows,before)).toEqual(weights);
  expect(weightsFromChoices(rows,weights)).toEqual(weights); // Running it again changes nothing.
  expect(sum(weights)).toBe(10000);
  expect(rankMatches({subject:{id:'a',answers:{}},candidates:[],config:{version,weights}}).weightVersion).toBe('survey-2026-12');
});
test.each([
  ['no students',[]],
  ['an empty line',[[]]],
  ['a choice picked twice',[['Cleanliness','Cleanliness']]],
  ['an unknown choice',[['Cleanlines']]],
  ['a factor that the survey did not offer',[['Pets']]],
  ['only choices that the score does not use',[['Gender','Guests']]],
])('refuses %s',(_,rows)=>{expect(()=>weightsFromChoices(rows,before)).toThrow(/choice/i);});
test('reads one student per line and says which line is wrong',()=>{
  expect(readChoices('Cleanliness, Gender\r\n\r\nBudget match\n')).toEqual([['Cleanliness','Gender'],['Budget match']]);
  expect(()=>weightsFromChoices(readChoices('Guests\nGuests,Guests'),before)).toThrow(/line 2/i);
});
