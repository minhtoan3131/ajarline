import assert from 'node:assert/strict'
import { test } from 'node:test'

import { CompareError, compareCandidate, compareScores, parseReport, run } from './eval-compare.mjs'

function summary(overrides = {}) {
  return {
    cases: 10, excluded: 0, ndcg: 0.5, recall: 0.6, mrr: 0.4,
    unjudged: 0, orderingViolations: 0, nonEmptyRate: null, ...overrides,
  }
}

function row(caseId, policy, overrides = {}) {
  return {
    caseId, family: 'EXACT', policy, excluded: false, reason: null,
    ndcg: 0.8, recall: 1, mrr: 0.5, unjudged: 0, nonEmptyOnNoResult: null, ...overrides,
  }
}

function report({
  input = {}, byFamily, overall, cases = [], orderingViolations = [], degradedCases = [],
} = {}) {
  return {
    input: {
      caseCount: 10, configChanges: [], configVersion: 'm1-uncalibrated-5',
      corpusChecksum: 'abc', datasetRevision: 1, entities: 100, modelRevision: 'rev',
      policies: ['S0', 'S1'], publicItems: 72, semanticReady: 100, sourceCommit: 'commit-1',
      split: 'ALL', vocabularyVersion: 1, ...input,
    },
    byFamily: byFamily ?? [{ family: 'EXACT', policy: 'S1', summary: summary() }],
    overall: overall ?? [{ policy: 'S1', summary: summary() }],
    cases,
    orderingViolations,
    degradedCases,
    repeatCheck: 'NOT_RUN',
    warnings: [],
    runInfo: {},
  }
}

function text(result) {
  return result.out.join('\n')
}

test('candidate: says no change when the scores are the same', () => {
  const result = compareCandidate(report(), report({ input: { configVersion: 'm1-cand-a-1' } }))

  assert.equal(result.code, 0)
  assert.match(text(result), /No score changes in 2 rows/)
})

test('candidate: shows the number that changed and by how much', () => {
  const changed = report({
    byFamily: [{ family: 'EXACT', policy: 'S1', summary: summary({ ndcg: 0.6 }) }],
  })

  const result = compareCandidate(report(), changed)

  assert.equal(result.code, 0)
  assert.match(text(result), /\| EXACT \| S1 \| ndcg \| 0\.5000 \| 0\.6000 \| \+0\.1000 \|/)
  assert.match(text(result), /Rows with a change: 1 of 2/)
})

test('candidate: shows n/a when a number exists on one side only', () => {
  const changed = report({
    overall: [{ policy: 'S1', summary: summary({ nonEmptyRate: 0.25 }) }],
  })

  const result = compareCandidate(report(), changed)

  assert.match(text(result), /\| all \| S1 \| nonEmptyRate \| n\/a \| 0\.2500 \| n\/a \|/)
})

test('candidate: lists the config values that differ, from the built-in value', () => {
  const candidate = report({
    input: {
      configVersion: 'm1-cand-rrf-1',
      configChanges: [{ field: 'rrfK', from: '60', to: '40' }],
    },
  })

  const result = compareCandidate(report(), candidate)

  assert.match(text(result), /\| rrfK \| 60 \| 40 \|/)
})

test('candidate: compares two candidates by the value each of them uses', () => {
  const baseline = report({
    input: {
      configVersion: 'm1-cand-a-1',
      configChanges: [{ field: 'rrfK', from: '60', to: '40' }],
    },
  })
  const candidate = report({
    input: {
      configVersion: 'm1-cand-a-2',
      configChanges: [
        { field: 'rrfK', from: '60', to: '40' },
        { field: 'combinedThreshold', from: '0.5', to: '0.55' },
      ],
    },
  })

  const result = compareCandidate(baseline, candidate)

  assert.match(text(result), /\| combinedThreshold \| 0\.5 \| 0\.55 \|/)
  assert.doesNotMatch(text(result), /\| rrfK \|/)
})

test('candidate: lists the cases whose numbers changed and counts the lower nDCG', () => {
  const baseline = report({
    cases: [row('case-1', 'S1'), row('case-2', 'S1'), row('case-3', 'S1')],
  })
  const candidate = report({
    cases: [
      row('case-1', 'S1', { ndcg: 0.6 }),
      row('case-2', 'S1'),
      row('case-3', 'S1', { ndcg: 0.9 }),
    ],
  })

  const result = compareCandidate(baseline, candidate)

  assert.match(text(result), /\| case-1 \| EXACT \| S1 \| ndcg \| 0\.8000 \| 0\.6000 \| -0\.2000 \|/)
  assert.match(text(result), /\| case-3 \| EXACT \| S1 \| ndcg \| 0\.8000 \| 0\.9000 \| \+0\.1000 \|/)
  assert.doesNotMatch(text(result), /case-2/)
  assert.match(text(result), /Rows with a change: 2 of 3 \(case x policy\)/)
  assert.match(text(result), /Lower nDCG: 1\. Higher nDCG: 1\./)
})

test('candidate: shows a case that is excluded in one report and scored in the other', () => {
  const baseline = report({ cases: [row('case-1', 'S5')] })
  const candidate = report({
    cases: [row('case-1', 'S5', {
      excluded: true, reason: 'Degraded', ndcg: null, recall: null, mrr: null, unjudged: null,
    })],
  })

  const result = compareCandidate(baseline, candidate)

  assert.match(text(result), /\| case-1 \| EXACT \| S5 \| excluded \| false \| true \| n\/a \|/)
  assert.match(text(result), /\| case-1 \| EXACT \| S5 \| ndcg \| 0\.8000 \| n\/a \| n\/a \|/)
})

