#!/usr/bin/env node
// Imports the editorial corpus (the content/ folder of the knowledge base) through the Admin API.
//
// Usage:
//   AJARLINE_BASE_URL=http://localhost:8081 ADMIN_USERNAME=... ADMIN_PASSWORD=... \
//     node scripts/import-corpus.mjs <path of the content folder>
//
// The backend must run on an empty evaluation database. There is no default address,
// so the script cannot reach the development database by mistake.
// A record whose slug already exists is skipped, so the script is safe to run again.
// It stops before it creates anything when the database holds content that is not part of the corpus.

import { readdir, readFile } from 'node:fs/promises'
import { join, resolve } from 'node:path'

const LIST_PAGE_SIZE = 100

/** The official Topics. Every content item gets one or two of them. */
const TOPICS = [
  { slug: 'java', name: 'Java', description: 'JDK, ngôn ngữ, thư viện chuẩn và kiểm thử bằng JUnit.' },
  { slug: 'spring-boot', name: 'Spring Boot', description: 'Spring Boot, cấu hình và đóng gói ứng dụng Spring Boot.' },
  { slug: 'spring-data', name: 'Spring Data', description: 'Spring Data và các module của nó.' },
  { slug: 'postgresql', name: 'PostgreSQL', description: 'PostgreSQL và extension như pgvector.' },
  { slug: 'maven', name: 'Maven', description: 'Apache Maven và hệ sinh thái plugin.' },
  { slug: 'gradle', name: 'Gradle', description: 'Gradle.' },
  { slug: 'docker', name: 'Docker', description: 'Đóng gói và chạy ứng dụng bằng container.' },
  { slug: 'mang-may-tinh', name: 'Mạng máy tính', description: 'Giao thức mạng, TCP/IP, HTTP và WebSocket.' },
]

/** A Series, its Modules and its Articles all take the Topics of the Series folder. */
const SERIES_TOPICS = new Map([
  ['apache-maven', ['maven']],
  ['websocket-networking', ['mang-may-tinh']],
])

const counts = { created: 0, skipped: 0, published: 0 }

/** Reads the block between the first two "---" lines, then returns it with the rest of the file. */
function parseFrontMatter(text, file) {
  const match = /^---\n([\s\S]*?)\n---\n?([\s\S]*)$/.exec(text)
  if (match === null) {
    throw new Error(`${file}: the file has no front matter.`)
  }
  const data = {}
  for (const line of match[1].split('\n')) {
    const colon = line.indexOf(':')
    if (colon <= 0) {
      throw new Error(`${file}: cannot read this front matter line: ${line}`)
    }
    data[line.slice(0, colon).trim()] = parseValue(line.slice(colon + 1).trim())
  }
  return { data, body: match[2].trim() }
}

/** A value is a JSON string in double quotes, a list like [a, b], or plain text. */
function parseValue(raw) {
  if (raw.startsWith('"')) {
    return JSON.parse(raw)
  }
  if (raw.startsWith('[') && raw.endsWith(']')) {
    return raw.slice(1, -1).split(',').map((item) => item.trim()).filter((item) => item !== '')
  }
  return raw
}

async function readDocument(path) {
  return parseFrontMatter(await readFile(path, 'utf8'), path)
}

function slugOf(name) {
  return name.replace(/\.md$/, '').replace(/^\d+-/, '')
}

function numberOf(name) {
  const match = /^(\d+)-/.exec(name)
  if (match === null) {
    throw new Error(`${name}: the name must start with a number and a hyphen.`)
  }
  return Number(match[1])
}

function topicSlugsOfNames(names, file) {
  return names.map((name) => {
    const topic = TOPICS.find((candidate) => candidate.name.toLowerCase() === name.toLowerCase())
    if (topic === undefined) {
      throw new Error(`${file}: "${name}" is not an official Topic name.`)
    }
    return topic.slug
  })
}

