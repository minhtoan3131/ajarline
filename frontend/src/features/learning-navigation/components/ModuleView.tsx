import { Link } from 'react-router'

import { ReaderBreadcrumb, type BreadcrumbItem } from '../../../shared/ui/ReaderBreadcrumb'
import { ReaderDates } from '../../../shared/ui/ReaderDates'
import { ReaderPageHeader } from '../../../shared/ui/ReaderPageHeader'
import { articlePath } from '../../article-reading/articleRoutes'
import { MarkdownRenderer } from '../../content-rendering/MarkdownRenderer'
import { TopicChips } from '../../topic-browsing/components/TopicChips'
import { modulePath, seriesIndexPath, seriesPath } from '../learningRoutes'
import type { PublicModule } from '../model/publicModule'

/** The path to this Module. It is empty when the Series is hidden. */
function breadcrumbOf(module: PublicModule): BreadcrumbItem[] {
  if (module.series === null) {
    return []
  }
  return [
    { label: 'Series', path: seriesIndexPath() },
    { label: module.series.title, path: seriesPath(module.series.slug) },
    { label: module.title, path: modulePath(module.slug) },
  ]
}

/**
 * Module page: overview and the public Articles in order. The path, the
 * eyebrow and the Series link show only when the Series is public. A hidden
 * Series leaves no trace.
 */
export function ModuleView({ module }: { module: PublicModule }) {
  const series = module.series

  return (
    <section className="reader-browse" aria-labelledby="module-title">
      <title>{`${module.title} · Ajarline`}</title>
      <ReaderBreadcrumb items={breadcrumbOf(module)} />
      <ReaderPageHeader
        eyebrow={series === null ? undefined : `Module trong Series ${series.title}`}
        title={module.title}
        titleId="module-title"
        lead={module.summary}
      >
        <TopicChips topics={module.topics} label="Chủ đề của Module" />
        <div className="reader-page-meta">
          <ReaderDates publishedAt={module.publishedAt} updatedAt={module.updatedAt} />
          <p>{module.articles.length} bài viết</p>
        </div>
      </ReaderPageHeader>
      <div className="reader-article-body reader-learning-overview">
        <MarkdownRenderer markdown={module.overviewMarkdown} linkBehavior="navigate" />
      </div>
      <section className="reader-content-group" aria-labelledby="module-articles-title">
        <h2 id="module-articles-title">Các bài viết</h2>
        <ol className="reader-content-list">
          {module.articles.map((article) => (
            <li key={article.id} className="reader-content-entry">
              <p className="reader-content-context">Bài {article.position}</p>
              <h3>
                <Link to={articlePath(article.slug)}>{article.title}</Link>
              </h3>
              <p className="reader-content-summary">{article.summary}</p>
            </li>
          ))}
        </ol>
      </section>
      {series !== null && (
        <p className="reader-page-back">
          <Link to={seriesPath(series.slug)}>Về Series {series.title}</Link>
        </p>
      )}
    </section>
  )
}
