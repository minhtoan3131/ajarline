import { Link } from 'react-router'

import type { PublicTopicRef } from '../model/publicTopic'
import { topicSwatchOf } from '../model/topicSwatch'
import { topicHomePath } from '../topicRoutes'
import './TopicTags.css'

/**
 * The Topics of an item: a colored square and the name, each a link to its
 * Topic Home, never to Search. The color stands in for a
 * picture: the eye finds "a Java item" before it reads. It is never the only
 * signal, the name is always there. Nothing renders without Topics.
 *
 * @param label the accessible name of the list
 */
export function TopicTags({ topics, label }: { topics: PublicTopicRef[]; label: string }) {
  if (topics.length === 0) {
    return null
  }
  return (
    <ul aria-label={label} className="topic-tags">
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
