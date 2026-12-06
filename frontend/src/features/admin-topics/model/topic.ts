import { sameMedia, type MediaRef } from '../../../shared/media/mediaRef'

/** One Topic as the Admin API returns it, active or not. */
export interface TopicAdminItem {
  id: string
  slug: string
  name: string
  description: string | null
  active: boolean
  /** The chosen picture, or `null` when the Topic uses the shared template. */
  pictureMediaId: string | null
  /** The picture to show in the form. Read-only: a request body has no such key. */
  picture: MediaRef | null
  createdAt: string
  updatedAt: string
}

/** Text, switch and picture values of the Topic form. */
export interface TopicFields {
  slug: string
  name: string
  description: string
  active: boolean
  /** The chosen picture. Its id goes in the body; the rest draws the preview. */
  picture: MediaRef | null
}

/** A new Topic starts active, so it can be assigned right away. */
export const EMPTY_TOPIC_FIELDS: TopicFields = { slug: '', name: '', description: '', active: true, picture: null }

/** Full request body of create. Every field is required; description and picture may be null. */
export interface TopicCreatable {
  slug: string
  name: string
  description: string | null
  active: boolean
  pictureMediaId: string | null
}

/**
 * Builds the create body. An empty description is sent as null, which is how
 * the server stores it. Slug and name go as typed; the server normalizes them.
 */
export function toCreatable(fields: TopicFields): TopicCreatable {
  return {
    slug: fields.slug,
    name: fields.name,
    description: fields.description === '' ? null : fields.description,
    active: fields.active,
    pictureMediaId: fields.picture?.id ?? null,
  }
}

export function sameTopicFields(left: TopicFields, right: TopicFields): boolean {
  return (
    left.slug === right.slug &&
    left.name === right.name &&
    left.description === right.description &&
    left.active === right.active &&
    sameMedia(left.picture, right.picture)
  )
}

/** Form values of an existing Topic. The slug is shown but never sent. */
export function fieldsOf(topic: TopicAdminItem): TopicFields {
  return {
    slug: topic.slug,
    name: topic.name,
    description: topic.description ?? '',
    active: topic.active,
    picture: topic.picture,
  }
}

/** Full request body of update. It has no slug: a Topic slug never changes. */
export interface TopicEditable {
  name: string
  description: string | null
  active: boolean
  pictureMediaId: string | null
}

export function toEditable(fields: TopicFields): TopicEditable {
  return {
    name: fields.name,
    description: fields.description === '' ? null : fields.description,
    active: fields.active,
    pictureMediaId: fields.picture?.id ?? null,
  }
}
