import { describe, expect, it } from 'vitest'

import { formatBytes } from './mediaFormat'

describe('formatBytes', () => {
  it('formatBytes_ShouldWriteBytes_WhenSizeIsBelowOneKibibyte', () => {
    expect(formatBytes(512)).toBe('512 B')
  })

  it('formatBytes_ShouldUseCommaDecimal_WhenSizeIsNotWhole', () => {
    expect(formatBytes(1536)).toBe('1,5 KiB')
  })

  it('formatBytes_ShouldWriteWholeMebibytes_WhenSizeIsTheUploadLimit', () => {
    expect(formatBytes(15 * 1024 * 1024)).toBe('15 MiB')
  })
})