async function readSeries(root, folder) {
  const topics = SERIES_TOPICS.get(folder)
  const seriesPath = join(root, folder)
  const head = await readDocument(join(seriesPath, 'series.md'))
  const entries = await readdir(seriesPath, { withFileTypes: true })
  const modules = []
  for (const moduleFolder of entries.filter((entry) => entry.isDirectory()).map((entry) => entry.name).sort()) {
    const modulePath = join(seriesPath, moduleFolder)
    const moduleDocument = await readDocument(join(modulePath, 'module.md'))
    const articles = []
    const files = (await readdir(modulePath)).filter((name) => name.endsWith('.md') && name !== 'module.md').sort()
    for (const file of files) {
      const article = await readDocument(join(modulePath, file))
      if (article.data.module !== moduleFolder) {
        throw new Error(`${join(modulePath, file)}: module is "${article.data.module}", expected "${moduleFolder}".`)
      }
      articles.push({
        slug: slugOf(file),
        title: article.data.title,
        summary: article.data.summary,
        body: article.body,
        position: Number(article.data.position),
        topics,
      })
    }
    modules.push({
      slug: slugOf(moduleFolder),
      position: numberOf(moduleFolder),
      title: moduleDocument.data.title,
      summary: moduleDocument.data.summary,
      overview: moduleDocument.body,
      articles,
      topics,
    })
  }
  return { slug: folder, title: head.data.title, summary: head.data.summary, overview: head.body, topics, modules }
}

/** Each standalone Article is a package: metadata in a YAML block, the body in section 4. */
async function readStandalone(root) {
  const folder = join(root, 'standalone-articles')
  const files = (await readdir(folder)).filter((name) => /^\d+-.*\.md$/.test(name)).sort()
  const articles = []
  for (const file of files) {
    const path = join(folder, file)
    const text = await readFile(path, 'utf8')
    const metadata = /## 3\. API-ready metadata[\s\S]*?```yaml\n([\s\S]*?)```/.exec(text)
    const body = /\n## 4\. Body Markdown\n([\s\S]*?)\n## 5\. /.exec(text)
    const topics = /^# topics \(slug[^)]*\): (.+)$/m.exec(text)
    if (metadata === null || body === null || topics === null) {
      throw new Error(`${path}: cannot find the metadata, the body or the topics line.`)
    }
    const field = (name) => {
      const found = new RegExp(`^${name}: (.*)$`, 'm').exec(metadata[1])
      if (found === null) {
        throw new Error(`${path}: the metadata has no ${name}.`)
      }
      return parseValue(found[1].trim())
    }
    articles.push({
      slug: field('slug'),
      title: field('title'),
      summary: field('summary'),
      body: body[1].trim(),
      topics: topics[1].split(',').map((slug) => slug.trim()),
    })
  }
  return articles
}

async function readNews(root) {
  const folder = join(root, 'news')
  const files = (await readdir(folder)).filter((name) => /^\d+-.*\.md$/.test(name)).sort()
  const items = []
  for (const file of files) {
    const path = join(folder, file)
    const { data, body } = await readDocument(path)
    items.push({
      slug: slugOf(file),
      title: data.title,
      summary: data.summary,
      body,
      source: { name: data.source_name, url: data.source_url, publishedAt: data.source_published_at },
      topics: topicSlugsOfNames(data.topics, path),
    })
  }
  return items
}

/** The key "type:slug" of every item the corpus holds. A repeated key stops the script. */
function corpusKeys(series, standalone, news) {
  const keys = new Set()
  const add = (type, slug) => {
    const key = `${type}:${slug}`
    if (keys.has(key)) {
      throw new Error(`The corpus has two items with the key ${key}.`)
    }
    keys.add(key)
  }
  for (const oneSeries of series) {
    add('series', oneSeries.slug)
    for (const oneModule of oneSeries.modules) {
      add('module', oneModule.slug)
      oneModule.articles.forEach((article) => add('article', article.slug))
    }
  }
  standalone.forEach((article) => add('article', article.slug))
  news.forEach((item) => add('news', item.slug))
  return keys
}

/** Keeps the session cookie and the CSRF token between calls. */
class AdminSession {
  #cookies = new Map()
  #csrfHeader = null
  #csrfToken = null

  constructor(baseUrl) {
    this.baseUrl = baseUrl
  }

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

