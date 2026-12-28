'use strict';
/**
 * Turns the answers to survey question F2 ("What matters MOST when choosing housemates? Pick top 3") into Match weights
 * (assumption #9). The survey recorded no order, so every choice counts once. Noise level, cooking and pets were not
 * options: nobody could choose them, so they keep the weight they have. It only prints; nothing is changed.
 * Usage: node backend/scripts/match-weights.cjs <file>
 * The file has one student per line: the choices, separated by commas, in any order.
 */
const FACTOR_OF = {'Sleep schedule': 'sleep', 'Cleanliness': 'cleanliness', 'Smoking and vaping': 'smoking', 'Budget match': 'budget'};
const NOT_SCORED = ['Same faculty or class days', 'Gender', 'Guests']; // In the question, not in the score.
const ASKED = Object.values(FACTOR_OF);
const TOTAL = 10000;

const readChoices = text => text.split(/\r?\n/).filter(line => line.trim())
  .map(line => line.split(',').map(choice => choice.trim()));

/** Each asked factor's share of the choices, in basis points; together with the factors not asked they sum to 10000. */
function weightsFromChoices(rows, current) {
  if (!rows.length) throw new Error('There are no choices');
  const count = Object.fromEntries(ASKED.map(factor => [factor, 0]));
  rows.forEach((choices, row) => {
    const known = choices.every(choice => Object.hasOwn(FACTOR_OF, choice) || NOT_SCORED.includes(choice));
    if (!choices.length || new Set(choices).size !== choices.length || !known) {
      throw new Error(`Line ${row + 1} needs different choices, written as in the survey`);
    }
    choices.forEach(choice => { if (Object.hasOwn(FACTOR_OF, choice)) count[FACTOR_OF[choice]]++; });
  });
  const sum = ASKED.reduce((total, factor) => total + count[factor], 0);
  if (!sum) throw new Error('No choice names a factor of the score');
  const kept = Object.keys(current).filter(factor => !ASKED.includes(factor)).reduce((total, factor) => total + current[factor], 0);
  const share = TOTAL - kept;
  const weights = {...current};
  for (const factor of ASKED) weights[factor] = Math.floor(count[factor] * share / sum);
  // Largest remainder; a tie goes to the factor that comes first (the sort is stable).
  const left = share - ASKED.reduce((total, factor) => total + weights[factor], 0);
  [...ASKED].sort((a, b) => count[b] * share % sum - count[a] * share % sum).slice(0, left).forEach(factor => { weights[factor]++; });
  return weights;
}

if (require.main === module) {
  if (!process.argv[2]) { console.error('Usage: match-weights.cjs <file>'); process.exit(1); }
  const rows = readChoices(require('node:fs').readFileSync(process.argv[2], 'utf8'));
  const {weights} = require('../functions/config/match-weights.json');
  console.log(JSON.stringify({students: rows.length, weights: weightsFromChoices(rows, weights)}, null, 2));
}
module.exports = {weightsFromChoices, readChoices};
