import type { Element, ElementContent, Root } from 'hast'

import { headingSlug } from './headingId'

const HEADING_TAGS = new Set(['h2', 'h3'])

/**
 * Gives every h2 and h3 an id, so a link can point to it.
 * A heading that already has an id keeps it. The footnote title is one.
 * Two headings with the same text get "-2", "-3" and so on.
 * It must run before the sanitizer, which checks every attribute.
 */
export function rehypeHeadingIds() {
  return (tree: Root) => {
    addIds(tree, new Set<string>())
  }
}

function addIds(parent: Root | Element, used: Set<string>) {
  for (const child of parent.children) {
    if (child.type !== 'element') {
      continue
    }
    if (HEADING_TAGS.has(child.tagName) && child.properties.id === undefined) {
      child.properties.id = uniqueId(headingSlug(textOf(child)), used)
    }
    addIds(child, used)
  }
}

function uniqueId(base: string, used: Set<string>): string {
  let id = base
  for (let count = 2; used.has(id); count += 1) {
    id = `${base}-${count}`
  }
  used.add(id)
  return id
}

function textOf(node: ElementContent): string {
  if (node.type === 'text') {
    return node.value
  }
  if (node.type === 'element') {
    return node.children.map(textOf).join('')
  }
  return ''
}