    const response = await fetch(`${this.baseUrl}${path}`, {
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

function topicIdsOf(topicIds, slugs) {
  return slugs.map((slug) => {
    const id = topicIds.get(slug)
    if (id === undefined) {
      throw new Error(`Unknown topic slug in the corpus: ${slug}`)
    }
    return id
  })
}

async function ensureTopics(session) {
  const listed = await session.send('GET', '/api/admin/v1/topics')
  const ids = new Map(listed.topics.map((topic) => [topic.slug, topic.id]))
  for (const topic of TOPICS) {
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
async function publishDrafts(session, keys) {
  for (const type of ['article', 'module', 'series', 'news']) {
    const index = await loadContentIndex(session)
    for (const key of keys) {
      if (!key.startsWith(`${type}:`)) {
        continue
      }
      const item = index.get(key)
      if (item === undefined || item.status !== 'DRAFT') {
        continue
      }
      await session.send('POST', `/api/admin/v1/content/${item.id}/publish`, {
        headers: { 'If-Match': `"${item.revision}"` },
      })
      counts.published += 1
      console.log(`publish  ${key}`)
    }
  }
}

async function main() {
  const baseUrl = process.env.AJARLINE_BASE_URL
  const username = process.env.ADMIN_USERNAME
  const password = process.env.ADMIN_PASSWORD
  const rootArgument = process.argv[2]
  if (!baseUrl || !username || !password || !rootArgument) {
    console.error('Set AJARLINE_BASE_URL, ADMIN_USERNAME and ADMIN_PASSWORD, and pass the content folder.')
    process.exit(2)
  }
  const root = resolve(rootArgument)

  const series = []
  for (const folder of SERIES_TOPICS.keys()) {
    series.push(await readSeries(root, folder))
  }
  const standalone = await readStandalone(root)
  const news = await readNews(root)
  const keys = corpusKeys(series, standalone, news)
  console.log(`Corpus: ${keys.size} items.`)

  const session = new AdminSession(baseUrl)
  await session.login(username, password)

  const index = await loadContentIndex(session)
  const foreign = [...index.keys()].filter((key) => !keys.has(key))
  if (foreign.length > 0) {
    throw new Error(
      `${baseUrl} holds ${foreign.length} items that are not part of the corpus, for example ${foreign[0]}. ` +
        'Nothing was created. Use a backend on an empty evaluation database.',
    )
  }

  const topicIds = await ensureTopics(session)

  for (const oneSeries of series) {
    const seriesRecord = await ensureContent(
      session, index, 'series', oneSeries.slug, '/api/admin/v1/series',
      {
        title: oneSeries.title,
        slug: oneSeries.slug,
        summary: oneSeries.summary,
        overviewMarkdown: oneSeries.overview,
        coverMediaId: null,
        topicIds: topicIdsOf(topicIds, oneSeries.topics),
      },
    )
    for (const oneModule of oneSeries.modules) {
      const moduleRecord = await ensureContent(
        session, index, 'module', oneModule.slug, '/api/admin/v1/modules',
        {
          seriesId: seriesRecord.id,
          position: oneModule.position,
          title: oneModule.title,
          slug: oneModule.slug,
          summary: oneModule.summary,
          overviewMarkdown: oneModule.overview,
          topicIds: topicIdsOf(topicIds, oneModule.topics),
        },
      )
      for (const article of oneModule.articles) {
        await ensureContent(
          session, index, 'article', article.slug, '/api/admin/v1/articles',
          {
            title: article.title,
            slug: article.slug,
            summary: article.summary,
            bodyMarkdown: article.body,
            moduleId: moduleRecord.id,
            position: article.position,
            topicIds: topicIdsOf(topicIds, article.topics),
          },
        )
      }
    }
  }

  for (const article of standalone) {
    await ensureContent(
      session, index, 'article', article.slug, '/api/admin/v1/articles',
      {
        title: article.title,
        slug: article.slug,
        summary: article.summary,
        bodyMarkdown: article.body,
        moduleId: null,
        position: null,
        topicIds: topicIdsOf(topicIds, article.topics),
      },
    )
  }

  for (const item of news) {
    await ensureContent(
      session, index, 'news', item.slug, '/api/admin/v1/news',
      {
        title: item.title,
        slug: item.slug,
        summary: item.summary,
        bodyMarkdown: item.body,
        source: item.source,
        coverMediaId: null,
        topicIds: topicIdsOf(topicIds, item.topics),
      },
    )
  }

  await publishDrafts(session, keys)

  console.log(
    `Done. created=${counts.created} skipped=${counts.skipped} published=${counts.published}`,
  )
}

main().catch((error) => {
  console.error(error.message)
  process.exit(1)
})
