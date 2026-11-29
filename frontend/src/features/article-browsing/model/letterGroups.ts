import type { ArticleSummary } from './articleCollection'

export interface LetterGroup {
  letter: string
  items: ArticleSummary[]
}

/**
 * Marks where the first letter changes in a list already sorted by title. The
 * server order stays: items are never moved, so a letter that comes back later
 * gets a mark of its own.
 */
export function groupByFirstLetter(items: ArticleSummary[]): LetterGroup[] {
  const groups: LetterGroup[] = []
  for (const item of items) {
    const letter = (Array.from(item.title.trim().normalize('NFC'))[0] ?? '#').toLocaleUpperCase('vi')
    const last = groups.at(-1)
    if (last?.letter === letter) {
      last.items.push(item)
    } else {
      groups.push({ letter, items: [item] })
    }
  }
  return groups
}
