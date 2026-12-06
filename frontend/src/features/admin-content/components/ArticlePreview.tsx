import { EMPTY_MEDIA, type MediaDictionary } from '../../../shared/media/mediaDictionary'
import { MarkdownRenderer } from '../../content-rendering/MarkdownRenderer'
import type { ArticleFields } from '../model/article'

export interface ArticlePreviewProps {
  fields: ArticleFields
  /** The images of the body that the editor knows. An unknown image shows a fallback. */
  media?: MediaDictionary
}

/**
 * Renders the current, possibly unsaved, editor values.
 * It reads values only; it never saves, publishes or changes editor state.
 * Links keep the editor in place so unsaved text is never lost.
 */
export function ArticlePreview({ fields, media = EMPTY_MEDIA }: ArticlePreviewProps) {
  return (
    <div className="article-preview">
      {fields.title !== '' && <h2 className="article-preview-title">{fields.title}</h2>}
      {fields.summary !== '' && <p className="article-preview-summary">{fields.summary}</p>}
      <MarkdownRenderer markdown={fields.bodyMarkdown} linkBehavior="preview" media={media} />
    </div>
  )
}
