#!/usr/bin/env node
/**
 * Minimal GitHub Issue helper for the campus-course-selection project.
 *
 * Why this exists:
 *  - The team keeps API contracts + project notes in GitHub Issues.
 *  - Every commit must update those issues; this script makes that repeatable.
 *  - Credentials come from Git Credential Manager; no token is stored in the repo
 *    and no token is ever printed (override with GITHUB_TOKEN if needed).
 *
 * Usage:
 *   node scripts/github/issue.mjs list [--labels api-doc,backend] [--state open|closed|all] [--limit 30]
 *   node scripts/github/issue.mjs view <number> [--json]
 *   node scripts/github/issue.mjs create --title "..." --body-file <file.md> [--labels api-doc,backend]
 *   node scripts/github/issue.mjs edit <number> [--title "..."] [--body-file <file.md>] [--labels a,b] [--state open|closed]
 *   node scripts/github/issue.mjs comment <number> --body-file <file.md>
 *   node scripts/github/issue.mjs close <number>
 *   node scripts/github/issue.mjs reopen <number>
 *
 * Notes:
 *  - `--labels` on `edit` replaces the full label set; include existing labels you want to keep.
 *  - Target repo defaults to zheng-sijin/campus-course-selection; override with --repo or GITHUB_REPO.
 */
import { execFileSync } from 'node:child_process'
import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'

const DEFAULT_REPO = process.env.GITHUB_REPO || 'zheng-sijin/campus-course-selection'
const API = 'https://api.github.com'

function fail(message, code = 1) {
  console.error(`ERROR: ${message}`)
  process.exit(code)
}

function getToken() {
  if (process.env.GITHUB_TOKEN) {
    return process.env.GITHUB_TOKEN.trim()
  }
  let raw
  try {
    raw = execFileSync('git', ['credential', 'fill'], {
      input: 'protocol=https\nhost=github.com\n\n',
      encoding: 'utf8',
      env: { ...process.env, GIT_TERMINAL_PROMPT: '0' },
      windowsHide: true
    })
  } catch (error) {
    fail(
      'Could not read GitHub credentials from Git Credential Manager. ' +
        'Run `git credential-manager github list` and re-authorize if needed.'
    )
  }
  const line = raw.split(/\r?\n/).find((item) => item.startsWith('password='))
  const token = line ? line.slice('password='.length).trim() : ''
  if (!token) {
    fail('Git Credential Manager returned no token for github.com. Re-authorize GitHub first.')
  }
  return token
}

async function api(method, path, body) {
  const headers = {
    Authorization: `Bearer ${getToken()}`,
    'User-Agent': 'campus-selection-agent',
    Accept: 'application/vnd.github+json',
    'X-GitHub-Api-Version': '2022-11-28'
  }
  const init = { method, headers }
  if (body !== undefined) {
    headers['Content-Type'] = 'application/json; charset=utf-8'
    init.body = JSON.stringify(body)
  }
  let response
  try {
    response = await fetch(`${API}${path}`, init)
  } catch (error) {
    fail(`GitHub API request failed (${method} ${path}): ${error.message}`)
  }
  const text = await response.text()
  let data
  try {
    data = text ? JSON.parse(text) : null
  } catch {
    data = text
  }
  if (!response.ok) {
    fail(
      `${method} ${path} -> HTTP ${response.status}: ` +
        (typeof data === 'string' ? data : JSON.stringify(data))
    )
  }
  return data
}

function parse(argv) {
  const positional = []
  const flags = {}
  for (let i = 0; i < argv.length; i += 1) {
    const item = argv[i]
    if (item.startsWith('--')) {
      const key = item.slice(2)
      const next = argv[i + 1]
      if (next === undefined || next.startsWith('--')) {
        flags[key] = true
      } else {
        flags[key] = next
        i += 1
      }
    } else {
      positional.push(item)
    }
  }
  return { positional, flags }
}

function readBody(flags, required = true) {
  if (flags['body-file']) {
    const file = resolve(String(flags['body-file']))
    try {
      return readFileSync(file, 'utf8')
    } catch (error) {
      fail(`Cannot read body file ${file}: ${error.message}`)
    }
  }
  if (typeof flags.body === 'string') {
    return flags.body
  }
  if (required) {
    fail('Missing --body-file <path> (recommended) or --body "..."')
  }
  return undefined
}

function labelsOf(flags) {
  const raw = flags.labels
  if (raw === undefined) return undefined
  if (raw === true) fail('--labels needs a comma-separated value')
  return String(raw)
    .split(',')
    .map((item) => item.trim())
    .filter(Boolean)
}

function repoOf(flags) {
  const repo = flags.repo || DEFAULT_REPO
  if (!/^[^/]+\/[^/]+$/.test(String(repo))) {
    fail(`Invalid --repo value: ${repo} (expected owner/name)`)
  }
  return repo
}

