import { illustrations } from '../../../shared/assets/illustrations'
import type { PublicContentType } from '../../topic-browsing/model/publicTopic'

const PICTURES: Record<Exclude<PublicContentType, 'series'>, string> = {
  article: illustrations.spotArticle,
  module: illustrations.spotModule,
  news: illustrations.spotNews,
}

/**
 * The small picture of a content type; a Series is the slit of light. It is
 * decoration: the type is always also said in words.
 */
export function SearchTypeMark({ type }: { type: PublicContentType }) {
  return (
    <span aria-hidden="true" className="type-mark">
      {type === 'series' ? <span className="type-slit" /> : <img alt="" height="34" src={PICTURES[type]} width="34" />}
    </span>
  )
}
