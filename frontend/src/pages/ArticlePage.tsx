import { useParams } from 'react-router'

import { PublicArticleView } from '../features/article-reading/components/PublicArticleView'
import { usePublicArticle } from '../features/article-reading/usePublicArticle'
import { ArticleLearningTrail } from '../features/learning-navigation/components/ArticleLearningTrail'
import { ArticleSequenceNav } from '../features/learning-navigation/components/ArticleSequenceNav'
import { articleContextOf } from '../features/learning-navigation/model/articleLearningContext'
import { ReaderPage } from '../shared/ui/ReaderPage'
import { ReaderStateBlock } from '../shared/ui/ReaderStateBlock'
import { NotFoundPage } from './NotFoundPage'

export function ArticlePage() {
  const { slug = '' } = useParams()
  const { state, retry } = usePublicArticle(slug)

  switch (state.status) {
    case 'loading':
      return (
        <ReaderPage width="article">
          <ReaderStateBlock kind="loading" text="Đang tải bài viết…" />
        </ReaderPage>
      )
    case 'not-found':
      return <NotFoundPage />
    case 'failed':
      return (
        <ReaderPage width="article">
          <ReaderStateBlock kind="error" text="Không tải được bài viết do lỗi kết nối hoặc máy chủ." onRetry={retry} />
        </ReaderPage>
      )
    case 'found': {
      const context = articleContextOf(state.article)
      return (
        <ReaderPage width="article">
          {context !== null && <ArticleLearningTrail context={context} article={state.article} />}
          <PublicArticleView article={state.article} />
          <ArticleSequenceNav previous={state.article.previousArticle} next={state.article.nextArticle} />
        </ReaderPage>
      )
    }
  }
}
