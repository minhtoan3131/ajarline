import { useState, type FormEvent } from 'react'

import { AdminDialog } from '../../../shared/ui/AdminDialog'
import { AdminStateBlock } from '../../../shared/ui/AdminStateBlock'
import { describeMediaEmpty, NO_MEDIA_FILTER, type MediaListQuery } from '../model/mediaListState'
import type { MediaAdmin, MediaPage } from '../types'
import { useAdminMediaList, type MediaListLoad } from '../useAdminMediaList'
import { MediaGrid } from './MediaGrid'
import { MediaLicenseFilter } from './MediaLicenseFilter'
import { MediaSearchBox } from './MediaSearchBox'
import { MediaUploadDialog } from './MediaUploadDialog'

export interface MediaPickerProps {
  /** Called once with the image the Admin chose, or with the image just uploaded. */
  onSelect: (media: MediaAdmin) => void
  onClose: () => void
}

/**
 * Dialog to choose one image of the library. It only reports the choice: it
 * saves nothing, and it never edits or deletes an image.
 */
export function MediaPicker({ onSelect, onClose }: MediaPickerProps) {
  const [query, setQuery] = useState<MediaListQuery>(NO_MEDIA_FILTER)
  const { load, reload } = useAdminMediaList(query)
  const [uploading, setUploading] = useState(false)

  // The dialogs sit in portals, but React still sends their submit events up to the
  // form that holds the picker. Stop them here so a search never saves that form.
  function keepSubmitHere(event: FormEvent) {
    event.stopPropagation()
  }

  return (
    <div onSubmit={keepSubmitHere}>
      <AdminDialog title="Chọn ảnh" size="large" onClose={onClose}>
        <div className="content-filters">
          <MediaSearchBox key={query.q} initial={query.q} onSearch={(q) => setQuery({ ...query, q, page: 0 })} />
          <div className="content-filter-grid">
            <MediaLicenseFilter
              selected={query.licenses}
              onChange={(licenses) => setQuery({ ...query, licenses, page: 0 })}
            />
          </div>
          <button type="button" className="admin-button" onClick={() => setUploading(true)}>
            Tải ảnh mới
          </button>
        </div>
        <PickerBody
          query={query}
          load={load}
          onRetry={reload}
          onShow={setQuery}
          onSelect={onSelect}
          onUpload={() => setUploading(true)}
        />
      </AdminDialog>
      {uploading && (
        <MediaUploadDialog
          onClose={() => setUploading(false)}
          onUploaded={(result) => {
            // A repeated image answers 200 with the old one. It is chosen the same way.
            setUploading(false)
            onSelect(result.media)
          }}
        />
      )}
    </div>
  )
}

interface PickerBodyProps {
  query: MediaListQuery
  load: MediaListLoad
  onRetry: () => void
  onShow: (query: MediaListQuery) => void
  onSelect: (media: MediaAdmin) => void
  onUpload: () => void
}

function PickerBody({ query, load, onRetry, onShow, onSelect, onUpload }: PickerBodyProps) {
  switch (load.status) {
    case 'loading':
      return <AdminStateBlock kind="loading" text="Đang tải thư viện ảnh…" />
    case 'failed':
      return (
        <AdminStateBlock
          kind="error"
          text="Không tải được thư viện ảnh do lỗi kết nối hoặc máy chủ."
          onRetry={onRetry}
        />
      )
    case 'found':
      return <PickerResults query={query} page={load.page} onShow={onShow} onSelect={onSelect} onUpload={onUpload} />
  }
}

interface PickerResultsProps {
  query: MediaListQuery
  page: MediaPage
  onShow: (query: MediaListQuery) => void
  onSelect: (media: MediaAdmin) => void
  onUpload: () => void
}

function PickerResults({ query, page, onShow, onSelect, onUpload }: PickerResultsProps) {
  switch (describeMediaEmpty(query, page)) {
    case 'library-empty':
      return (
        <AdminStateBlock kind="empty" text="Thư viện chưa có ảnh nào.">
          <button type="button" className="admin-button admin-button-primary" onClick={onUpload}>
            Tải ảnh mới
          </button>
        </AdminStateBlock>
      )
    case 'no-match':
      return (
        <AdminStateBlock kind="empty" text="Không có ảnh nào khớp bộ lọc.">
          <button type="button" className="admin-button" onClick={() => onShow(NO_MEDIA_FILTER)}>
            Bỏ lọc
          </button>
        </AdminStateBlock>
      )
    case 'past-end':
      return (
        <AdminStateBlock kind="empty" text="Trang này không còn ảnh.">
          <button type="button" className="admin-button" onClick={() => onShow({ ...query, page: 0 })}>
            Về trang đầu
          </button>
        </AdminStateBlock>
      )
    case null:
      return (
        <>
          <MediaGrid items={page.items} onSelect={onSelect} />
          <div className="media-picker-pager">
            <button
              type="button"
              className="admin-button"
              disabled={page.page === 0}
              onClick={() => onShow({ ...query, page: page.page - 1 })}
            >
              Trang trước
            </button>
            <span>
              Trang {page.page + 1} / {page.totalPages}
            </span>
            <button
              type="button"
              className="admin-button"
              disabled={page.page + 1 >= page.totalPages}
              onClick={() => onShow({ ...query, page: page.page + 1 })}
            >
              Trang sau
            </button>
          </div>
        </>
      )
  }
}
