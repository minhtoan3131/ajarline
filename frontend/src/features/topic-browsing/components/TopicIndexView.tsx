import { Link } from 'react-router'

import { ReaderSearchNote } from '../../../shared/ui/ReaderSearchNote'
import { ReaderStateBlock } from '../../../shared/ui/ReaderStateBlock'
import type { PublicTopicRef } from '../model/publicTopic'
import { topicHomePath } from '../topicRoutes'
import { TopicIndexHeader } from './TopicIndexHeader'

const SEARCH_NOTE_LEAD = 'Không thấy chủ đề bạn cần?'

/**
 * Topic Index. It lists only Topics that have public content and shows no
 * counts, so a small library never looks bigger or emptier than it is.
 */
export function TopicIndexView({ topics }: { topics: PublicTopicRef[] }) {
  return (
    <>
      <title>Chủ đề · Ajarline</title>
      <TopicIndexHeader />
      {topics.length === 0 ? (
        <ReaderStateBlock kind="empty" text="Chưa có chủ đề nào có nội dung công khai." />
      ) : (
        <ul className="reader-topic-directory" aria-label="Các chủ đề">
          {topics.map((topic, index) => (
            <li key={topic.id} className="reader-topic-row">
              <span className="reader-topic-index" aria-hidden="true">
                {String(index + 1).padStart(2, '0')}
              </span>
              <Link to={topicHomePath(topic.slug)} className="reader-topic-row-link">
                {topic.name}
              </Link>
              <span className="reader-topic-arrow" aria-hidden="true">
                ↗
              </span>
            </li>
          ))}
        </ul>
      )}
      <ReaderSearchNote lead={SEARCH_NOTE_LEAD} />
    </>
  )
}
