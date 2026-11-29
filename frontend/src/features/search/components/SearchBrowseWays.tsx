import { useId } from 'react'
import { Link } from 'react-router'

import { standaloneIndexPath } from '../../article-browsing/articleRoutes'
import { seriesIndexPath } from '../../learning-navigation/learningRoutes'
import { newsIndexPath } from '../../news-reading/newsRoutes'
import { SearchTypeMark } from './SearchTypeMark'

const WAYS = [
  {
    type: 'series',
    label: 'Các Series học theo lộ trình',
    text: 'Nhiều bài nối nhau có thứ tự',
    to: seriesIndexPath(),
  },
  {
    type: 'article',
    label: 'Bài viết độc lập',
    text: 'Mỗi bài trả lời trọn một câu hỏi',
    to: standaloneIndexPath(),
  },
  { type: 'news', label: 'Tin công nghệ mới đăng', text: 'Tin tóm tắt từ nguồn', to: newsIndexPath() },
  { type: null, label: 'Tất cả chủ đề', text: 'Mỗi chủ đề gom nội dung cùng mảng', to: '/topics' },
] as const

/** The browse pages, for a reader who would rather look than type. */
export function SearchBrowseWays() {
  // The name of a link is its title; the line under it describes it.
  const id = useId()

  return (
    <ul className="search-ways">
      {WAYS.map((way, index) => (
        <li key={way.to}>
          <Link aria-describedby={`${id}text${index}`} aria-labelledby={`${id}name${index}`} to={way.to}>
            {way.type === null ? (
              <span aria-hidden="true" className="type-mark">
                <span className="type-shelf" />
              </span>
            ) : (
              <SearchTypeMark type={way.type} />
            )}
            <span>
              <b id={`${id}name${index}`}>{way.label}</b>
              <small id={`${id}text${index}`}>{way.text}</small>
            </span>
          </Link>
        </li>
      ))}
    </ul>
  )
}
