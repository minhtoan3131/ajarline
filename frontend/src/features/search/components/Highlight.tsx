import { highlightParts } from '../model/highlight'

/** A text with the words of the query marked. */
export function Highlight({ text, query }: { text: string; query: string }) {
  return highlightParts(text, query).map((part, index) =>
    part.hit ? <mark key={index}>{part.text}</mark> : part.text,
  )
}
