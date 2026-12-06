import { Link, useParams } from 'react-router'

import { articlePath } from '../features/article-reading/articleRoutes'
import { MarkdownRenderer } from '../features/content-rendering/MarkdownRenderer'
import { seriesIndexPath, seriesPath } from '../features/learning-navigation/learningRoutes'
import type { ModuleArticleItem, PublicModule } from '../features/learning-navigation/model/publicModule'
import { usePublicModule } from '../features/learning-navigation/usePublicModule'
import { TopicChips } from '../features/topic-browsing/components/TopicChips'
import { illustrations } from '../shared/assets/illustrations'
import { ArrowRightIcon } from '../shared/ui/ArrowRightIcon'
import { Breadcrumbs } from '../shared/ui/Breadcrumbs'
import { PublishDates } from '../shared/ui/PublishDates'
import { ReaderPage } from '../shared/ui/ReaderPage'
import { ReaderStateBlock } from '../shared/ui/ReaderStateBlock'
import { NotFoundPage } from './NotFoundPage'
import './ModulePage.css'

function twoDigits(value: number): string {
  return String(value).padStart(2, '0')
}

export function ModulePage() {
  const { slug = '' } = useParams()
  const { state, retry } = usePublicModule(slug)

  switch (state.status) {
    case 'loading':
      return (
        <ReaderPage width="reading">
          <ReaderStateBlock kind="loading" text="Đang tải Module…" />
        </ReaderPage>
      )
    case 'not-found':
      return <NotFoundPage />
    case 'failed':
      return (
        <ReaderPage width="reading">
          <ReaderStateBlock kind="error" text="Không tải được Module do lỗi kết nối hoặc máy chủ." onRetry={retry} />
        </ReaderPage>
      )
    case 'found':
      return (
        <ReaderPage width="full">
          <ModuleHome module={state.module} />
        </ReaderPage>
      )
  }
}

/**
 * Module Home: the head with the record slip that starts the Module, then the
 * Articles (what to read) beside the overview (its context). The path, the
 * Series line and the way on show only when the Series is public: a hidden
 * Series leaves no trace. The response has no position of the Module itself,
 * so there is no "Module 01" and no "next Module" (reference gap B1, Q7).
 * The styles are in ModulePage.css.
 */
function ModuleHome({ module }: { module: PublicModule }) {
  const series = module.series

  return (
    <div className="reader-learning reader-module-home">
      <title>{`${module.title} · Ajarline`}</title>
      <header className="module-head lamp-head">
        <div className="shell side-grid">
          <div>
            <p className="kicker">
              <img alt="" decoding="async" height="40" src={illustrations.spotModule} width="40" />
              {series === null ? 'Module' : 'Module trong Series'}
            </p>
            {series !== null && (
              <Breadcrumbs
                items={[
                  { label: 'Trang chủ', to: '/' },
                  { label: 'Series', to: seriesIndexPath() },
                  { label: series.title, to: seriesPath(series.slug) },
                  { label: module.title },
                ]}
              />
            )}
            <h1 id="module-title">{module.title}</h1>
            <p className="lead">{module.summary}</p>
          </div>
          <ModuleSlip module={module} />
        </div>
      </header>
      <div className="module-body">
        {/* The Articles come first in the DOM, so a narrow window offers them right after the slip. */}
        <div className="shell side-grid body-grid">
          <section aria-labelledby="readings-heading" className="readings" id="articles">
            <div className="readings-head">
              <h2 id="readings-heading">Các bài viết trong Module</h2>
              <p>
                {module.articles.length} bài, xếp theo thứ tự đọc đề xuất. Bạn có thể mở thẳng bài mình cần.
              </p>
            </div>
            <ol className="lessons">
              {module.articles.map((article) => (
                <ArticleRow key={article.id} article={article} />
              ))}
            </ol>
          </section>
          <section aria-labelledby="module-overview-title" className="overview">
            <p className="section-label" id="module-overview-title">
              Giới thiệu Module
            </p>
            <MarkdownRenderer markdown={module.overviewMarkdown} linkBehavior="navigate" media={module.media} />
          </section>
        </div>
      </div>
      {series !== null && (
        <section aria-labelledby="onward-title" className="onward">
          <div className="shell">
            <div className="onward-box">
              <div>
                <div className="onward-top">
                  <img alt="" decoding="async" height="48" loading="lazy" src={illustrations.spotModule} width="48" />
                  <div>
                    <span className="onward-label">Đi tiếp trong Series</span>
                    <h2 id="onward-title">{series.title}</h2>
                  </div>
                </div>
                <p>
                  Module này là một trạm trong lộ trình của Series. Các Module khác, theo thứ tự đề xuất, nằm ở trang
                  Series.
                </p>
                <Link className="button-line" to={seriesPath(series.slug)}>
                  Xem các Module khác
                  <ArrowRightIcon />
                </Link>
              </div>
              <img
                alt=""
                className="onward-scene"
                decoding="async"
                height="200"
                loading="lazy"
                src={illustrations.seriesHomeHead}
                width="720"
              />
            </div>
          </div>
        </section>
      )}
    </div>
  )
}

/** The record slip: the Series, Topics and dates of the Module, and the way to its first Article. */
function ModuleSlip({ module }: { module: PublicModule }) {
  const first = module.articles[0]

  return (
    <aside aria-labelledby="module-slip-title" className="desk">
      <img
        alt=""
        className="desk-scene"
        decoding="async"
        fetchPriority="high"
        height="140"
        src={illustrations.moduleHead}
        width="560"
      />
      <div className="slip">
        <h2 className="slip-title" id="module-slip-title">
          Phiếu Module
        </h2>
        <dl>
          {module.series !== null && (
            <>
              <dt>Thuộc Series</dt>
              <dd>
                <Link to={seriesPath(module.series.slug)}>{module.series.title}</Link>
              </dd>
            </>
          )}
          {module.topics.length > 0 && (
            <>
              <dt>Chủ đề</dt>
              <dd>
                <TopicChips label="Chủ đề của Module" topics={module.topics} />
              </dd>
            </>
          )}
          <dt>Ngày</dt>
          <dd>
            <PublishDates publishedAt={module.publishedAt} updatedAt={module.updatedAt} />
          </dd>
        </dl>
        <Link
          aria-label={`Bắt đầu từ bài ${twoDigits(first.position)}: ${first.title}`}
          className="start-button"
          to={articlePath(first.slug)}
        >
          <span>Bắt đầu từ bài {twoDigits(first.position)}</span>
          <ArrowRightIcon />
        </Link>
        <p className="start-hint">
          Bài đầu trong {module.articles.length} bài: <b>{first.title}</b>
        </p>
      </div>
    </aside>
  )
}

/**
 * One Article of the Module. The whole row is the link; its name is the title
 * and the summary describes it.
 */
function ArticleRow({ article }: { article: ModuleArticleItem }) {
  const titleId = `module-article-${article.id}-title`
  const summaryId = `module-article-${article.id}-summary`

  return (
    <li className="lesson">
      <Link aria-describedby={summaryId} aria-labelledby={titleId} to={articlePath(article.slug)}>
        <span aria-hidden="true" className="lesson-icon">
          <img alt="" decoding="async" height="44" loading="lazy" src={illustrations.spotArticle} width="44" />
        </span>
        <span>
          <span className="lesson-no">Bài {twoDigits(article.position)}</span>
          <span className="lesson-title" id={titleId}>
            {article.title}
          </span>
          <span className="lesson-summary" id={summaryId}>
            {article.summary}
          </span>
        </span>
      </Link>
    </li>
  )
}
