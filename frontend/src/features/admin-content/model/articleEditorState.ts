import {
  EMPTY_FIELDS,
  fieldsOf,
  sameFields,
  type ArticleAdminDetail,
  type ArticleFields,
  type ArticleTextField,
  type Placement,
  type PublicationState,
  type Versioned,
} from './article'
import { EMPTY_MEDIA, type MediaDictionary } from '../../../shared/media/mediaDictionary'
import type { MediaRef } from '../../../shared/media/mediaRef'
import type { EditorFailure } from './editorFailure'

export type PendingMutation = 'saving' | 'reloading' | 'publishing' | 'unpublishing'

export type EditorNotice = 'created' | 'saved' | 'reloaded' | 'published' | 'unpublished'

/**
 * Editor state in three independent parts: the canonical server version
 * (`current`), the local form (`fields` against `baseline`) and the running
 * mutation (`pending`, `failure`, `notice`).
 */
export interface EditorState {
  current: Versioned<ArticleAdminDetail> | null
  baseline: ArticleFields
  fields: ArticleFields
  /** The images the preview can draw: those of the saved Article, and those the Admin just inserted. Not a form value. */
  media: MediaDictionary
  pending: PendingMutation | null
  submitted: ArticleFields | null
  failure: EditorFailure | null
  notice: EditorNotice | null
}

export type EditorAction =
  | { type: 'field-changed'; field: ArticleTextField; value: string }
  | { type: 'topics-changed'; topicIds: string[] }
  | { type: 'placement-changed'; placement: Placement | null }
  | { type: 'image-inserted'; media: MediaRef }
  | { type: 'mutation-started'; pending: PendingMutation; submitted: ArticleFields | null }
  | { type: 'article-saved'; article: Versioned<ArticleAdminDetail>; notice: EditorNotice }
  | { type: 'article-reloaded'; article: Versioned<ArticleAdminDetail> }
  | { type: 'publication-changed'; publication: Versioned<PublicationState>; notice: EditorNotice }
  | { type: 'mutation-failed'; failure: EditorFailure }

export interface EditorStart {
  initial: Versioned<ArticleAdminDetail> | null
  initialNotice: EditorNotice | null
}

export function createEditorState({ initial, initialNotice }: EditorStart): EditorState {
  const fields = initial === null ? EMPTY_FIELDS : fieldsOf(initial.value)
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

export function isDirty(state: EditorState): boolean {
  return !sameFields(state.fields, state.baseline)
}

export function articleEditorReducer(state: EditorState, action: EditorAction): EditorState {
  switch (action.type) {
    case 'field-changed': {
      const failure = state.failure
      // Editing the field that had an error clears that error only.
      const keepFailure = !(failure?.kind === 'field' && failure.field === action.field)
      return {
        ...state,
        fields: { ...state.fields, [action.field]: action.value },
        failure: keepFailure ? failure : null,
        notice: null,
      }
    }
    case 'topics-changed': {
      const failure = state.failure
      // Changing the Topic choice clears the Topic error only.
      const keepFailure = !(failure?.kind === 'field' && failure.field === 'topicIds')
      return {
        ...state,
        fields: { ...state.fields, topicIds: action.topicIds },
        failure: keepFailure ? failure : null,
        notice: null,
      }
    }
    case 'placement-changed': {
      const failure = state.failure
      // Changing the placement clears the placement error only.
      const keepFailure = !(failure?.kind === 'field' && failure.field === 'placement')
      return {
        ...state,
        fields: { ...state.fields, placement: action.placement },
        failure: keepFailure ? failure : null,
        notice: null,
      }
    }
    case 'image-inserted':
      return { ...state, media: { ...state.media, [action.media.id.toLowerCase()]: action.media } }
    case 'mutation-started':
      return { ...state, pending: action.pending, submitted: action.submitted, failure: null, notice: null }
    case 'article-saved': {
      const canonical = fieldsOf(action.article.value)
      // Text typed while the request was running must not be lost.
      const untouched = state.submitted !== null && sameFields(state.fields, state.submitted)
      return {
        ...state,
        current: action.article,
        baseline: canonical,
        fields: untouched ? canonical : state.fields,
        // An image inserted while the request ran is not in the saved version yet. Keep it for the preview.
        media: untouched ? action.article.value.media : { ...state.media, ...action.article.value.media },
        pending: null,
        submitted: null,
        notice: action.notice,
      }
    }
    case 'article-reloaded': {
      const canonical = fieldsOf(action.article.value)
      return {
        ...state,
        current: action.article,
        baseline: canonical,
        fields: canonical,
        media: action.article.value.media,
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
    case 'mutation-failed':
      return { ...state, pending: null, submitted: null, failure: action.failure }
  }
}
