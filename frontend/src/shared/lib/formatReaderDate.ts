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

/** Day, month, year and weekday of an ISO-8601 instant, in Vietnam time. Used to group News by month. */
export function readerDateParts(iso: string): { day: string; month: string; year: string; weekday: string } {
  const parts = READER_DATE_PARTS.formatToParts(new Date(iso))
  const part = (type: Intl.DateTimeFormatPartTypes) => parts.find((item) => item.type === type)?.value ?? ''
  return { day: part('day'), month: part('month'), year: part('year'), weekday: part('weekday') }
}

/** Weekday and compact date, "Thứ Bảy, 22.11.2026", in Vietnam time. Used by the News pages. */
export function formatReaderWeekdayDate(iso: string): string {
  const { weekday } = readerDateParts(iso)
  return `${weekday.charAt(0).toUpperCase()}${weekday.slice(1)}, ${formatReaderShortDate(iso)}`
}
