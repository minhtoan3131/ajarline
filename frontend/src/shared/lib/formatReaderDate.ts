const READER_DATE = new Intl.DateTimeFormat('vi-VN', {
  dateStyle: 'long',
  // Ajarline is a Vietnamese site; dates must not change with the reader's
  // device time zone.
  timeZone: 'Asia/Ho_Chi_Minh',
})

/** Formats an ISO-8601 instant as a long Vietnamese date, in Vietnam time. */
export function formatReaderDate(iso: string): string {
  return READER_DATE.format(new Date(iso))
}

const READER_SHORT_DATE = new Intl.DateTimeFormat('en-GB', {
  day: '2-digit',
  month: '2-digit',
  year: 'numeric',
  timeZone: 'Asia/Ho_Chi_Minh',
})

/** Formats an ISO-8601 instant as `dd.mm.yyyy`, in Vietnam time. Used where the design shows compact dates. */
export function formatReaderShortDate(iso: string): string {
  const parts = READER_SHORT_DATE.formatToParts(new Date(iso))
  const part = (type: Intl.DateTimeFormatPartTypes) => parts.find((item) => item.type === type)?.value ?? ''
  return `${part('day')}.${part('month')}.${part('year')}`
}

const READER_DATE_PARTS = new Intl.DateTimeFormat('vi-VN', {
  day: '2-digit',
  month: '2-digit',
  year: 'numeric',
  weekday: 'long',
  timeZone: 'Asia/Ho_Chi_Minh',
})

/** Day, month, year and weekday of an ISO-8601 instant, in Vietnam time. Used by the date card of the News page. */
export function readerDateParts(iso: string): { day: string; month: string; year: string; weekday: string } {
  const parts = READER_DATE_PARTS.formatToParts(new Date(iso))
  const part = (type: Intl.DateTimeFormatPartTypes) => parts.find((item) => item.type === type)?.value ?? ''
  return { day: part('day'), month: part('month'), year: part('year'), weekday: part('weekday') }
}
