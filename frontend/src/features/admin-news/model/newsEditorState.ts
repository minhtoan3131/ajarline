import type { PublicationState, Versioned } from '../../admin-content/model/article'
import { EMPTY_MEDIA, type MediaDictionary } from '../../../shared/media/mediaDictionary'
import type { MediaRef } from '../../../shared/media/mediaRef'
import type { EditorNotice, PendingMutation } from '../../admin-content/model/articleEditorState'
import {
  EMPTY_NEWS_FIELDS,
  fieldsOf,
  sameFields,
  type NewsAdminDetail,
  type NewsFields,
  type NewsTextField,
} from './news'
import type { NewsEditorFailure } from './newsEditorFailure'

/**
 * Editor state in three independent parts: the canonical server version
 * (`current`), the local form (`fields` against `baseline`) and the running
 * mutation (`pending`, `failure`, `notice`).
 */
export interface NewsEditorState {
  current: Versioned<NewsAdminDetail> | null
  baseline: NewsFields
  fields: NewsFields
  /** The images the preview can draw: those of the saved News item, and those the Admin just inserted. Not a form value. */
  media: MediaDictionary
  pending: PendingMutation | null
  submitted: NewsFields | null
  failure: NewsEditorFailure | null
  notice: EditorNotice | null
}

export type NewsEditorAction =
  | { type: 'field-changed'; field: NewsTextField; value: string }
  | { type: 'topics-changed'; topicIds: string[] }
  | { type: 'cover-changed'; cover: MediaRef | null }
  | { type: 'image-inserted'; media: MediaRef }
  | { type: 'mutation-started'; pending: PendingMutation; submitted: NewsFields | null }
  | { type: 'news-saved'; news: Versioned<NewsAdminDetail>; notice: EditorNotice }
  | { type: 'news-reloaded'; news: Versioned<NewsAdminDetail> }
  | { type: 'publication-changed'; publication: Versioned<PublicationState>; notice: EditorNotice }
  | { type: 'mutation-failed'; failure: NewsEditorFailure }

export interface NewsEditorStart {
  initial: Versioned<NewsAdminDetail> | null
  initialNotice: EditorNotice | null
}

export function createNewsEditorState({ initial, initialNotice }: NewsEditorStart): NewsEditorState {
  const fields = initial === null ? EMPTY_NEWS_FIELDS : fieldsOf(initial.value)
  return {
    current: initial,
    baseline: fields,
    fields,
    media: initial?.value.media ?? EMPTY_MEDIA,
    pending: null,
    submitted: null,
    failure: null,
    notice: initialNotice,
  }
}

export function isDirty(state: NewsEditorState): boolean {
  return !sameFields(state.fields, state.baseline)
}

const SOURCE_FIELDS: ReadonlySet<string> = new Set(['sourceName', 'sourceUrl', 'sourcePublishedAt'])

/** True when editing `field` answers the error: the field itself, or any part of the source block. */
function answersFailure(failure: NewsEditorFailure | null, field: keyof NewsFields): boolean {
  if (failure?.kind !== 'field') {
    return false
  }
  return failure.field === field || (failure.field === 'source' && SOURCE_FIELDS.has(field))
}

export function newsEditorReducer(state: NewsEditorState, action: NewsEditorAction): NewsEditorState {
  switch (action.type) {
    case 'field-changed':
      return {
        ...state,
        fields: { ...state.fields, [action.field]: action.value },
        // Editing the field that had an error clears that error only.
        failure: answersFailure(state.failure, action.field) ? null : state.failure,
        notice: null,
      }
    case 'topics-changed':
      return {
        ...state,
        fields: { ...state.fields, topicIds: action.topicIds },
        failure: answersFailure(state.failure, 'topicIds') ? null : state.failure,
        notice: null,
      }
    case 'cover-changed':
      return {
        ...state,
        fields: { ...state.fields, cover: action.cover },
        failure: answersFailure(state.failure, 'cover') ? null : state.failure,
        notice: null,
      }
    case 'image-inserted':
      return { ...state, media: { ...state.media, [action.media.id.toLowerCase()]: action.media } }
    case 'mutation-started':
      return { ...state, pending: action.pending, submitted: action.submitted, failure: null, notice: null }
    case 'news-saved': {
      const canonical = fieldsOf(action.news.value)
      // Text typed while the request was running must not be lost.
      const untouched = state.submitted !== null && sameFields(state.fields, state.submitted)
      return {
        ...state,
        current: action.news,
        baseline: canonical,
        fields: untouched ? canonical : state.fields,
        // An image inserted while the request ran is not in the saved version yet. Keep it for the preview.
        media: untouched ? action.news.value.media : { ...state.media, ...action.news.value.media },
        pending: null,
        submitted: null,
        notice: action.notice,
      }
    }
    case 'news-reloaded': {
      const canonical = fieldsOf(action.news.value)
      return {
        ...state,
        current: action.news,
        baseline: canonical,
        fields: canonical,
        media: action.news.value.media,
        pending: null,
        submitted: null,
        failure: null,
        notice: 'reloaded',
      }
    }
    case 'publication-changed': {
      if (state.current === null) {
        return state
      }
      const { value, etag } = action.publication
      // Publication changes state and revision only; content fields stay.
      return {
        ...state,
        current: {
          etag,
          value: {
            ...state.current.value,
            status: value.status,
            revision: value.revision,
            publishedAt: value.publishedAt,
            unpublishedAt: value.unpublishedAt,
            updatedAt: value.updatedAt,
          },
        },
        pending: null,
        notice: action.notice,
      }
    }
    case 'mutation-failed': {
      // The image is gone from the library. The form drops it and keeps every other value.
      const imageGone = action.failure.kind === 'field' && action.failure.field === 'cover'
      return {
        ...state,
        pending: null,
        submitted: null,
        failure: action.failure,
        fields: imageGone ? { ...state.fields, cover: null } : state.fields,
      }
    }
  }
}
