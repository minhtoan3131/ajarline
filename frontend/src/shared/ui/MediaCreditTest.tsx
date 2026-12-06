import { render, screen } from '@testing-library/react'
import { describe, expect, it } from 'vitest'

import { MediaCredit } from './MediaCredit'

describe('MediaCredit', () => {
  it('render_ShouldLinkTheSourceInANewTab_WhenCreditHasAWebAddress', () => {
    render(<MediaCredit credit={{ text: 'Lan Anh', url: 'https://example.com/lan-anh' }} />)

    const link = screen.getByRole('link', { name: /Lan Anh/ })
    expect(link).toHaveAttribute('href', 'https://example.com/lan-anh')
    expect(link).toHaveAttribute('target', '_blank')
    expect(link).toHaveAttribute('rel', 'noopener noreferrer external')
  })

  it('render_ShouldShowPlainText_WhenCreditHasNoAddress', () => {
    render(<MediaCredit credit={{ text: 'Lan Anh', url: null }} />)

    expect(screen.getByText(/Lan Anh/)).toBeInTheDocument()
    expect(screen.queryByRole('link')).toBeNull()
  })

  it('render_ShouldShowPlainText_WhenAddressIsNotAWebAddress', () => {
    render(<MediaCredit credit={{ text: 'Lan Anh', url: 'javascript:alert(1)' }} />)

    expect(screen.queryByRole('link')).toBeNull()
  })

  it('render_ShouldShowNothing_WhenImageHasNoCredit', () => {
    const { container } = render(<MediaCredit credit={null} />)

    expect(container).toBeEmptyDOMElement()
  })

  it('render_ShouldLayOverThePicture_WhenOverlayIsSet', () => {
    const { container } = render(<MediaCredit overlay credit={{ text: 'Lan Anh', url: null }} />)

    expect(container.querySelector('p')).toHaveClass('media-credit--over')
  })

  it('render_ShouldUseASpan_WhenCreditIsInline', () => {
    const { container } = render(<MediaCredit credit={{ text: 'Lan Anh', url: null }} inline />)

    expect(container.querySelector('span.media-credit')).not.toBeNull()
    expect(container.querySelector('p')).toBeNull()
  })

  it('render_ShouldUseAParagraph_WhenCreditIsNotInline', () => {
    const { container } = render(<MediaCredit credit={{ text: 'Lan Anh', url: null }} />)

    expect(container.querySelector('p.media-credit')).not.toBeNull()
  })
})
