/** The result of putting an image paragraph into a text. */
export interface InsertedText {
  /** The whole new text. */
  text: string
  /** Where the caret goes: after the blank line that follows the image. */
  cursor: number
  /** The part that replaced the selection. */
  inserted: string
}

const ALT_SPECIAL_CHARACTERS = /[\\[\]]/g

/** The Markdown of one image. The alt can hold any character, so the ones that break the syntax get a backslash. */
export function imageMarkdown(alt: string | null, id: string): string {
  const text = (alt ?? '')
    .replace(/\s*[\r\n]+\s*/g, ' ')
    .trim()
    .replace(ALT_SPECIAL_CHARACTERS, '\\$&')
  return `![${text}](media:${id})`
}

/**
 * Puts `snippet` in place of the selection `start` to `end`, as a paragraph of its own:
 * a blank line before it and one after it.
 */
export function insertImage(text: string, start: number, end: number, snippet: string): InsertedText {
  const before = text.slice(0, start)
  const after = text.slice(end)
  const lead = before === '' ? '' : '\n'.repeat(Math.max(0, 2 - trailingNewlines(before)))
  const tail = '\n'.repeat(Math.max(0, 2 - leadingNewlines(after)))
  const inserted = lead + snippet + tail
  return {
    text: before + inserted + after,
    // The blank line after the image is always two line breaks, some of them already in `after`.
    cursor: start + lead.length + snippet.length + 2,
    inserted,
  }
}

function trailingNewlines(text: string): number {
  return text.length - text.replace(/\n+$/, '').length
}

function leadingNewlines(text: string): number {
  return text.length - text.replace(/^\n+/, '').length
}
