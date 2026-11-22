import { ReaderBreadcrumb, type BreadcrumbItem } from '../../../shared/ui/ReaderBreadcrumb'
import { articlePath } from '../../article-reading/articleRoutes'
import { seriesIndexPath } from '../learningRoutes'
import type { ArticleLearningContext } from '../model/articleLearningContext'

/** Where this Article sits in the learning path. It shows ranks, never a total. */
export function ArticleLearningTrail({
  context,
  article,
}: {
  context: ArticleLearningContext
  article: { slug: string; title: string }
}) {
  const rank = [context.module.position === null ? null : `Module ${context.module.position}`, `Bài ${context.ownRank}`]
    .filter((part): part is string => part !== null)
    .join(' · ')
  const items: BreadcrumbItem[] = [
    ...(context.series === null
      ? []
      : [
          { label: 'Series', path: seriesIndexPath() },
          { label: context.series.title, path: context.series.path },
        ]),
    { label: context.module.title, path: context.module.path },
    { label: article.title, path: articlePath(article.slug) },
  ]

  return <ReaderBreadcrumb items={items} label="Vị trí trong lộ trình học" note={rank} />
}
