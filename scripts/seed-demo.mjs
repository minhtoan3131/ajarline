#!/usr/bin/env node
// Seeds the local demo content through the Admin API.
//
// Usage:
//   ADMIN_USERNAME=... ADMIN_PASSWORD=... node scripts/seed-demo.mjs
//
// The backend must be running. Set AJARLINE_BASE_URL to use another address.
// A record whose slug already exists is skipped, so the script is safe to run again.
// Only a DRAFT record is published. A record the Admin unpublished stays unpublished.

import { readFile } from 'node:fs/promises'
import { dirname, join } from 'node:path'
import { fileURLToPath } from 'node:url'

const BASE_URL = process.env.AJARLINE_BASE_URL ?? 'http://localhost:8080'
const DATA_DIR = join(dirname(fileURLToPath(import.meta.url)), 'demo-data')
const LIST_PAGE_SIZE = 100

const counts = { created: 0, skipped: 0, published: 0 }

/** Keeps the session cookie and the CSRF token between calls. */
class AdminSession {
  #cookies = new Map()
  #csrfHeader = null
  #csrfToken = null

  async send(method, path, { body, headers = {} } = {}) {
    const requestHeaders = { Accept: 'application/json', ...headers }
    if (this.#cookies.size > 0) {
      requestHeaders.Cookie = [...this.#cookies]
        .map(([name, value]) => `${name}=${value}`)
        .join('; ')
    }
    if (method !== 'GET' && this.#csrfToken !== null) {
      requestHeaders[this.#csrfHeader] = this.#csrfToken
    }
    let payload
    if (body !== undefined) {
      requestHeaders['Content-Type'] = 'application/json'
      payload = JSON.stringify(body)
    }

    const response = await fetch(`${BASE_URL}${path}`, {
      method,
      headers: requestHeaders,
      body: payload,
    })
    this.#keepCookies(response)

    const text = await response.text()
    if (!response.ok) {
      throw new Error(`${method} ${path} failed with ${response.status}: ${text.slice(0, 300)}`)
    }
    return text === '' ? null : JSON.parse(text)
  }

  #keepCookies(response) {
    for (const line of response.headers.getSetCookie()) {
      const [pair] = line.split(';')
      const separator = pair.indexOf('=')
      this.#cookies.set(pair.slice(0, separator).trim(), pair.slice(separator + 1))
    }
  }

  async #refreshCsrf() {
    const csrf = await this.send('GET', '/api/auth/v1/csrf')
    this.#csrfHeader = csrf.headerName
    this.#csrfToken = csrf.token
  }

  /** Login rotates the session, so the CSRF token is read again after it. */
  async login(username, password) {
    await this.#refreshCsrf()
    await this.send('POST', '/api/auth/v1/login', { body: { username, password } })
    await this.#refreshCsrf()
  }
}

async function readData(fileName) {
  return JSON.parse(await readFile(join(DATA_DIR, fileName), 'utf8'))
}

/** The data files write Markdown as a list of lines. */
function markdown(lines) {
  return lines.join('\n')
}

function topicIdsOf(topicIds, slugs) {
  return slugs.map((slug) => {
    const id = topicIds.get(slug)
    if (id === undefined) {
      throw new Error(`Unknown topic slug in the demo data: ${slug}`)
    }
    return id
  })
}

async function ensureTopics(session, topics) {
  const listed = await session.send('GET', '/api/admin/v1/topics')
  const ids = new Map(listed.topics.map((topic) => [topic.slug, topic.id]))
  for (const topic of topics) {
    if (ids.has(topic.slug)) {
      counts.skipped += 1
      console.log(`skip     topic:${topic.slug}`)
      continue
    }
    const created = await session.send('POST', '/api/admin/v1/topics', {
      body: { slug: topic.slug, name: topic.name, description: topic.description, active: true, pictureMediaId: null },
    })
    ids.set(topic.slug, created.id)
    counts.created += 1
    console.log(`create   topic:${topic.slug}`)
  }
  return ids
}

/** Reads every page of the Admin content list. The key is "type:slug". */
async function loadContentIndex(session) {
  const index = new Map()
  for (let page = 0; ; page += 1) {
    const list = await session.send(
      'GET',
      `/api/admin/v1/content?page=${page}&size=${LIST_PAGE_SIZE}`,
    )
    for (const item of list.items) {
      index.set(`${item.type}:${item.slug}`, item)
    }
    if (!list.hasMore) {
      return index
    }
  }
}

