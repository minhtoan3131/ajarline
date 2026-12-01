#!/usr/bin/env node
// Compares two evaluation reports (the JSON files that the evaluation runner writes).
//
// Usage:
//   node scripts/eval-compare.mjs candidate <baseline.json> <candidate.json>
//   node scripts/eval-compare.mjs score <first.json> <second.json>
//
// candidate: the reports must have the same input. Only the config may differ.
//            It prints the config values that differ and the score changes.
// score:     the reports must have the same input, except the commit and the config.
//            It says whether the scores are equal.
//
// Exit codes: 0 done (score: the scores are equal), 1 the inputs differ,
//             2 a file or an argument is wrong, 3 score: the scores differ.

import { readFile } from 'node:fs/promises'
import { pathToFileURL } from 'node:url'

const EXIT_INPUT_DIFFERS = 1
const EXIT_WRONG_FILE = 2
const EXIT_SCORES_DIFFER = 3

const USAGE = [
  'Usage:',
  '  node scripts/eval-compare.mjs candidate <baseline.json> <candidate.json>',
  '  node scripts/eval-compare.mjs score <first.json> <second.json>',
]

const CANDIDATE_IGNORED = ['configVersion', 'configChanges']
const SCORE_IGNORED = ['sourceCommit', 'configVersion', 'configChanges']

const COUNTS = new Set(['cases', 'excluded', 'unjudged', 'orderingViolations'])
const METRICS = ['cases', 'excluded', 'ndcg', 'recall', 'mrr', 'unjudged', 'orderingViolations', 'nonEmptyRate']
const CASE_METRICS = ['excluded', 'ndcg', 'recall', 'mrr', 'unjudged', 'nonEmptyOnNoResult']
const REPORT_LISTS = ['byFamily', 'overall', 'orderingViolations', 'degradedCases']

export class CompareError extends Error {
  constructor(message, exitCode) {
    super(message)
    this.exitCode = exitCode
  }
}

/** Reads the text of a report and checks that the blocks this script needs are there. */
export function parseReport(text, name) {
  let report
  try {
    report = JSON.parse(text)
  } catch {
    throw new CompareError(`${name} is not valid JSON.`, EXIT_WRONG_FILE)
  }
  if (report === null || typeof report !== 'object' || Array.isArray(report)) {
    throw new CompareError(`${name} is not an evaluation report.`, EXIT_WRONG_FILE)
  }
  if (report.input === null || typeof report.input !== 'object') {
    throw new CompareError(`${name} has no input block.`, EXIT_WRONG_FILE)
  }
  for (const block of REPORT_LISTS) {
    if (!Array.isArray(report[block])) {
      throw new CompareError(`${name} has no ${block} block.`, EXIT_WRONG_FILE)
    }
  }
  return report
}

// A report from before the split existed ran every case and changed no config value.
function inputOf(report) {
  return { split: 'ALL', configChanges: [], ...report.input }
}

// The same text for the same value, whatever the order of the keys.
function canonical(value) {
  if (Array.isArray(value)) {
    return `[${value.map(canonical).join(',')}]`
  }
  if (value !== null && typeof value === 'object') {
    const keys = Object.keys(value).sort()
    return `{${keys.map((key) => `${JSON.stringify(key)}:${canonical(value[key])}`).join(',')}}`
  }
  return JSON.stringify(value)
}

/** The input fields that differ, leaving out the fields in `ignored`. */
export function inputDifferences(first, second, ignored) {
  const left = inputOf(first)
  const right = inputOf(second)
  const fields = [...new Set([...Object.keys(left), ...Object.keys(right)])]
    .filter((field) => !ignored.includes(field))
    .sort()
  return fields
    .filter((field) => canonical(left[field]) !== canonical(right[field]))
    .map((field) => ({ field, first: canonical(left[field]), second: canonical(right[field]) }))
}

/** The config values whose value is not the same in the two runs. */
export function configDifferences(first, second) {
  const left = new Map(inputOf(first).configChanges.map((change) => [change.field, change]))
  const right = new Map(inputOf(second).configChanges.map((change) => [change.field, change]))
  const fields = [...new Set([...left.keys(), ...right.keys()])].sort()
  const differences = []
  for (const field of fields) {
    // A value that is not in configChanges still has the value of the built-in set.
    const builtIn = (left.get(field) ?? right.get(field)).from
    const before = left.has(field) ? left.get(field).to : builtIn
    const after = right.has(field) ? right.get(field).to : builtIn
    if (before !== after) {
      differences.push({ field, before, after })
    }
  }
  return differences
}

function indexScores(report) {
  const rows = new Map()
  for (const item of report.byFamily) {
    rows.set(`${item.family}|${item.policy}`,
      { scope: item.family, policy: item.policy, summary: item.summary ?? {} })
  }
  for (const item of report.overall) {
    rows.set(`all|${item.policy}`, { scope: 'all', policy: item.policy, summary: item.summary ?? {} })
  }
  return rows
}

