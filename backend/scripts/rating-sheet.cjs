'use strict';
// E8.5 (FR3.2): builds the rating sheet for the match reasons from the 10 fictional pairs and the
// saved explainMatch answers. No network, no key. Run from backend/:  node scripts/rating-sheet.cjs
const fs = require('node:fs');
const path = require('node:path');

const OUTPUT = path.join(__dirname, '..', '..', 'docs', 'research', 'ai-evaluation');
const yesNo = value => (value ? 'Yes' : 'No');
const clock = minutes => `${String(Math.floor(minutes / 60)).padStart(2, '0')}:${String(minutes % 60).padStart(2, '0')}`;
const outOfFive = value => `${value + 1} of 5`;

/** The seven answers in the words of the app's questions (strings_match.xml). */
const ROWS = [
  ['Usual sleep time', answers => clock(answers.sleep)],
  ['Keeps shared areas tidy (5 = very tidy)', answers => outOfFive(answers.cleanliness)],
  ['Likes a quiet home (5 = very quiet)', answers => outOfFive(answers.noise)],
  ['Cooks at home (5 = most days)', answers => outOfFive(answers.cooking)],
  ['Smokes', answers => yesNo(answers.smoking)],
  ['Pets', answers => yesNo(answers.pets)],
  ['Monthly Room budget', answers => `RM${answers.budget.minSen / 100} to RM${answers.budget.maxSen / 100}`],
];

function itemText(pair, {reasons, aiGenerated}) {
  return [`### Item ${pair.item}`, '', '| | Student A (you) | Student B |', '|---|---|---|',
    ...ROWS.map(([label, read]) => `| ${label} | ${read(pair.you)} | ${read(pair.other)} |`), '',
    `**Reasons shown in the app** (${aiGenerated ? 'AI-generated' : 'written by fixed rules, not AI'}):`, '', ...reasons.map(reason => `- ${reason}`), '',
    'Your rating: 1 ☐  2 ☐  3 ☐  4 ☐  5 ☐', ''].join('\n');
}

/** resultsById: item number -> the saved explainMatch result. */
function buildSheet(pairs, resultsById) {
  return `# Match reason rating sheet (E8.5, FR3.2)

Rater code (given by Aly, for example R1; **do not write your name**): ________  Date: ________

**Consent.** This is for the WIA2007 group project at Universiti Malaya. It is voluntary and you can stop at any time. We
keep only your ten ratings and the rater code: no name, matric number, email or phone (PDPA 2010). ☐ I agree to take part.

**What to do.** Imagine you are Student A. The app compared your answers with Student B's answers and shows reasons
for the result; each item says whether an AI wrote them. Both students are invented. Items 1 to 5 are in English and 6 to 10 in Malay. For each
item, rate this sentence: **"These reasons are an accurate explanation of how these two students compare."**
1 = strongly disagree, 2 = disagree, 3 = not sure, 4 = agree, 5 = strongly agree. Please answer all ten.

${pairs.map(pair => itemText(pair, resultsById.get(pair.item))).join('\n')}`;
}

function main() {
  const {pairs} = require('../functions/fixtures/match-rating-pairs.json');
  const file = path.join(OUTPUT, 'reasons.jsonl');
  const answers = fs.existsSync(file)
    ? fs.readFileSync(file, 'utf8').split(/\r?\n/).filter(Boolean).map(line => JSON.parse(line)) : [];
  const resultsById = new Map(answers.map(answer => [answer.id, answer.result]));
  if (pairs.some(pair => !resultsById.has(pair.item))) {
    console.log('Some items have no saved reasons yet. Run: node scripts/ai-evaluate.cjs reasons');
    process.exitCode = 1;
    return;
  }
  fs.writeFileSync(path.join(OUTPUT, 'match-reason-rating-sheet.md'), buildSheet(pairs, resultsById));
  const rules = answers.filter(answer => !answer.result.aiGenerated).map(answer => answer.id);
  console.log(`Sheet written. Items with rule-written reasons (not in the AI mean): ${rules.join(', ') || 'none'}`);
}

if (require.main === module) main();

module.exports = {buildSheet};
