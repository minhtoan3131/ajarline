import type { PublicationStatus } from '../../admin-content/model/article'
import type { MediaDictionary } from '../../../shared/media/mediaDictionary'
import type { MediaRef } from '../../../shared/media/mediaRef'
import { learningFieldsOf, type LearningChild, type LearningFields, type LearningPayload } from './learning'

/** Full request body of create and update. Update replaces every field. */
export interface SeriesEditable extends LearningPayload {
  /** The chosen cover, or `null` for none. The key is always present. */
  coverMediaId: string | null
}

export interface SeriesAdminDetail extends SeriesEditable {
  id: string
  type: 'series'
  status: PublicationStatus
  revision: number
  publishedAt: string | null
  unpublishedAt: string | null
  createdAt: string
  updatedAt: string
  /** The cover to show in the form. Read-only: a PUT body has no such key. */
  cover: MediaRef | null
  /** Modules in order, every status. Read-only: a PUT body has no such key. */
  modules: LearningChild[]
  /** The images of the overview, for the preview. Read-only: a PUT body has no such key. */
  media: MediaDictionary
}

/** Form values of a saved Series. The cover keeps its picture for the preview. */
export function seriesFieldsOf(detail: SeriesAdminDetail): LearningFields {
  return { ...learningFieldsOf(detail), cover: detail.cover }
}

/**
 * Builds the request body. Empty optional text is sent as null, which is how
 * the server stores it, so saving an unchanged form stays a no-op.
 */
export function toSeriesEditable(fields: LearningFields): SeriesEditable {
  return {
    title: fields.title,
    slug: fields.slug,
    summary: fields.summary === '' ? null : fields.summary,
    overviewMarkdown: fields.overviewMarkdown === '' ? null : fields.overviewMarkdown,
    topicIds: [...fields.topicIds],
    coverMediaId: fields.cover?.id ?? null,
  }
}