/** The numbers that differ, one entry for each number of each family and policy. */
export function scoreDifferences(first, second) {
  const left = indexScores(first)
  const right = indexScores(second)
  const keys = [...new Set([...left.keys(), ...right.keys()])]
  const changes = []
  for (const key of keys) {
    const row = left.get(key) ?? right.get(key)
    for (const metric of METRICS) {
      const before = left.get(key)?.summary[metric] ?? null
      const after = right.get(key)?.summary[metric] ?? null
      if (before !== after) {
        changes.push({ scope: row.scope, policy: row.policy, metric, before, after })
      }
    }
  }
  const changedRows = new Set(changes.map((change) => `${change.scope}|${change.policy}`)).size
  return { changes, rows: keys.length, changedRows }
}

// The entries that are only in one list, and the entries that are in both with other details.
function listDifferences(first, second, keyOf, detailOf) {
  const left = new Map(first.map((item) => [keyOf(item), detailOf(item)]))
  const right = new Map(second.map((item) => [keyOf(item), detailOf(item)]))
  const keys = [...new Set([...left.keys(), ...right.keys()])].sort()
  const result = { onlyFirst: [], onlySecond: [], changed: [] }
  for (const key of keys) {
    if (!right.has(key)) {
      result.onlyFirst.push(`${key} ${left.get(key)}`)
    } else if (!left.has(key)) {
      result.onlySecond.push(`${key} ${right.get(key)}`)
    } else if (left.get(key) !== right.get(key)) {
      result.changed.push(`${key} ${left.get(key)} -> ${right.get(key)}`)
    }
  }
  return result
}

function violationDifferences(first, second) {
  return listDifferences(first.orderingViolations, second.orderingViolations,
    (item) => `${item.caseId} ${item.policy}`, (item) => `before=${item.before} after=${item.after}`)
}

function degradedDifferences(first, second) {
  return listDifferences(first.degradedCases, second.degradedCases,
    (item) => `${item.caseId} ${item.policy}`, (item) => `reason=${item.reason}`)
}

function isEmpty(difference) {
  return difference.onlyFirst.length + difference.onlySecond.length + difference.changed.length === 0
}

/**
 * The numbers that differ, one entry for each number of each case and policy.
 * It is null when a report has no `cases` block (a report from before the scores of the cases).
 */
export function caseDifferences(first, second) {
  if (!Array.isArray(first.cases) || !Array.isArray(second.cases)) {
    return null
  }
  const left = new Map(first.cases.map((item) => [`${item.caseId} ${item.policy}`, item]))
  const right = new Map(second.cases.map((item) => [`${item.caseId} ${item.policy}`, item]))
  const keys = [...new Set([...left.keys(), ...right.keys()])].sort()
  const changes = []
  let lower = 0
  let higher = 0
  for (const key of keys) {
    const row = left.get(key) ?? right.get(key)
    for (const metric of CASE_METRICS) {
      const before = left.get(key)?.[metric] ?? null
      const after = right.get(key)?.[metric] ?? null
      if (before === after) {
        continue
      }
      changes.push({ caseId: row.caseId, family: row.family, policy: row.policy, metric, before, after })
      if (metric === 'ndcg' && typeof before === 'number' && typeof after === 'number') {
        if (after < before) {
          lower += 1
        } else {
          higher += 1
        }
      }
    }
  }
  const changedRows = new Set(changes.map((change) => `${change.caseId} ${change.policy}`)).size
  return { changes, rows: keys.length, changedRows, lower, higher }
}

function showNumber(metric, value) {
  if (value === null || value === undefined) {
    return 'n/a'
  }
  if (typeof value === 'boolean') {
    return String(value)
  }
  return COUNTS.has(metric) ? String(value) : value.toFixed(4)
}

function showDelta(metric, before, after) {
  if (typeof before !== 'number' || typeof after !== 'number') {
    return 'n/a'
  }
  const change = after - before
  const text = COUNTS.has(metric) ? String(change) : change.toFixed(4)
  return change > 0 ? `+${text}` : text
}

function table(headers, rows) {
  return [
    `| ${headers.join(' | ')} |`,
    `| ${headers.map(() => '---').join(' | ')} |`,
    ...rows.map((row) => `| ${row.join(' | ')} |`),
  ]
}

function listSection(title, difference, firstName, secondName) {
  const lines = [`## ${title}`, '']
  if (isEmpty(difference)) {
    return [...lines, 'No difference.', '']
  }
  difference.onlyFirst.forEach((entry) => lines.push(`- only in ${firstName}: ${entry}`))
  difference.onlySecond.forEach((entry) => lines.push(`- only in ${secondName}: ${entry}`))
  difference.changed.forEach((entry) => lines.push(`- changed: ${entry}`))
  return [...lines, '']
}

function scoreSection(scores, firstName, secondName) {
  const lines = ['## Score changes', '']
  if (scores.changes.length === 0) {
    return [...lines, `No score changes in ${scores.rows} rows (family x policy).`, '']
  }
  const rows = scores.changes.map((change) => [change.scope, change.policy, change.metric,
    showNumber(change.metric, change.before), showNumber(change.metric, change.after),
    showDelta(change.metric, change.before, change.after)])
  return [
    ...lines,
    `Rows with a change: ${scores.changedRows} of ${scores.rows} (family x policy).`,
    '',
    ...table(['Scope', 'Policy', 'Number', firstName, secondName, 'Change'], rows),
    '',
  ]
}

