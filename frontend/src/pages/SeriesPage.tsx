import { Link, useParams } from 'react-router'

import { articlePath } from '../features/article-reading/articleRoutes'
import { MarkdownRenderer } from '../features/content-rendering/MarkdownRenderer'
import { SeriesModuleAccordion } from '../features/learning-navigation/components/SeriesModuleAccordion'
import { SeriesModuleMap } from '../features/learning-navigation/components/SeriesModuleMap'
import { useOpenModules } from '../features/learning-navigation/components/useOpenModules'
import { seriesIndexPath } from '../features/learning-navigation/learningRoutes'
import type { PublicSeries } from '../features/learning-navigation/model/publicSeries'
import { usePublicSeries } from '../features/learning-navigation/usePublicSeries'
import { TopicChips } from '../features/topic-browsing/components/TopicChips'
import { illustrations } from '../shared/assets/illustrations'
import { ArrowRightIcon } from '../shared/ui/ArrowRightIcon'
import { Breadcrumbs } from '../shared/ui/Breadcrumbs'
import { PublishDates } from '../shared/ui/PublishDates'
import { ReaderPage } from '../shared/ui/ReaderPage'
import { ReaderStateBlock } from '../shared/ui/ReaderStateBlock'
import { NotFoundPage } from './NotFoundPage'
import './SeriesPage.css'

const NOTE_TEXT = 'Có thứ tự đề xuất, nhưng không bắt buộc học theo một tiến độ cố định.'

export function SeriesPage() {
  const { slug = '' } = useParams()
  const { state, retry } = usePublicSeries(slug)

  switch (state.status) {
    case 'loading':
      return (
        <ReaderPage width="hub">
          <ReaderStateBlock kind="loading" text="Đang tải Series…" />
        </ReaderPage>
      )
    case 'not-found':
      return <NotFoundPage />
    case 'failed':
      return (
        <ReaderPage width="hub">
          <ReaderStateBlock kind="error" text="Không tải được Series do lỗi kết nối hoặc máy chủ." onRetry={retry} />
        </ReaderPage>
      )
    case 'found':
      return (
        <ReaderPage width="full">
          <SeriesHome series={state.series} />
        </ReaderPage>
      )
  }
}

/**
 * Series Home: a night head with the record slip that starts the Series, the
 * overview beside a map of the route, then the Modules as stations that end
 * with ways to go on. The styles are in SeriesPage.css.
 */
function SeriesHome({ series }: { series: PublicSeries }) {
  const view = useOpenModules(series.modules)
  const firstModule = series.modules[0]
  const firstArticle = firstModule.articles[0]
  const articleCount = series.modules.reduce((sum, item) => sum + item.articles.length, 0)

  return (
    <div className="reader-learning reader-series-home">
      <title>{`${series.title} · Ajarline`}</title>
      <header className="series-head">
        <div className="shell head-grid">
          <div>
            <Breadcrumbs
              items={[{ label: 'Trang chủ', to: '/' }, { label: 'Series', to: seriesIndexPath() }, { label: series.title }]}
            />
            <p className="kicker">Series · lộ trình có thứ tự</p>
            <h1 id="series-title">{series.title}</h1>
            <p className="lead">{series.summary}</p>
          </div>
          <aside aria-labelledby="series-start-title" className="slip">
            <h2 className="slip-title" id="series-start-title">
              Bắt đầu Series
            </h2>
            <p className="start-count">
              {series.modules.length} Module · {articleCount} bài viết
            </p>
            <dl>
              {series.topics.length > 0 && (
                <>
                  <dt>Chủ đề</dt>
                  <dd>
                    <TopicChips label="Chủ đề của Series" topics={series.topics} />
                  </dd>
                </>
              )}
              <dt>Ngày</dt>
              <dd>
                <PublishDates publishedAt={series.publishedAt} updatedAt={series.updatedAt} />
              </dd>
            </dl>
            <p className="start-note">{NOTE_TEXT}</p>
            <Link
              className="start-button"
              to={articlePath(firstArticle.slug)}
              aria-label={`Đọc bài đầu tiên: ${firstArticle.title}`}
            >
              <span>Đọc bài đầu tiên</span>
              <ArrowRightIcon />
            </Link>
            <p className="start-hint">
              Bài {firstModule.position}.{firstArticle.position} · <b>{firstArticle.title}</b>, trong {firstModule.title}
            </p>
            <a className="start-route" href="#modules">
              Xem lộ trình các Module
            </a>
          </aside>
        </div>
        <img
          alt=""
          className="series-scene"
          decoding="async"
          fetchPriority="high"
          height="200"
          src={illustrations.seriesHomeHead}
          width="720"
        />
      </header>
      <div className="series-body">
        <div className="shell body-grid">
          <section aria-labelledby="series-overview-title" className="overview">
            <p className="section-label" id="series-overview-title">
              Giới thiệu Series
            </p>
            <MarkdownRenderer markdown={series.overviewMarkdown} linkBehavior="navigate" media={series.media} />
          </section>
          <div className="map-column">
            <SeriesModuleMap modules={series.modules} onGo={view.open} />
          </div>
        </div>
      </div>
      <SeriesModuleAccordion modules={series.modules} view={view} />
    </div>
  )
}
