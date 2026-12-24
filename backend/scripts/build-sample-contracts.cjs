'use strict';
/** Writes one PDF for each fictional sample agreement. Run after changing a sample: node scripts/build-sample-contracts.cjs */
const fs = require('node:fs');
const path = require('node:path');

const WIDTH = 95, MAX_LINES = 60; // Characters a line and lines on one A4 page at 10 pt.

function wrap(line) {
  const lines = [''];
  for (const word of line.split(' ')) {
    const last = lines.at(-1);
    if (last && last.length + 1 + word.length > WIDTH) lines.push(word);
    else lines[lines.length - 1] = last ? `${last} ${word}` : word;
  }
  return lines;
}
/** One page, Helvetica, uncompressed, one "(text) Tj" a line: the form that backend/worker/contract-pdf.js reads. */
function buildPdf(text) {
  if (/[^\n\x20-\x7e]/.test(text)) throw new Error('Plain ASCII only');
  const lines = text.trim().split('\n').flatMap(wrap);
  if (lines.length > MAX_LINES) throw new Error('Does not fit on one page');
  const content = ['BT', '/F1 10 Tf', '13 TL', '50 790 Td',
    ...lines.flatMap(line => line ? [`(${line.replace(/[\\()]/g, '\\$&')}) Tj`, 'T*'] : ['T*']), 'ET'].join('\n');
  const objects = ['<< /Type /Catalog /Pages 2 0 R >>', '<< /Type /Pages /Kids [3 0 R] /Count 1 >>',
    '<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Contents 5 0 R /Resources << /Font << /F1 4 0 R >> >> >>',
    '<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>', `<< /Length ${content.length} >>\nstream\n${content}\nendstream`];
  let pdf = '%PDF-1.4\n';
  const offsets = objects.map((object, index) => {
    const offset = pdf.length;
    pdf += `${index + 1} 0 obj\n${object}\nendobj\n`;
    return `${String(offset).padStart(10, '0')} 00000 n \n`;
  });
  return `${pdf}xref\n0 6\n0000000000 65535 f \n${offsets.join('')}trailer\n<< /Size 6 /Root 1 0 R >>\nstartxref\n${pdf.length}\n%%EOF\n`;
}
if (require.main === module) {
  const folder = path.join(__dirname, '../functions/fixtures/contracts');
  for (const name of fs.readdirSync(folder).filter(file => /^agreement-\d+\.txt$/.test(file))) {
    fs.writeFileSync(path.join(folder, name.replace('.txt', '.pdf')), buildPdf(fs.readFileSync(path.join(folder, name), 'utf8').replace(/\r\n/g, '\n')), 'latin1');
  }
}
module.exports = {buildPdf};
