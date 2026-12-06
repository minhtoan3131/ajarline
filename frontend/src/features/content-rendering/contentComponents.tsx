import type { Element, ElementContent } from 'hast'
import type { ComponentProps, MouseEvent } from 'react'
import type { Components, ExtraProps } from 'react-markdown'

import { ArticleImage, type ImageMode } from './ArticleImage'
import { CodeBlock } from './CodeBlock'
import { ExternalLink } from './ExternalLink'
import { isExternalHref } from './urlPolicy'

function ArticleLink({ node, href, children, ...attributes }: ComponentProps<'a'> & ExtraProps) {
  if (!href) {
    // The URL policy removed an unsafe target. Keep the text, never the link.
    return <span className="md-link-disabled">{children}</span>
  }
  if (isExternalHref(href)) {
    return (
      <ExternalLink {...attributes} href={href}>
        {children}
      </ExternalLink>
    )
  }
  return (
    <a {...attributes} href={href}>
      {children}
    </a>
  )
}

/**
 * Link used inside Preview.
 *
 * Preview shows text that may not be saved. Following a link in the same tab
 * would leave the editor and lose that text, and Preview must not change the
 * URL or history. The markup stays the same as ArticleLink, so Preview and the
 * public page still render the same HTML; only the click is handled here.
 */
function PreviewArticleLink(props: ComponentProps<'a'> & ExtraProps) {
  return <ArticleLink {...props} onClick={keepPreviewInPlace} />
}

function keepPreviewInPlace(event: MouseEvent<HTMLAnchorElement>) {
  const anchor = event.currentTarget
  const href = anchor.getAttribute('href')
  if (href === null || anchor.protocol === 'mailto:') {
    // A mail link opens the mail app. The page itself does not change.
    return
  }
  event.preventDefault()
  if (href.startsWith('#')) {
    scrollToAnchor(anchor, href.slice(1))
    return
  }
  // anchor.href is the absolute URL, so relative site links work too.
  window.open(anchor.href, '_blank', 'noopener,noreferrer')
}

function scrollToAnchor(anchor: HTMLAnchorElement, fragment: string) {
  // The editor can show the same content twice (inline and full screen), so
  // an id is not unique on the page. Search only in this rendered content.
  const content = anchor.closest('.md-content')
  if (content === null) {
    return
  }
  const id = decodeFragment(fragment)
  const target = Array.from(content.querySelectorAll('[id]')).find((element) => element.id === id)
  target?.scrollIntoView({ block: 'start' })
}

function decodeFragment(fragment: string): string {
  try {
    return decodeURIComponent(fragment)
  } catch {
    // A broken escape such as "%E0" cannot be decoded. Use the raw text.
    return fragment
  }
}

function textProperty(element: Element, name: string): string | undefined {
  const value = element.properties[name]
  return typeof value === 'string' ? value : undefined
}

/** The only image of a paragraph that holds nothing else but spaces, or `undefined`. */
function loneImage(paragraph: Element | undefined): Element | undefined {
  if (paragraph === undefined) {
    return undefined
  }
  const content = paragraph.children.filter((child) => !(child.type === 'text' && child.value.trim() === ''))
  const [only] = content
  return content.length === 1 && only.type === 'element' && only.tagName === 'img' ? only : undefined
}

/**
 * The `img` and `p` components of one mode. They are made once, so the mapping stays a
 * constant and react-markdown does not rebuild the tree on every render.
 */
function imageComponents(mode: ImageMode): Pick<Components, 'img' | 'p'> {
  // An image inside a line of text.
  function MarkdownImage({ src, alt, title }: ComponentProps<'img'> & ExtraProps) {
    return (
      <ArticleImage
        src={typeof src === 'string' ? src : undefined}
        alt={alt}
        title={title}
        layout="inline"
        mode={mode}
      />
    )
  }

  // A paragraph with only an image becomes a figure. A figure cannot sit inside a `p`.
  function MarkdownParagraph({ node, ...attributes }: ComponentProps<'p'> & ExtraProps) {
    const image = loneImage(node)
    if (image === undefined) {
      return <p {...attributes} />
    }
    return (
      <ArticleImage
        src={textProperty(image, 'src')}
        alt={textProperty(image, 'alt')}
        title={textProperty(image, 'title')}
        layout="block"
        mode={mode}
      />
    )
  }

  return { img: MarkdownImage, p: MarkdownParagraph }
}

const READING_IMAGES = imageComponents('reading')
const PREVIEW_IMAGES = imageComponents('preview')

function ArticleTable({ node, ...attributes }: ComponentProps<'table'> & ExtraProps) {
  // A wide table scrolls inside this container instead of the whole page.
  // The container is focusable so keyboard users can scroll it too.
  return (
    <div className="md-table-scroll" role="region" aria-label="Bảng dữ liệu" tabIndex={0}>
      <table {...attributes} />
    </div>
  )
}

function ArticlePre({ node, children, ...attributes }: ComponentProps<'pre'> & ExtraProps) {
  const code = findCodeElement(node)
  if (code === undefined) {
    return <pre {...attributes}>{children}</pre>
  }
  return <CodeBlock code={rawCode(code)} declaredLanguage={declaredLanguage(code)} />
}

function InlineCode({ node, ...attributes }: ComponentProps<'code'> & ExtraProps) {
  // Fenced code never reaches this component: ArticlePre renders it from
  // the syntax tree and ignores its React children.
  return <code {...attributes} className="md-inline-code" />
}

function findCodeElement(pre: Element | undefined): Element | undefined {
  return pre?.children.find(
    (child): child is Element => child.type === 'element' && child.tagName === 'code',
  )
}

function declaredLanguage(code: Element): string | null {
  const classes = code.properties.className
  if (!Array.isArray(classes)) {
    return null
  }
  for (const value of classes) {
    if (typeof value === 'string' && value.startsWith('language-')) {
      return value.slice('language-'.length)
    }
  }
  return null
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

function rawCode(code: Element): string {
  // Markdown keeps one line break before the closing fence. Copy must
  // return only the lines the author wrote between the fences.
  return code.children.map(textOf).join('').replace(/\n$/, '')
}

/**
 * Markdown elements that need behavior beyond their default HTML element.
 *
 * Headings, lists, blockquotes and rules keep their semantic default elements
 * and are styled by CSS only.
 */
export const contentComponents: Components = {
  a: ArticleLink,
  table: ArticleTable,
  pre: ArticlePre,
  code: InlineCode,
  ...READING_IMAGES,
}

/** Same components as contentComponents, with links that keep Preview in place and Preview words for unknown images. */
export const previewContentComponents: Components = {
  ...contentComponents,
  ...PREVIEW_IMAGES,
  a: PreviewArticleLink,
}
