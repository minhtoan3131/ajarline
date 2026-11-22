import { EDITORIAL_PROFILE } from '../../../shared/content/editorialProfile'
import { ReaderBreadcrumb, type BreadcrumbItem } from '../../../shared/ui/ReaderBreadcrumb'
import { ReaderDates } from '../../../shared/ui/ReaderDates'
import { ReaderPageHeader } from '../../../shared/ui/ReaderPageHeader'
import { MarkdownRenderer } from '../../content-rendering/MarkdownRenderer'
import { TopicChips } from '../../topic-browsing/components/TopicChips'
import type { PublicNews } from '../model/publicNews'
import { newsIndexPath, newsPath } from '../newsRoutes'
import { NEWS_TYPE_LABEL } from './NewsTypeLabel'
import { NewsSourceBlock } from './NewsSourceBlock'

/**
 * Reading view of one public News item.
 *
 * The header says who is responsible for the content on Ajarline and only
 * names the source. The one link to the source is in the source block of the
 * side column, which follows the body. A News item has no series, module or
 * previous/next area.
 */
export function PublicNewsView({ news }: { news: PublicNews }) {
  const path: BreadcrumbItem[] = [
    { label: 'Tin công nghệ', path: newsIndexPath() },
    { label: news.title, path: newsPath(news.slug) },
  ]

  return (
    <>
      <title>{`${news.title} · Ajarline`}</title>
      <ReaderBreadcrumb items={path} />
      <div className="reader-news-layout">
        <article className="reader-article">
          <ReaderPageHeader eyebrow={NEWS_TYPE_LABEL} title={news.title} titleId="news-title" lead={news.summary}>
            <div className="reader-page-meta">
              <p>Nguồn: {news.source.name}</p>
              <p className="reader-attribution">
                {EDITORIAL_PROFILE.responsibilityLabel}: <strong>{EDITORIAL_PROFILE.displayName}</strong>
              </p>
            </div>
          </ReaderPageHeader>
          <div className="reader-article-body">
            <MarkdownRenderer markdown={news.bodyMarkdown} linkBehavior="navigate" />
          </div>
          {news.topics.length > 0 && (
            <section className="reader-news-related" aria-labelledby="news-related-title">
              <h2 id="news-related-title">Chủ đề liên quan</h2>
              <TopicChips topics={news.topics} label="Chủ đề của tin" />
            </section>
          )}
        </article>
        <aside className="reader-news-side" aria-label="Thông tin của tin">
          <section className="reader-news-dates" aria-labelledby="news-dates-title">
            <h2 id="news-dates-title">Trên Ajarline</h2>
            <ReaderDates publishedAt={news.publishedAt} updatedAt={news.updatedAt} />
          </section>
          <NewsSourceBlock source={news.source} />
        </aside>
      </div>
    </>
  )
}
