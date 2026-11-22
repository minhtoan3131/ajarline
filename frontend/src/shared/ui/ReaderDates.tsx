import { formatReaderDate } from '../lib/formatReaderDate'

/**
 * Publish date and, when it is a different day, the update date. The two days
 * are compared after formatting, so they follow Vietnam time.
 */
export function ReaderDates({ publishedAt, updatedAt }: { publishedAt: string; updatedAt: string }) {
  const published = formatReaderDate(publishedAt)
  const updated = formatReaderDate(updatedAt)

  return (
    <p className="reader-dates">
      Xuất bản <time dateTime={publishedAt}>{published}</time>
      {updated !== published && (
        <>
          {' · Cập nhật '}
          <time dateTime={updatedAt}>{updated}</time>
        </>
      )}
    </p>
  )
}
