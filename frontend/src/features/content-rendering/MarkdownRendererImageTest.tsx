import { fireEvent, render, screen, within } from '@testing-library/react'
import { describe, expect, it } from 'vitest'

import type { MediaDictionary } from '../../shared/media/mediaDictionary'
import { rasterRef, svgRef } from '../../shared/media/mediaRefFixture'
import { MarkdownRenderer, type LinkBehavior } from './MarkdownRenderer'

const PHOTO = rasterRef()
const DRAWING = svgRef()
const UNKNOWN_ID = '11111111-1111-4111-8111-111111111111'
const MEDIA: MediaDictionary = { [PHOTO.id]: PHOTO, [DRAWING.id]: DRAWING }

function renderMarkdown(markdown: string, linkBehavior: LinkBehavior = 'navigate', media: MediaDictionary = MEDIA) {
  return render(<MarkdownRenderer markdown={markdown} media={media} linkBehavior={linkBehavior} />)
}

describe('MarkdownRenderer images', () => {
  it('render_ShouldDrawFigureWithCaptionAndCredit_WhenImageStandsAlone', () => {
    renderMarkdown(`![Sơ đồ luồng](media:${PHOTO.id} "Hình 1. Luồng đăng nhập")`)

    const figure = screen.getByRole('figure')
    expect(figure.tagName).toBe('FIGURE')
    expect(figure.closest('p')).toBeNull()
    const image = within(figure).getByRole('img', { name: 'Sơ đồ luồng' })
    expect(image).toHaveAttribute('src', PHOTO.url)
    expect(image).toHaveAttribute('srcset', PHOTO.srcset)
    expect(image).toHaveAttribute('sizes')
    expect(image).toHaveAttribute('width', '4000')
    expect(image).toHaveAttribute('height', '3000')
    expect(image).toHaveAttribute('loading', 'lazy')
    expect(within(figure).getByText('Hình 1. Luồng đăng nhập')).toBeInTheDocument()
    const credit = within(figure).getByRole('link', { name: /Lan Anh/ })
    expect(credit).toHaveAttribute('href', 'https://example.com/lan-anh')
    expect(credit).toHaveAttribute('target', '_blank')
  })

  it('render_ShouldDrawFigureWithoutCaption_WhenImageHasNoTitleAndNoCredit', () => {
    const { container } = renderMarkdown(`![Logo](media:${DRAWING.id})`)

    expect(container.querySelector('figcaption')).toBeNull()
    const image = screen.getByRole('img', { name: 'Logo' })
    expect(image).toHaveAttribute('src', DRAWING.url)
    expect(image).not.toHaveAttribute('srcset')
    expect(image).not.toHaveAttribute('sizes')
  })

  it('render_ShouldShowOnlyTheTitle_WhenImageHasATitleButNoCredit', () => {
    const { container } = renderMarkdown(`![Logo](media:${DRAWING.id} "Logo của Ajarline")`)

    expect(container.querySelector('figcaption')).toHaveTextContent('Logo của Ajarline')
    expect(screen.queryByRole('link')).toBeNull()
  })

  it('render_ShouldShowOnlyTheCredit_WhenImageHasACreditButNoTitle', () => {
    const { container } = renderMarkdown(`![Sơ đồ](media:${PHOTO.id})`)

    expect(container.querySelector('.md-caption')).toBeNull()
    expect(container.querySelector('figcaption')).toHaveTextContent('Ảnh: Lan Anh')
  })

  it('render_ShouldDrawASpanFigure_WhenImageIsInsideALineOfText', () => {
    const { container } = renderMarkdown(`Xem ![Sơ đồ](media:${PHOTO.id} "Hình 1") ở đây.`)

    const figure = screen.getByRole('figure')
    expect(figure.tagName).toBe('SPAN')
    expect(figure.closest('p')).not.toBeNull()
    expect(container.querySelector('figure')).toBeNull()
    expect(container.querySelector('p p')).toBeNull()
    expect(within(figure).getByText('Hình 1')).toBeInTheDocument()
    expect(within(figure).getByRole('link', { name: /Lan Anh/ })).toBeInTheDocument()
  })

  it('render_ShouldMarkTheFigureWide_WhenImageIsWiderThanTheTextColumn', () => {
    renderMarkdown(`![Ảnh rộng](media:${PHOTO.id})`)

    expect(screen.getByRole('figure')).toHaveClass('md-figure-wide')
    expect(screen.getByRole('img', { name: 'Ảnh rộng' })).toHaveAttribute('sizes', '(min-width: 1320px) 900px, 100vw')
  })

  it('render_ShouldNotMarkTheFigureWide_WhenImageIsNarrow', () => {
    renderMarkdown(`![Logo](media:${DRAWING.id})`)

    expect(screen.getByRole('figure')).not.toHaveClass('md-figure-wide')
  })

  it('render_ShouldLimitSizesToTheImageWidth_WhenARasterImageIsNarrow', () => {
    const narrow = rasterRef({ width: 600, height: 400 })
    renderMarkdown(`![Ảnh nhỏ](media:${narrow.id})`, 'navigate', { [narrow.id]: narrow })

    expect(screen.getByRole('img', { name: 'Ảnh nhỏ' })).toHaveAttribute('sizes', '(min-width: 900px) 600px, 100vw')
  })

  it('render_ShouldNotMarkAnInlineImageWide_WhenImageIsWide', () => {
    renderMarkdown(`Chữ ![Ảnh](media:${PHOTO.id}) chữ`)

    expect(screen.getByRole('figure')).not.toHaveClass('md-figure-wide')
  })

  it('render_ShouldFindTheImage_WhenTheIdIsWrittenInCapitals', () => {
    renderMarkdown(`![Sơ đồ](media:${PHOTO.id.toUpperCase()})`)

    expect(screen.getByRole('figure')).toBeInTheDocument()
  })

  it('render_ShouldDrawFigure_WhenImageIsWrittenAsAReference', () => {
    renderMarkdown(`![Sơ đồ][hinh]\n\n[hinh]: media:${PHOTO.id}`)

    expect(screen.getByRole('img', { name: 'Sơ đồ' })).toHaveAttribute('src', PHOTO.url)
  })

  it.each([
    `![Sơ đồ](media:${UNKNOWN_ID})`,
    '![Sơ đồ](https://cdn.example.com/so-do.png)',
    '![Sơ đồ](/images/so-do.png)',
    '![Sơ đồ](media:constructor)',
  ])('render_ShouldShowFallbackWithAlt_WhenImageCannotBeFound [%s]', (markdown) => {
    const { container } = renderMarkdown(markdown)

    expect(container.querySelector('img')).toBeNull()
    expect(screen.getByRole('img', { name: 'Không thể hiển thị hình ảnh: Sơ đồ' })).toBeInTheDocument()
  })

  it('render_ShouldShowFallback_WhenNoDictionaryIsGiven', () => {
    const { container } = render(<MarkdownRenderer markdown={`![Sơ đồ](media:${PHOTO.id})`} />)

    expect(container.querySelector('img')).toBeNull()
    expect(screen.getByRole('img', { name: 'Không thể hiển thị hình ảnh: Sơ đồ' })).toBeInTheDocument()
  })

  it('render_ShouldTellTheAdminToSave_WhenPreviewDoesNotKnowTheImage', () => {
    renderMarkdown(`![Sơ đồ](media:${UNKNOWN_ID})`, 'preview')

    expect(screen.getByRole('img', { name: 'Chưa xem trước được ảnh này. Lưu để kiểm tra.' })).toBeInTheDocument()
  })

  it('render_ShouldUseTheReaderWords_WhenPreviewHasAnImageOfAnotherSource', () => {
    renderMarkdown('![Sơ đồ](https://cdn.example.com/so-do.png)', 'preview')

    expect(screen.getByRole('img', { name: 'Không thể hiển thị hình ảnh: Sơ đồ' })).toBeInTheDocument()
  })

  it('render_ShouldShowFallbackInsteadOfTheFigure_WhenTheImageFailsToLoad', () => {
    renderMarkdown(`![Sơ đồ](media:${PHOTO.id})`)

    fireEvent.error(screen.getByRole('img', { name: 'Sơ đồ' }))

    expect(screen.queryByRole('figure')).toBeNull()
    expect(screen.getByRole('img', { name: 'Không thể hiển thị hình ảnh: Sơ đồ' })).toBeInTheDocument()
  })

  it('render_ShouldNeverPutTheMediaSourceInTheHtml_WhenMarkdownHasImages', () => {
    const markdown = [
      `![A](media:${PHOTO.id} "Hình")`,
      `![B](media:${UNKNOWN_ID})`,
      `Chữ ![C](media:${DRAWING.id}) chữ`,
    ].join('\n\n')

    const { container } = renderMarkdown(markdown)

    expect(container.innerHTML).not.toContain('media:')
  })

  it('render_ShouldNotDrawAnImage_WhenImageSyntaxIsInsideCode', () => {
    const markdown = ['`![a](media:' + PHOTO.id + ')`', '```\n![b](media:' + PHOTO.id + ')\n```'].join('\n\n')

    const { container } = renderMarkdown(markdown)

    expect(container.querySelector('figure, [role="figure"], img')).toBeNull()
    expect(container).toHaveTextContent(`![a](media:${PHOTO.id})`)
  })
})
