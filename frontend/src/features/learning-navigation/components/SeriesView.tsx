import { Link } from 'react-router'

import { ReaderBreadcrumb } from '../../../shared/ui/ReaderBreadcrumb'
import { ReaderDates } from '../../../shared/ui/ReaderDates'
import { ReaderPageHeader } from '../../../shared/ui/ReaderPageHeader'
import { MarkdownRenderer } from '../../content-rendering/MarkdownRenderer'
import { TopicChips } from '../../topic-browsing/components/TopicChips'
import { seriesIndexPath, seriesPath } from '../learningRoutes'
import type { PublicSeries } from '../model/publicSeries'
import { SeriesModuleAccordion } from './SeriesModuleAccordion'

/** Series page: path, header, overview, then the public Modules with their Articles in order. */
export function SeriesView({ series }: { series: PublicSeries }) {
  return (
    <section className="reader-browse" aria-labelledby="series-title">
      <title>{`${series.title} · Ajarline`}</title>
      <ReaderBreadcrumb
        items={[
          { label: 'Series', path: seriesIndexPath() },
          { label: series.title, path: seriesPath(series.slug) },
        ]}
      />
      <ReaderPageHeader eyebrow="Lộ trình học" title={series.title} titleId="series-title" lead={series.summary}>
        <TopicChips topics={series.topics} label="Chủ đề của Series" />
        <div className="reader-page-meta">
          <ReaderDates publishedAt={series.publishedAt} updatedAt={series.updatedAt} />
          <p>{series.modules.length} Module</p>
        </div>
      </ReaderPageHeader>
      <div className="reader-article-body reader-learning-overview reader-series-overview">
        <MarkdownRenderer markdown={series.overviewMarkdown} linkBehavior="navigate" />
      </div>
      <section className="reader-content-group" aria-labelledby="series-modules-title">
        <h2 id="series-modules-title">Lộ trình Module</h2>
        <SeriesModuleAccordion modules={series.modules} />
      </section>
      <p className="reader-page-back">
        <Link to={seriesIndexPath()}>Tất cả Series</Link>
      </p>
    </section>
  )
}