test('candidate: says the cases are not compared when a report has no cases', () => {
  const old = report()
  delete old.cases

  const result = compareCandidate(old, report({ cases: [row('case-1', 'S1')] }))

  assert.equal(result.code, 0)
  assert.match(text(result), /Not compared: a report has no cases block\./)
})

test('candidate: lists the ordering violations that appear and disappear', () => {
  const baseline = report({
    orderingViolations: [{ caseId: 'case-1', policy: 'S1', before: 'a', after: 'b' }],
  })
  const candidate = report({
    orderingViolations: [{ caseId: 'case-2', policy: 'S4', before: 'c', after: 'd' }],
  })

  const result = compareCandidate(baseline, candidate)

  assert.match(text(result), /only in baseline: case-1 S1 before=a after=b/)
  assert.match(text(result), /only in candidate: case-2 S4 before=c after=d/)
})

test('candidate: refuses reports that differ in the commit', () => {
  const result = compareCandidate(report(), report({ input: { sourceCommit: 'commit-2' } }))

  assert.equal(result.code, 1)
  assert.match(result.err.join('\n'), /sourceCommit/)
  assert.deepEqual(result.out, [])
})

test('candidate: refuses reports that differ in the split or the dataset', () => {
  const result = compareCandidate(report(),
    report({ input: { split: 'TUNE', datasetRevision: 2 } }))

  assert.equal(result.code, 1)
  assert.match(result.err.join('\n'), /datasetRevision/)
  assert.match(result.err.join('\n'), /split/)
})

test('candidate: treats a report from before the split as split ALL with no config change', () => {
  const old = report()
  delete old.input.split
  delete old.input.configChanges

  const result = compareCandidate(old, report({ input: { configVersion: 'm1-cand-a-1' } }))

  assert.equal(result.code, 0)
})

test('score: says equal when only the commit and the config differ', () => {
  const other = report({
    input: {
      sourceCommit: 'commit-2', configVersion: 'm1-1',
      configChanges: [{ field: 'rrfK', from: '60', to: '40' }],
    },
  })

  const result = compareScores(report(), other)

  assert.equal(result.code, 0)
  assert.deepEqual(result.out, ['The scores are equal.'])
})

test('score: refuses reports that differ in any other input', () => {
  const result = compareScores(report(), report({ input: { corpusChecksum: 'xyz' } }))

  assert.equal(result.code, 1)
  assert.match(result.err.join('\n'), /corpusChecksum/)
})

test('score: lists where the scores differ', () => {
  const other = report({
    byFamily: [{ family: 'EXACT', policy: 'S1', summary: summary({ mrr: 0.3 }) }],
    degradedCases: [{ caseId: 'case-9', policy: 'S2', reason: 'no embedding' }],
  })

  const result = compareScores(report(), other)

  assert.equal(result.code, 3)
  assert.match(text(result), /The scores differ\./)
  assert.match(text(result), /\| EXACT \| S1 \| mrr \| 0\.4000 \| 0\.3000 \| -0\.1000 \|/)
  assert.match(text(result), /only in second: case-9 S2 reason=no embedding/)
})

test('score: differs when only the score of a case differs', () => {
  const first = report({ cases: [row('case-1', 'S1')] })
  const second = report({ cases: [row('case-1', 'S1', { mrr: 0.25 })] })

  const result = compareScores(first, second)

  assert.equal(result.code, 3)
  assert.match(text(result), /\| case-1 \| EXACT \| S1 \| mrr \| 0\.5000 \| 0\.2500 \| -0\.2500 \|/)
})

test('score: says equal and that the cases were not compared when a report has no cases', () => {
  const old = report()
  delete old.cases

  const result = compareScores(old, report({ cases: [row('case-1', 'S1')] }))

  assert.equal(result.code, 0)
  assert.deepEqual(result.out, [
    'The scores are equal.',
    'The cases are not compared: a report has no cases block.',
  ])
})

test('parseReport: refuses a text that is not a report', () => {
  assert.throws(() => parseReport('not json', 'a.json'),
    (failure) => failure instanceof CompareError && failure.exitCode === 2)
  assert.throws(() => parseReport('{"input":{}}', 'a.json'),
    (failure) => failure instanceof CompareError && /byFamily/.test(failure.message))
  assert.throws(() => parseReport('[]', 'a.json'),
    (failure) => failure instanceof CompareError && failure.exitCode === 2)
})

test('run: gives the usage for a wrong command', async () => {
  const result = await run(['compare', 'a.json'])

  assert.equal(result.code, 2)
  assert.match(result.err.join('\n'), /Usage/)
})

test('run: reports a file that cannot be read', async () => {
  const result = await run(['score', 'a.json', 'b.json'], async () => {
    throw new Error('missing')
  })

  assert.equal(result.code, 2)
  assert.match(result.err.join('\n'), /a\.json cannot be read/)
})

test('run: reads the two files and compares them', async () => {
  const files = { 'a.json': JSON.stringify(report()), 'b.json': JSON.stringify(report()) }

  const result = await run(['score', 'a.json', 'b.json'], async (path) => files[path])

  assert.equal(result.code, 0)
})
