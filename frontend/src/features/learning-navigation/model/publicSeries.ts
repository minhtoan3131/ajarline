import type { PublicTopicRef } from '../../topic-browsing/model/publicTopic'
import type { MediaRef } from '../../../shared/media/mediaRef'
import type { MediaDictionary } from '../../../shared/media/mediaDictionary'
import type { ModuleArticleItem } from './publicModule'

/** One public Module inside a Series. `position` is its rank among the public Modules. */
export interface SeriesModuleItem {
  id: string
  slug: string
  title: string
  summary: string
  position: number
  articles: ModuleArticleItem[]
}

/**
 * Public Series as the Series page shows it. `modules` always has at least
 * one item, and each Module has at least one Article.
 */
export interface PublicSeries {
  id: string
  slug: string
  title: string
  summary: string
  cover: MediaRef | null
  overviewMarkdown: string
  /** The images of the overview, by id. It is empty when the overview has none. */
  media: MediaDictionary
  topics: PublicTopicRef[]
  modules: SeriesModuleItem[]
  /** ISO-8601 instants. The contract always sends both. */
  publishedAt: string
  updatedAt: string
}
