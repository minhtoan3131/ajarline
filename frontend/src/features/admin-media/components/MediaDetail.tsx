import { useRef, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router'

import { AdminStateBlock } from '../../../shared/ui/AdminStateBlock'
import { MEDIA_LIBRARY_PATH } from '../mediaRoutes'
import type { MediaFailure } from '../model/mediaFailure'
import {
  formValuesOf,
  sameMediaForm,
  validateMediaForm,
  type MediaFormErrors,
  type MediaFormField,
  type MediaFormValues,
} from '../model/mediaForm'
import { formatBytes } from '../model/mediaFormat'
import { MEDIA_LICENSE_LABELS, type MediaAdmin } from '../types'
import { useAdminMedia } from '../useAdminMedia'
import { useDeleteMedia } from '../useDeleteMedia'
import { useUpdateMedia } from '../useUpdateMedia'
import { MediaDeleteControl } from './MediaDeleteControl'
import { MediaFields } from './MediaFields'
import { MediaFailureMessage } from './MediaMessages'
import { MediaPreview } from './MediaPreview'
import { MediaUsageList } from './MediaUsageList'

const BACK_LINK_TEXT = '← Thư viện ảnh'
const PREVIEW_SIZES = '(max-width: 52rem) 100vw, 36rem'

/** Media detail screen: loads the image named in the URL. */
export function MediaDetail() {
  const { mediaId = '' } = useParams()
  const { load, replace, reload } = useAdminMedia(mediaId)

  switch (load.status) {
    case 'loading':
      return <AdminStateBlock kind="loading" text="Đang tải ảnh…" />
    case 'failed':
      return (
        <AdminStateBlock kind="error" text="Không tải được ảnh do lỗi kết nối hoặc máy chủ." onRetry={reload} />
      )
    case 'not-found':
      return (
        <AdminStateBlock kind="empty" text="Ảnh này không còn tồn tại.">
          <Link className="admin-button" to={MEDIA_LIBRARY_PATH}>
            Về thư viện ảnh
          </Link>
        </AdminStateBlock>
      )
    case 'found':
      return <MediaDetailBody key={load.media.id} media={load.media} onReplaced={replace} />
  }
}

interface MediaDetailBodyProps {
  media: MediaAdmin
  onReplaced: (media: MediaAdmin) => void
}

function MediaDetailBody({ media, onReplaced }: MediaDetailBodyProps) {
  const navigate = useNavigate()
  const { pending: saving, update } = useUpdateMedia()
  const { pending: deleting, remove } = useDeleteMedia()
  const usagesRef = useRef<HTMLElement>(null)
  const [values, setValues] = useState<MediaFormValues>(() => formValuesOf(media))
  const [errors, setErrors] = useState<MediaFormErrors>({})
  const [failure, setFailure] = useState<MediaFailure | null>(null)
  const [saved, setSaved] = useState(false)
  const busy = saving || deleting
  const dirty = !sameMediaForm(values, formValuesOf(media))

  function changeValues(changes: Partial<MediaFormValues>) {
    setValues((current) => ({ ...current, ...changes }))
    setSaved(false)
    // Editing a box clears the error of that box only.
    setErrors((current) => {
      const next = { ...current }
      for (const field of Object.keys(changes) as MediaFormField[]) {
        delete next[field]
      }
      return next
    })
  }

  function goBackToLibrary(kind: 'deleted' | 'missing') {
    void navigate(MEDIA_LIBRARY_PATH, { state: { notice: { kind } } })
  }

  function showFailure(failed: MediaFailure) {
    if (failed.kind === 'not-found') {
      goBackToLibrary('missing')
    } else if (failed.kind === 'fields') {
      setErrors(failed.fields)
    } else {
      setFailure(failed)
    }
  }

  async function save() {
    if (busy) {
      return
    }
    const found = validateMediaForm(values)
    setFailure(null)
    setSaved(false)
    setErrors(found)
    if (Object.keys(found).length > 0) {
      return
    }
    const outcome = await update(media.id, values)
    if (outcome.status === 'saved') {
      onReplaced(outcome.media)
      setValues(formValuesOf(outcome.media))
      setSaved(true)
      return
    }
    showFailure(outcome.failure)
  }

  async function removeImage() {
    if (busy) {
      return
    }
    setFailure(null)
    setSaved(false)
    const outcome = await remove(media.id)
    if (outcome.status === 'deleted') {
      goBackToLibrary('deleted')
      return
    }
    if (outcome.failure.kind === 'in-use') {
      usagesRef.current?.scrollIntoView({ behavior: 'smooth', block: 'nearest' })
    }
    showFailure(outcome.failure)
  }

  return (
    <section className="media-detail">
      <Link to={MEDIA_LIBRARY_PATH} className="media-detail-back">
        {BACK_LINK_TEXT}
      </Link>
      <header className="admin-page-header">
        <h1>Chi tiết ảnh</h1>
      </header>
      <div className="media-detail-layout">
        <div className="media-detail-picture">
          <MediaPreview media={media} sizes={PREVIEW_SIZES} eager />
        </div>
        <dl className="media-detail-facts">
          <dt>Giấy phép</dt>
          <dd>{MEDIA_LICENSE_LABELS[media.license]}</dd>
          <dt>Loại</dt>
          <dd>{media.kind === 'SVG' ? 'SVG' : media.originalMime}</dd>
          <dt>Kích thước</dt>
          <dd>
            {media.width} × {media.height} px
          </dd>
          <dt>Dung lượng file gốc</dt>
          <dd>{formatBytes(media.bytes)}</dd>
          <dt>Địa chỉ ảnh</dt>
          <dd>
            <a href={media.url}>
              <code>{media.url}</code>
            </a>
          </dd>
          <dt>SHA-256</dt>
          <dd>
            <code>{media.sha256}</code>
          </dd>
          <dt>Tải lên lúc</dt>
          <dd>
            <time dateTime={media.createdAt}>{formatDateTime(media.createdAt)}</time>
          </dd>
          <dt>Sửa lần cuối</dt>
          <dd>
            <time dateTime={media.updatedAt}>{formatDateTime(media.updatedAt)}</time>
          </dd>
        </dl>
      </div>

      <MediaFailureMessage failure={failure} />
      {saved && (
        <p className="admin-notice admin-notice-success" role="status">
          Đã lưu thông tin ảnh.
        </p>
      )}

      <form
        className="media-detail-form"
        noValidate
        onSubmit={(event) => {
          event.preventDefault()
          void save()
        }}
      >
        <h2>Thông tin</h2>
        <MediaFields values={values} errors={errors} disabled={busy} onChange={changeValues} />
        <div className="media-detail-actions">
          <p className="admin-dialog-status" aria-live="polite">
            {dirty ? 'Có thay đổi chưa lưu' : ''}
          </p>
          <button type="submit" className="admin-button admin-button-primary" disabled={busy || !dirty}>
            {saving ? 'Đang lưu…' : 'Lưu'}
          </button>
        </div>
      </form>

      <section ref={usagesRef} className="media-detail-usages" aria-labelledby="media-usages-title">
        <h2 id="media-usages-title">Chỗ đang dùng</h2>
        <MediaUsageList usages={media.usages} />
      </section>

      <div className="media-detail-danger">
        <MediaDeleteControl deleting={deleting} disabled={busy} onDelete={() => void removeImage()} />
      </div>
    </section>
  )
}

function formatDateTime(iso: string): string {
  return new Date(iso).toLocaleString('vi-VN', { dateStyle: 'medium', timeStyle: 'short' })
}
