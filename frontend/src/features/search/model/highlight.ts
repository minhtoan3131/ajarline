export interface TextPart {
  text: string
  /** True when the part is a word of the query. */
  hit: boolean
}

/** Drops Vietnamese marks and case from one character, so "xu ly" matches "Xử lý". */
function foldChar(char: string): string {
  return char
    .normalize('NFD')
    .replace(/[̀-ͯ]/g, '')
    .replace(/[đĐ]/g, 'd')
    .toLowerCase()
}

/** The folded form of one character in exactly one unit, so positions stay the same. */
function foldSlot(char: string): string {
  const folded = foldChar(char)
  return folded.length === 1 ? folded : ' '
}

const WORD = /[\p{L}\p{N}]+/gu

/**
 * Splits a text into the words that the query also has and the rest. Words are
 * compared whole, without marks or case. Only words of the text are marked:
 * nothing is cut or added, so this is not a snippet and says nothing about why
 * the server returned the item. One-letter words of the query are left out.
 */
export function highlightParts(text: string, query: string): TextPart[] {
  // One code point per Vietnamese letter, so the folded text keeps the positions.
  const chars = Array.from(text.normalize('NFC'))
  const folded = chars.map(foldSlot).join('')
  const wanted = new Set(
    (Array.from(query.normalize('NFC')).map(foldChar).join('').match(WORD) ?? []).filter((word) => word.length > 1),
  )

  const parts: TextPart[] = []
  let done = 0
  // The folded text has one unit per character of `chars`.
  for (const match of folded.matchAll(WORD)) {
    if (!wanted.has(match[0])) {
      continue
    }
    const end = match.index + match[0].length
    if (match.index > done) {
      parts.push({ text: chars.slice(done, match.index).join(''), hit: false })
    }
    parts.push({ text: chars.slice(match.index, end).join(''), hit: true })
    done = end
  }
  if (done < chars.length) {
    parts.push({ text: chars.slice(done).join(''), hit: false })
  }
  return parts
}
