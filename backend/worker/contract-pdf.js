'use strict';
/**
 * Text of a sample agreement PDF made by scripts/build-sample-contracts.cjs: uncompressed, one "(text) Tj" a line.
 * It is not a general PDF reader. ADR-0011 allows only those samples, so any other PDF may end as "not a sample".
 */
function pdfText(bytes) {
  const source = new TextDecoder('latin1').decode(bytes);
  if (!source.startsWith('%PDF-')) return null;
  return source.split(/\r?\n/).filter(line => line.startsWith('(') && line.endsWith(') Tj'))
    .map(line => line.slice(1, -4).replace(/\\([\\()])/g, '$1')).join('\n');
}
module.exports = {pdfText};
