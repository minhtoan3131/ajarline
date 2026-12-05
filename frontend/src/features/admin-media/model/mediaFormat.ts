const UNITS = ['B', 'KiB', 'MiB', 'GiB']

/** Writes a size in bytes with the largest unit that keeps the number at least 1. */
export function formatBytes(bytes: number): string {
  let value = bytes
  let unit = 0
  while (value >= 1024 && unit < UNITS.length - 1) {
    value /= 1024
    unit += 1
  }
  const text = unit === 0 ? String(value) : new Intl.NumberFormat('vi-VN', { maximumFractionDigits: 1 }).format(value)
  return `${text} ${UNITS[unit]}`
}
