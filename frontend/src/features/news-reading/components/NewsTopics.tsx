import { Link } from 'react-router'

import type { PublicTopicRef } from '../../topic-browsing/model/publicTopic'
import { topicHomePath } from '../../topic-browsing/topicRoutes'

/**
 * The Topics of a News item, as short capital words above its title. Each one
 * opens its Topic Home, never Search. Nothing renders without Topics.
 *
 * @param label the accessible name of the list
 */
export function NewsTopics({ topics, label }: { topics: PublicTopicRef[]; label: string }) {
  if (topics.length === 0) {
    return null
  }
  return (
    <ul aria-label={label} className="news-kicker">
      {topics.map((topic) => (
        <li key={topic.id}>
          <Link to={topicHomePath(topic.slug)}>{topic.name}</Link>
        </li>
      ))}
    </ul>
  )
}
