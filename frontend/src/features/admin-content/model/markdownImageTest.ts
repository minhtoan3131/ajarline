import { describe, expect, it } from 'vitest'

import { imageMarkdown, insertImage } from './markdownImage'

const ID = '5b0e7d52-3c61-4e0a-8f43-9a2d1c6b7e08'
const SNIPPET = '![a](media:i)'

describe('imageMarkdown', () => {
  it('imageMarkdown_ShouldWriteAltAndId_WhenAltIsPlain', () => {
    expect(imageMarkdown('Sơ đồ luồng', ID)).toBe(`![Sơ đồ luồng](media:${ID})`)
  })

  it('imageMarkdown_ShouldLeaveTheAltEmpty_WhenLibraryHasNoAlt', () => {
    expect(imageMarkdown(null, ID)).toBe(`![](media:${ID})`)
  })

  it('imageMarkdown_ShouldEscapeBracketsAndBackslash_WhenAltHasThem', () => {
    expect(imageMarkdown('Mảng [1] và \\ dấu', ID)).toBe(`![Mảng \\[1\\] và \\\\ dấu](media:${ID})`)
  })

  it('imageMarkdown_ShouldJoinLines_WhenAltHasLineBreaks', () => {
    expect(imageMarkdown('Dòng một\r\nDòng hai\n\nDòng ba', ID)).toBe(`![Dòng một Dòng hai Dòng ba](media:${ID})`)
  })
})

describe('insertImage', () => {
  it('insertImage_ShouldAddOnlyTheTail_WhenTextIsEmpty', () => {
    const result = insertImage('', 0, 0, SNIPPET)

    expect(result.text).toBe(`${SNIPPET}\n\n`)
    expect(result.cursor).toBe(result.text.length)
    expect(result.inserted).toBe(`${SNIPPET}\n\n`)
  })

  it('insertImage_ShouldMakeAParagraphAtTheEnd_WhenCaretIsAtTheEndOfText', () => {
    const result = insertImage('abc', 3, 3, SNIPPET)

    expect(result.text).toBe(`abc\n\n${SNIPPET}\n\n`)
    expect(result.cursor).toBe(result.text.length)
  })

  it('insertImage_ShouldSplitTheLine_WhenCaretIsInTheMiddleOfAWord', () => {
    const result = insertImage('abcdef', 3, 3, SNIPPET)

    expect(result.text).toBe(`abc\n\n${SNIPPET}\n\ndef`)
    expect(result.cursor).toBe(3 + 2 + SNIPPET.length + 2)
  })

  it('insertImage_ShouldNotAddALeadingBlankLine_WhenAnEmptyLineIsAlreadyBefore', () => {
    const result = insertImage('abc\n\ndef', 5, 5, SNIPPET)

    expect(result.text).toBe(`abc\n\n${SNIPPET}\n\ndef`)
    expect(result.cursor).toBe(5 + SNIPPET.length + 2)
  })

  it('insertImage_ShouldAddOneLineBreakBefore_WhenOneLineBreakIsAlreadyBefore', () => {
    const result = insertImage('abc\ndef', 4, 4, SNIPPET)

    expect(result.text).toBe(`abc\n\n${SNIPPET}\n\ndef`)
    expect(result.cursor).toBe(4 + 1 + SNIPPET.length + 2)
  })

  it('insertImage_ShouldNotAddATail_WhenAnEmptyLineIsAlreadyAfter', () => {
    const result = insertImage('\n\nnext', 0, 0, SNIPPET)

    expect(result.text).toBe(`${SNIPPET}\n\nnext`)
    expect(result.cursor).toBe(SNIPPET.length + 2)
  })

  it('insertImage_ShouldReplaceTheSelection_WhenTextIsSelected', () => {
    const result = insertImage('abc XXX def', 4, 7, SNIPPET)

    expect(result.text).toBe(`abc \n\n${SNIPPET}\n\n def`)
    expect(result.text).not.toContain('XXX')
  })
})
