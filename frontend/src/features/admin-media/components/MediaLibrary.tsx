import { useMemo, useState } from 'react'
import { Link, useLocation, useNavigate, useSearchParams } from 'react-router'

import { AdminStateBlock } from '../../../shared/ui/AdminStateBlock'
import { Pagination } from '../../../shared/ui/Pagination'
import type { UploadResult } from '../api/adminMediaApi'
import { mediaLibraryPath } from '../mediaRoutes'
import {
  describeMediaEmpty,
  isMediaFiltered,
  NO_MEDIA_FILTER,
  parseMediaListQuery,
  type MediaListQuery,
} from '../model/mediaListState'
import { mediaNoticeFrom, type MediaNotice } from '../model/mediaNotice'
import type { MediaPage } from '../types'
import { useAdminMediaList, type MediaListLoad } from '../useAdminMediaList'
import { MediaGrid } from './MediaGrid'
import { MediaLicenseFilter } from './MediaLicenseFilter'
import { MediaNoticeBar } from './MediaMessages'
import { MediaSearchBox } from './MediaSearchBox'
import { MediaUploadDialog } from './MediaUploadDialog'

/** Media library screen: filters, the grid of images and the upload dialog. */
export function MediaLibrary() {
  const [searchParams] = useSearchParams()
  const navigate = useNavigate()
  const location = useLocation()
  // One object per URL, so the hook loads once per URL and not once per render.
  const query = useMemo(() => parseMediaListQuery(searchParams), [searchParams])
  const { load, reload } = useAdminMediaList(query)
  const [uploading, setUploading] = useState(false)
  const [notice, setNotice] = useState<MediaNotice | null>(() => mediaNoticeFrom(location.state))

  function show(next: MediaListQuery) {
    setNotice(null)
    void navigate(mediaLibraryPath(next))
  }

  function handleUploaded(result: UploadResult) {
    setUploading(false)
    if (!result.created) {
      setNotice({ kind: 'duplicate', id: result.media.id })
      return
    }
    setNotice({ kind: 'uploaded' })
    // The new image is the newest, so it is on the first page of the unfiltered library.
    if (isMediaFiltered(query) || query.page > 0) {
      void navigate(mediaLibraryPath(NO_MEDIA_FILTER))
    } else {
      reload()
    }
  }

  return (
    <section>
      <header className="admin-page-header">
        <h1>Thư viện ảnh</h1>
        <button type="button" className="admin-button admin-button-primary" onClick={() => setUploading(true)}>
          Tải ảnh lên
        </button>
      </header>
      <div className="content-filters">
        <MediaSearchBox key={query.q} initial={query.q} onSearch={(q) => show({ ...query, q, page: 0 })} />
        <div className="content-filter-grid">
          <MediaLicenseFilter selected={query.licenses} onChange={(licenses) => show({ ...query, licenses, page: 0 })} />
        </div>
        <p className="admin-field-hint">Không chọn giấy phép nào nghĩa là lấy tất cả.</p>
      </div>
      {notice !== null && <MediaNoticeBar notice={notice} />}
      <MediaLibraryBody
        query={query}
        load={load}
        onRetry={reload}
        onShow={show}
        onUpload={() => setUploading(true)}
      />
      {uploading && <MediaUploadDialog onClose={() => setUploading(false)} onUploaded={handleUploaded} />}
    </section>
  )
}

interface MediaLibraryBodyProps {
  query: MediaListQuery
  load: MediaListLoad
  onRetry: () => void
  onShow: (query: MediaListQuery) => void
  onUpload: () => void
}

function MediaLibraryBody({ query, load, onRetry, onShow, onUpload }: MediaLibraryBodyProps) {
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
      return <MediaResults query={query} page={load.page} onShow={onShow} onUpload={onUpload} />
  }
}

interface MediaResultsProps {
  query: MediaListQuery
  page: MediaPage
  onShow: (query: MediaListQuery) => void
  onUpload: () => void
}

function MediaResults({ query, page, onShow, onUpload }: MediaResultsProps) {
  switch (describeMediaEmpty(query, page)) {
    case 'library-empty':
      return (
        <AdminStateBlock kind="empty" text="Thư viện chưa có ảnh nào.">
          <button type="button" className="admin-button admin-button-primary" onClick={onUpload}>
            Tải ảnh lên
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
          <Link className="admin-button" to={mediaLibraryPath({ ...query, page: 0 })}>
            Về trang đầu
          </Link>
        </AdminStateBlock>
      )
    case null:
      return (
        <>
          <p className="media-library-count">{page.totalItems} ảnh</p>
          <MediaGrid items={page.items} />
          <Pagination
            page={page.page}
            hasMore={page.page + 1 < page.totalPages}
            pathOf={(next) => mediaLibraryPath({ ...query, page: next })}
          />
        </>
      )
  }
}