function caseSection(cases, firstName, secondName) {
  const lines = ['## Case changes', '']
  if (cases === null) {
    return [...lines, 'Not compared: a report has no cases block.', '']
  }
  if (cases.changes.length === 0) {
    return [...lines, `No score changes in ${cases.rows} rows (case x policy).`, '']
  }
  const rows = cases.changes.map((change) => [change.caseId, change.family, change.policy,
    change.metric, showNumber(change.metric, change.before), showNumber(change.metric, change.after),
    showDelta(change.metric, change.before, change.after)])
  return [
    ...lines,
    `Rows with a change: ${cases.changedRows} of ${cases.rows} (case x policy).`,
    `Lower nDCG: ${cases.lower}. Higher nDCG: ${cases.higher}.`,
    '',
    ...table(['Case', 'Family', 'Policy', 'Number', firstName, secondName, 'Change'], rows),
    '',
  ]
}

function rejectInput(differences) {
  return {
    code: EXIT_INPUT_DIFFERS,
    out: [],
    err: [
      'eval-compare: the reports do not have the same input, so the scores cannot be compared.',
      ...differences.map((item) => `- ${item.field}: first ${item.first}, second ${item.second}`),
    ],
  }
}

/** A candidate run against the baseline run (the same input, another config). */
export function compareCandidate(baseline, candidate) {
  const differences = inputDifferences(baseline, candidate, CANDIDATE_IGNORED)
  if (differences.length > 0) {
    return rejectInput(differences)
  }
  const config = configDifferences(baseline, candidate)
  const lines = [
    '# Candidate against baseline',
    '',
    `Baseline config: ${baseline.input.configVersion}. Candidate config: ${candidate.input.configVersion}.`,
    `Split: ${inputOf(candidate).split}. Cases: ${candidate.input.caseCount}.`,
    '',
    '## Config values that differ',
    '',
  ]
  if (config.length === 0) {
    lines.push('No config value differs.')
  } else {
    lines.push(...table(['Value', 'Baseline', 'Candidate'],
      config.map((item) => [item.field, item.before, item.after])))
  }
  lines.push('',
    ...scoreSection(scoreDifferences(baseline, candidate), 'Baseline', 'Candidate'),
    ...caseSection(caseDifferences(baseline, candidate), 'Baseline', 'Candidate'),
    ...listSection('Ordering violations', violationDifferences(baseline, candidate),
      'baseline', 'candidate'),
    ...listSection('Degraded cases', degradedDifferences(baseline, candidate),
      'baseline', 'candidate'))
  return { code: 0, out: lines, err: [] }
}

/** Two runs that must give the same scores, for example the candidate and the built-in set. */
export function compareScores(first, second) {
  const differences = inputDifferences(first, second, SCORE_IGNORED)
  if (differences.length > 0) {
    return rejectInput(differences)
  }
  const scores = scoreDifferences(first, second)
  const violations = violationDifferences(first, second)
  const degraded = degradedDifferences(first, second)
  const cases = caseDifferences(first, second)
  if (scores.changes.length === 0 && isEmpty(violations) && isEmpty(degraded)
    && (cases === null || cases.changes.length === 0)) {
    return {
      code: 0,
      out: cases === null
        ? ['The scores are equal.', 'The cases are not compared: a report has no cases block.']
        : ['The scores are equal.'],
      err: [],
    }
  }
  return {
    code: EXIT_SCORES_DIFFER,
    out: [
      'The scores differ.',
      '',
      ...scoreSection(scores, 'First', 'Second'),
      ...caseSection(cases, 'First', 'Second'),
      ...listSection('Ordering violations', violations, 'first', 'second'),
      ...listSection('Degraded cases', degraded, 'first', 'second'),
    ],
    err: [],
  }
}

async function load(path, readText) {
  let text
  try {
    text = await readText(path)
  } catch {
    throw new CompareError(`${path} cannot be read.`, EXIT_WRONG_FILE)
  }
  return parseReport(text, path)
}

/** Runs the command and returns what to print and the exit code. */
export async function run(args, readText = (path) => readFile(path, 'utf8')) {
  const [mode, firstPath, secondPath, ...extra] = args
  if (!['candidate', 'score'].includes(mode) || !firstPath || !secondPath || extra.length > 0) {
    return { code: EXIT_WRONG_FILE, out: [], err: USAGE }
  }
  try {
    const first = await load(firstPath, readText)
    const second = await load(secondPath, readText)
    return mode === 'candidate' ? compareCandidate(first, second) : compareScores(first, second)
  } catch (failure) {
    if (failure instanceof CompareError) {
      return { code: failure.exitCode, out: [], err: [`eval-compare: ${failure.message}`] }
    }
    throw failure
  }
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  const result = await run(process.argv.slice(2))
  result.out.forEach((line) => console.log(line))
  result.err.forEach((line) => console.error(line))
  process.exitCode = result.code
}
