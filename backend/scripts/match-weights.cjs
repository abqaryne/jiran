'use strict';
/**
 * Turns the answers to survey question F2 ("What matters most when choosing a housemate?", rank top 5) into Match weights
 * (assumption #9). A proposal: Aaron and Aly approve the method and the result. It only prints; nothing is changed.
 * Usage: node backend/scripts/match-weights.cjs <file>
 * The file has one student per line: the choices as SURVEY.md writes them, first choice first, separated by commas.
 */
const FACTOR_OF = {'Sleep schedule': 'sleep', 'Cleanliness': 'cleanliness', 'Noise level': 'noise', 'Cooking habits': 'cooking',
  'Smoking and vaping': 'smoking', 'Pets': 'pets', 'Budget match': 'budget'};
const NOT_SCORED = ['Same faculty or class days', 'Gender', 'Guests']; // In the question, not in the score.
const FACTORS = Object.values(FACTOR_OF);
const PLACES = 5, TOTAL = 10000;

const readRankings = text => text.split(/\r?\n/).filter(line => line.trim())
  .map(line => line.split(',').map(choice => choice.trim()));

/** 5 points for first place down to 1 for fifth; each factor's share of the points, in basis points that sum to 10000. */
function weightsFromRanking(rows) {
  if (!rows.length) throw new Error('There is no ranking');
  const points = Object.fromEntries(FACTORS.map(factor => [factor, 0]));
  rows.forEach((choices, row) => {
    const known = choices.every(choice => Object.hasOwn(FACTOR_OF, choice) || NOT_SCORED.includes(choice));
    if (!choices.length || choices.length > PLACES || new Set(choices).size !== choices.length || !known) {
      throw new Error(`Ranking ${row + 1} needs one to five different choices, written as in SURVEY.md`);
    }
    choices.forEach((choice, place) => { if (Object.hasOwn(FACTOR_OF, choice)) points[FACTOR_OF[choice]] += PLACES - place; });
  });
  const sum = FACTORS.reduce((total, factor) => total + points[factor], 0);
  if (!sum) throw new Error('No ranking names a factor of the score');
  const weights = Object.fromEntries(FACTORS.map(factor => [factor, Math.floor(points[factor] * TOTAL / sum)]));
  // Largest remainder; a tie goes to the factor that comes first (the sort is stable).
  const left = TOTAL - FACTORS.reduce((total, factor) => total + weights[factor], 0);
  [...FACTORS].sort((a, b) => points[b] * TOTAL % sum - points[a] * TOTAL % sum).slice(0, left).forEach(factor => { weights[factor]++; });
  return weights;
}

if (require.main === module) {
  if (!process.argv[2]) { console.error('Usage: match-weights.cjs <file>'); process.exit(1); }
  const rows = readRankings(require('node:fs').readFileSync(process.argv[2], 'utf8'));
  console.log(JSON.stringify({students: rows.length, weights: weightsFromRanking(rows)}, null, 2));
}
module.exports = {weightsFromRanking, readRankings};