function printIssue(issue, repo, compact = false) {
  const labels = (issue.labels || []).map((label) => label.name).join(',')
  if (compact) {
    console.log(`#${issue.number} [${issue.state}] [${labels}] ${issue.title}`)
  } else {
    console.log(`#${issue.number} ${issue.title}`)
    console.log(`state: ${issue.state}`)
    console.log(`labels: ${labels || '-'}`)
    console.log(`url: ${issue.html_url}`)
    if (issue.body) {
      console.log('--- body ---')
      console.log(issue.body)
    }
  }
  void repo
}

function printHelp() {
  console.log(`Usage:
  node scripts/github/issue.mjs list [--labels a,b] [--state open|closed|all] [--limit 30]
  node scripts/github/issue.mjs view <number> [--json]
  node scripts/github/issue.mjs create --title "..." --body-file <file.md> [--labels a,b]
  node scripts/github/issue.mjs edit <number> [--title "..."] [--body-file <file.md>] [--labels a,b] [--state open|closed]
  node scripts/github/issue.mjs comment <number> --body-file <file.md>
  node scripts/github/issue.mjs close <number>
  node scripts/github/issue.mjs reopen <number>

Common flags:
  --repo owner/name   default: ${DEFAULT_REPO}
  --json              print raw JSON where supported

Tips:
  - Write markdown to a UTF-8 file under %TEMP% (or a git-ignored folder), never paste tokens.
  - After every commit: update the API contract issue + append to #2 changelog + update #1 project notes.
  - On Windows PowerShell, use: node scripts/github/issue.mjs ...`)
}

const { positional, flags } = parse(process.argv.slice(2))
const command = positional.shift()

if (!command || command === 'help' || flags.help) {
  printHelp()
  process.exit(0)
}

const repo = repoOf(flags)

switch (command) {
  case 'list': {
    const state = flags.state || 'open'
    const limit = Number(flags.limit || 30)
    const params = new URLSearchParams({
      state: String(state),
      per_page: String(Number.isFinite(limit) ? Math.min(Math.max(limit, 1), 100) : 30),
      sort: 'updated',
      direction: 'desc'
    })
    const labels = labelsOf(flags)
    if (labels && labels.length) params.set('labels', labels.join(','))
    const issues = await api('GET', `/repos/${repo}/issues?${params.toString()}`)
    if (flags.json) {
      console.log(JSON.stringify(issues, null, 2))
    } else {
      for (const issue of issues) printIssue(issue, repo, true)
      console.log(`\n${issues.length} issue(s)`)
    }
    break
  }
  case 'view': {
    const number = positional[0]
    if (!number) fail('Missing issue number')
    const issue = await api('GET', `/repos/${repo}/issues/${number}`)
    if (flags.json) console.log(JSON.stringify(issue, null, 2))
    else printIssue(issue, repo)
    break
  }
  case 'create': {
    if (!flags.title) fail('Missing --title')
    const body = readBody(flags)
    const labels = labelsOf(flags) || []
    const issue = await api('POST', `/repos/${repo}/issues`, {
      title: String(flags.title),
      body,
      labels
    })
    if (flags.json) console.log(JSON.stringify(issue, null, 2))
    else console.log(`Created #${issue.number}: ${issue.html_url}`)
    break
  }
  case 'edit': {
    const number = positional[0]
    if (!number) fail('Missing issue number')
    const patch = {}
    if (flags.title !== undefined) patch.title = String(flags.title)
    if (flags['body-file'] !== undefined || flags.body !== undefined) {
      patch.body = readBody(flags)
    }
    const labels = labelsOf(flags)
    if (labels !== undefined) patch.labels = labels
    if (flags.state !== undefined) {
      if (!['open', 'closed'].includes(String(flags.state))) fail('--state must be open or closed')
      patch.state = String(flags.state)
    }
    if (Object.keys(patch).length === 0) fail('Nothing to update; pass --title/--body-file/--labels/--state')
    const issue = await api('PATCH', `/repos/${repo}/issues/${number}`, patch)
    if (flags.json) console.log(JSON.stringify(issue, null, 2))
    else console.log(`Updated #${issue.number}: ${issue.html_url}`)
    break
  }
  case 'comment': {
    const number = positional[0]
    if (!number) fail('Missing issue number')
    const body = readBody(flags)
    const comment = await api('POST', `/repos/${repo}/issues/${number}/comments`, { body })
    if (flags.json) console.log(JSON.stringify(comment, null, 2))
    else console.log(`Commented on #${number}: ${comment.html_url}`)
    break
  }
  case 'close':
  case 'reopen': {
    const number = positional[0]
    if (!number) fail('Missing issue number')
    const issue = await api('PATCH', `/repos/${repo}/issues/${number}`, {
      state: command === 'close' ? 'closed' : 'open'
    })
    console.log(`${command === 'close' ? 'Closed' : 'Reopened'} #${issue.number}: ${issue.html_url}`)
    break
  }
  default:
    fail(`Unknown command: ${command}. Run with --help for usage.`)
}
