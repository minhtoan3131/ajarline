import { describe, expect, it } from 'vitest'

import { isExternalHref, mediaIdOf, safeImageSrc, safeLinkHref } from './urlPolicy'

describe('urlPolicy', () => {
  it.each([
    'https://example.com/a',
    'http://example.com',
    'mailto:a@example.com',
    '/articles/bai-khac',
    '#phan-1',
    'bai-khac',
    '../tai-lieu',
  ])('safeLinkHref_ShouldKeepUrl_WhenUrlIsAllowed [%s]', (url) => {
    // When / Then
    expect(safeLinkHref(url)).toBe(url)
  })

  it.each([
    'javascript:alert(1)',
    'JaVaScRiPt:alert(1)',
    ' javascript:alert(1)',
    'java\tscript:alert(1)',
    'data:text/html,<b>x</b>',
    'vbscript:msgbox(1)',
    'file:///etc/passwd',
    '//evil.example',
    '/\\evil.example',
    '',
  ])('safeLinkHref_ShouldRejectUrl_WhenUrlIsUnsafe [%s]', (url) => {
    // When / Then
    expect(safeLinkHref(url)).toBeNull()
  })

  // Keep this list equal to the "valid" list in SourceUrlPolicyTest.java. The renderer must keep
  // every link that the server accepts.
  it.each([
    'http://example.com',
    'https://example.com',
    'HTTPS://EXAMPLE.COM/Path',
    'https://example.com:8080/a/b?x=1&y=2#top',
    'https://user:secret@example.com/x',
    'https://[::1]/status',
    'https://example.com/a|b{c}',
    'https://example.com/bai-viet/tiếng-việt',
  ])('safeLinkHref_ShouldKeepUrl_WhenServerAcceptsSourceUrl [%s]', (url) => {
    expect(safeLinkHref(url)).toBe(url)
  })

  const IMAGE_ID = '5b0e7d52-3c61-4e0a-8f43-9a2d1c6b7e08'

  it.each([`media:${IMAGE_ID}`, `media:${IMAGE_ID.toUpperCase()}`, ` media:${IMAGE_ID} `])(
    'safeImageSrc_ShouldKeepSource_WhenSourceIsALibraryImage [%s]',
    (url) => {
      expect(safeImageSrc(url)).toBe(url.trim())
    },
  )

  it.each([
    'https://cdn.example.com/a.png',
    'http://example.com/a.png',
    '/images/a.png',
    'images/a.png',
    '//cdn.example.com/a.png',
    'data:image/png;base64,AAAA',
    'javascript:alert(1)',
    'media:',
    'media:constructor',
    'media:1-1-1-1-1',
    `media:${IMAGE_ID.replaceAll('-', '')}`,
    `media:${IMAGE_ID}x`,
    `MEDIA:${IMAGE_ID}`,
    '',
  ])('safeImageSrc_ShouldRejectSource_WhenSourceIsNotALibraryImage [%s]', (url) => {
    expect(safeImageSrc(url)).toBeNull()
  })

  it('mediaIdOf_ShouldReturnTheIdInLowerCase_WhenSourceIsALibraryImage', () => {
    expect(mediaIdOf(`media:${IMAGE_ID.toUpperCase()}`)).toBe(IMAGE_ID)
  })

  it('mediaIdOf_ShouldReturnNothing_WhenSourceIsNotALibraryImage', () => {
    expect(mediaIdOf('https://example.com/a.png')).toBeNull()
  })

  it('isExternalHref_ShouldOnlyMatchAbsoluteHttpUrls_WhenHrefIsChecked', () => {
    // When / Then
    expect(isExternalHref('https://example.com')).toBe(true)
    expect(isExternalHref('/articles/a')).toBe(false)
    expect(isExternalHref('mailto:a@example.com')).toBe(false)
  })
})
