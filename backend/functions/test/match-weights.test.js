const {weightsFromRanking,readRankings} = require('../../scripts/match-weights.cjs');
const {rankMatches} = require('../src/match');
const all=['Cleanliness','Sleep schedule','Noise level','Smoking and vaping','Pets'];
const sum=weights=>Object.values(weights).reduce((total,value)=>total+value,0);

test('first place gives 5 points and fifth place 1, scaled to 10000',()=>{
  // 15 points: 5/15, 4/15, 3/15, 2/15, 1/15. The two points lost to rounding go to the largest remainders.
  expect(weightsFromRanking([all])).toEqual({sleep:2667,cleanliness:3333,noise:2000,cooking:0,smoking:1333,pets:667,budget:0});
});
test('the sum is always 10000 and the order of the students does not matter',()=>{
  const rows=[all,['Budget match','Cooking habits','Cleanliness','Gender','Guests'],['Pets','Noise level','Sleep schedule','Budget match','Cleanliness']];
  const weights=weightsFromRanking(rows);
  expect(sum(weights)).toBe(10000);
  expect(weightsFromRanking([...rows].reverse())).toEqual(weights);
});
test('an option that the score does not use keeps its place but gets no weight',()=>{
  // Cleanliness is second here, so it has 4 points, and Pets 1.
  expect(weightsFromRanking([['Gender','Cleanliness','Guests','Same faculty or class days','Pets']]))
    .toEqual({sleep:0,cleanliness:8000,noise:0,cooking:0,smoking:0,pets:2000,budget:0});
});
test('equal remainders are settled by the fixed order of the factors',()=>{
  expect(weightsFromRanking([['Sleep schedule'],['Cleanliness'],['Noise level']])).toMatchObject({sleep:3334,cleanliness:3333,noise:3333});
});
test('the match score accepts the result',()=>{
  const config={version:'survey-test',weights:weightsFromRanking([all])};
  expect(rankMatches({subject:{id:'a',answers:{}},candidates:[],config}).weightVersion).toBe('survey-test');
});
test.each([
  ['no students',[]],
  ['an empty ranking',[[]]],
  ['a choice ranked twice',[['Pets','Pets']]],
  ['more than five choices',[[...all,'Guests']]],
  ['an unknown choice',[['Cleanlines']]],
  ['only choices that the score does not use',[['Gender','Guests']]],
])('refuses %s',(_,rows)=>{expect(()=>weightsFromRanking(rows)).toThrow(/ranking/i);});
test('reads one student per line, first choice first, and says which line is wrong',()=>{
  expect(readRankings('Cleanliness, Pets\r\n\r\nNoise level\n')).toEqual([['Cleanliness','Pets'],['Noise level']]);
  expect(()=>weightsFromRanking(readRankings('Pets\nPets,Pets'))).toThrow(/ranking 2/i);
});
