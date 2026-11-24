import { Link } from 'react-router'

import { topicSwatchOf } from '../../topic-browsing/model/topicSwatch'
import type { PublicTopicRef } from '../../topic-browsing/model/publicTopic'
import { topicHomePath } from '../../topic-browsing/topicRoutes'
import './NewsTopicTags.css'

/**
 * The Topics of a News item, as the kicker above its title: a colored square
 * and the name, each a link to its Topic Home. The color stands in for a
 * picture: the eye finds "a Java item" before it reads. It is never the only
 * signal, the name is always there. Nothing renders without Topics.
 *
 * @param label the accessible name of the list
 */
export function NewsTopicTags({ topics, label }: { topics: PublicTopicRef[]; label: string }) {
  if (topics.length === 0) {
    return null
  }
  return (
    <ul aria-label={label} className="news-topic-tags">
      {topics.map((topic) => (
        <li key={topic.id}>
          <Link className={`swatch-${topicSwatchOf(topic.slug)}`} to={topicHomePath(topic.slug)}>
            {topic.name}
          </Link>
        </li>
      ))}
    </ul>
  )
}
