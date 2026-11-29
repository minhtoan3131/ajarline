import { articlePath } from '../../article-reading/articleRoutes'
import { modulePath, seriesPath } from '../../learning-navigation/learningRoutes'
import { newsPath } from '../../news-reading/newsRoutes'
import type { TopicContentItem } from './publicTopic'

export type TopicContentGroupKey = 'series' | 'in-series' | 'standalone' | 'news'

export interface TopicContentGroup {
  key: TopicContentGroupKey
  label: string
  items: TopicContentItem[]
}

const GROUP_ORDER: TopicContentGroupKey[] = ['series', 'in-series', 'standalone', 'news']

const GROUP_LABELS: Record<TopicContentGroupKey, string> = {
  series: 'Series',
  'in-series': 'Trong Series',
  standalone: 'Bài viết độc lập',
  news: 'Tin công nghệ',
}

function groupKeyOf(item: TopicContentItem): TopicContentGroupKey {
  switch (item.type) {
    case 'series':
      return 'series'
    case 'module':
      return 'in-series'
    case 'article':
      return item.context.module === null ? 'standalone' : 'in-series'
    case 'news':
      return 'news'
  }
}

/**
 * Splits one page into the Topic Home groups. Groups keep a fixed order and
 * items keep the server order inside a group. Empty groups are left out.
 */
export function groupTopicContent(items: TopicContentItem[]): TopicContentGroup[] {
  return GROUP_ORDER.map((key) => ({
    key,
    label: GROUP_LABELS[key],
    items: items.filter((item) => groupKeyOf(item) === key),
  })).filter((group) => group.items.length > 0)
}

/** Reader route of an item, or null for a content type that has no Reader page. */
export function readerPathOf(item: TopicContentItem): string | null {
  switch (item.type) {
    case 'series':
      return seriesPath(item.slug)
    case 'module':
      return modulePath(item.slug)
    case 'article':
      return articlePath(item.slug)
    case 'news':
      return newsPath(item.slug)
  }
}

/** "Series › Module" of the public parents, or null when the item has none. */
export function contextTrailOf(item: TopicContentItem): string | null {
  const titles = [item.context.series?.title, item.context.module?.title].filter(
    (title): title is string => title !== undefined,
  )
  return titles.length === 0 ? null : titles.join(' › ')
}

/** Items that share one learning path: a Series, or a Module whose Series is not public. */
export interface TopicRoute {
  key: string
  kind: 'series' | 'module'
  title: string
  /** Reader route of the Series or Module that names the path. */
  path: string
  items: TopicContentItem[]
}

/**
 * Gathers Modules and Articles under the path that holds them: the Series when
 * it is public, otherwise the Module. Paths keep the order of their first item
 * and items keep the server order. An item with no public parent that is not a
 * Module is left out.
 */
export function groupByRoute(items: TopicContentItem[]): TopicRoute[] {
  const routes = new Map<string, TopicRoute>()
  for (const item of items) {
    const head = routeHeadOf(item)
    if (head === null) {
      continue
    }
    const route = routes.get(head.key) ?? { ...head, items: [] }
    route.items.push(item)
    routes.set(head.key, route)
  }
  return [...routes.values()]
}

function routeHeadOf(item: TopicContentItem): Omit<TopicRoute, 'items'> | null {
  const { series, module } = item.context
  if (series !== null) {
    return { key: `series:${series.id}`, kind: 'series', title: series.title, path: seriesPath(series.slug) }
  }
  const holder = item.type === 'module' ? item : module
  return holder === null
    ? null
    : { key: `module:${holder.id}`, kind: 'module', title: holder.title, path: modulePath(holder.slug) }
}
