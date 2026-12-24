'use strict';
// E8.1: the 20 sample requests are well formed and the measuring script scores them correctly.
// No live call and no key.
const {requests} = require('../fixtures/search-sample-requests.json');
const {normalizeFilters, emptyFilters, MAX_TEXT_LENGTH} = require('../src/search-request');
const {wrongFields, median} = require('../../scripts/gemini-measure.cjs');

test('there are 20 requests with unique ids and texts the search accepts', () => {
  expect(requests).toHaveLength(20);
  expect(new Set(requests.map(request => request.id)).size).toBe(20);
  for (const request of requests) {
    expect(['en', 'ms']).toContain(request.language);
    expect(['en', 'ms', 'mixed']).toContain(request.group);
    expect(request.text.length).toBeLessThanOrEqual(MAX_TEXT_LENGTH);
  }
});

test.each(requests)('expected answer $id is one the search can return', ({expected}) => {
  const rm = sen => (sen === undefined ? undefined : sen / 100);
  const {filters} = normalizeFilters({...expected,
    minBudgetRm: rm(expected.minBudgetSen), maxBudgetRm: rm(expected.maxBudgetSen)});
  expect(filters).toEqual({...emptyFilters(), ...expected});
});

test('wrongFields ignores list order and reports missing and extra filters', () => {
  const filters = {...emptyFilters(), amenities: ['wifi', 'aircon'], maxTravelMinutes: 20};
  expect(wrongFields(filters, {amenities: ['aircon', 'wifi'], maxTravelMinutes: 20})).toEqual([]);
  expect(wrongFields(filters, {amenities: ['wifi']})).toEqual(['amenities', 'maxTravelMinutes']);
});

test('median handles odd and even counts', () => {
  expect(median([3, 1, 2])).toBe(2);
  expect(median([4, 1, 3, 2])).toBe(3);
});