async function ensureContent(session, index, type, slug, path, body) {
  const key = `${type}:${slug}`
  const existing = index.get(key)
  if (existing !== undefined) {
    counts.skipped += 1
    console.log(`skip     ${key}`)
    return existing
  }
  const created = await session.send('POST', path, { body })
  const record = { id: created.id, type, slug }
  index.set(key, record)
  counts.created += 1
  console.log(`create   ${key}`)
  return record
}

/**
 * Publishes in the order the publication rules need:
 * a Module needs a public Article, and a Series needs a public Module.
 * The list is read again before each group because the revisions can change.
 */
async function publishDrafts(session, slugsByType) {
  for (const type of ['article', 'module', 'series', 'news']) {
    const index = await loadContentIndex(session)
    for (const slug of slugsByType[type]) {
      const item = index.get(`${type}:${slug}`)
      if (item === undefined || item.status !== 'DRAFT') {
        continue
      }
      await session.send('POST', `/api/admin/v1/content/${item.id}/publish`, {
        headers: { 'If-Match': `"${item.revision}"` },
      })
      counts.published += 1
      console.log(`publish  ${type}:${slug}`)
    }
  }
}

async function main() {
  const username = process.env.ADMIN_USERNAME
  const password = process.env.ADMIN_PASSWORD
  if (!username || !password) {
    console.error('Set ADMIN_USERNAME and ADMIN_PASSWORD before running this script.')
    process.exit(2)
  }

  const [topics, learning, articles, news] = await Promise.all([
    readData('topics.json'),
    readData('learning.json'),
    readData('articles.json'),
    readData('news.json'),
  ])

  const session = new AdminSession()
  await session.login(username, password)

  const topicIds = await ensureTopics(session, topics)
  const index = await loadContentIndex(session)
  const slugsByType = { series: [], module: [], article: [], news: [] }
  const moduleIds = new Map()

  for (const series of learning) {
    const seriesRecord = await ensureContent(
      session, index, 'series', series.slug, '/api/admin/v1/series',
      {
        title: series.title,
        slug: series.slug,
        summary: series.summary,
        overviewMarkdown: markdown(series.overviewMarkdown),
        coverMediaId: null,
        topicIds: topicIdsOf(topicIds, series.topics),
      },
    )
    slugsByType.series.push(series.slug)

    for (const child of series.modules) {
      const moduleRecord = await ensureContent(
        session, index, 'module', child.slug, '/api/admin/v1/modules',
        {
          seriesId: seriesRecord.id,
          position: child.position,
          title: child.title,
          slug: child.slug,
          summary: child.summary,
          overviewMarkdown: markdown(child.overviewMarkdown),
          topicIds: topicIdsOf(topicIds, child.topics),
        },
      )
      moduleIds.set(child.slug, moduleRecord.id)
      slugsByType.module.push(child.slug)
    }
  }

  for (const article of articles) {
    await ensureContent(
      session, index, 'article', article.slug, '/api/admin/v1/articles',
      {
        title: article.title,
        slug: article.slug,
        summary: article.summary,
        bodyMarkdown: markdown(article.bodyMarkdown),
        moduleId: article.module ? moduleIds.get(article.module) : null,
        position: article.position ?? null,
        topicIds: topicIdsOf(topicIds, article.topics),
      },
    )
    slugsByType.article.push(article.slug)
  }

  for (const item of news) {
    await ensureContent(
      session, index, 'news', item.slug, '/api/admin/v1/news',
      {
        title: item.title,
        slug: item.slug,
        summary: item.summary,
        bodyMarkdown: markdown(item.bodyMarkdown),
        source: item.source,
        coverMediaId: null,
        topicIds: topicIdsOf(topicIds, item.topics),
      },
    )
    slugsByType.news.push(item.slug)
  }

  await publishDrafts(session, slugsByType)

  console.log(
    `Done. created=${counts.created} skipped=${counts.skipped} published=${counts.published}`,
  )
}

main().catch((error) => {
  console.error(error.message)
  process.exit(1)
})
