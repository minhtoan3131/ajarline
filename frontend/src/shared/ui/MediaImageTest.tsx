import { fireEvent, render } from '@testing-library/react'
import { describe, expect, it, vi } from 'vitest'

import { rasterRef, svgRef } from '../media/mediaRefFixture'
import { MediaImage } from './MediaImage'

const SIZES = '(max-width: 40rem) 100vw, 400px'

describe('MediaImage', () => {
  it('render_ShouldDrawDecorativeImageWithItsBoxAndSizes_WhenImageIsRaster', () => {
    const media = rasterRef()

    const { container } = render(<MediaImage media={media} sizes={SIZES} />)

    const image = container.querySelector('img')
    expect(image).toHaveAttribute('alt', '')
    expect(image).toHaveAttribute('src', media.url)
    expect(image).toHaveAttribute('srcset', media.srcset)
    expect(image).toHaveAttribute('sizes', SIZES)
    expect(image).toHaveAttribute('width', '4000')
    expect(image).toHaveAttribute('height', '3000')
    expect(image).toHaveAttribute('loading', 'lazy')
  })

  it('render_ShouldOmitSrcsetAndSizes_WhenImageIsSvg', () => {
    const { container } = render(<MediaImage media={svgRef()} sizes={SIZES} />)

    const image = container.querySelector('img')
    expect(image).not.toHaveAttribute('srcset')
    expect(image).not.toHaveAttribute('sizes')
  })

  it('render_ShouldLoadAtOnce_WhenImageIsEager', () => {
    const { container } = render(<MediaImage eager media={rasterRef()} sizes={SIZES} />)

    expect(container.querySelector('img')).toHaveAttribute('loading', 'eager')
  })

  it('render_ShouldHideBrokenImageButKeepItsBox_WhenLoadFails', () => {
    const { container } = render(<MediaImage media={rasterRef()} sizes={SIZES} />)
    const image = container.querySelector('img')!

    fireEvent.error(image)

    expect(image).toHaveStyle({ visibility: 'hidden' })
    expect(image).toHaveAttribute('width', '4000')
    expect(image).toHaveAttribute('height', '3000')
  })

  it('render_ShouldTryAgain_WhenAnotherImageTakesThePlaceOfABrokenOne', () => {
    const { container, rerender } = render(<MediaImage media={rasterRef()} sizes={SIZES} />)
    fireEvent.error(container.querySelector('img')!)

    rerender(<MediaImage media={svgRef()} sizes={SIZES} />)

    expect(container.querySelector('img')).not.toHaveStyle({ visibility: 'hidden' })
  })

  it('render_ShouldUseTheGivenAlt_WhenTheImageCarriesInformation', () => {
    const { container } = render(<MediaImage alt="Sơ đồ luồng" media={rasterRef()} sizes={SIZES} />)

    expect(container.querySelector('img')).toHaveAttribute('alt', 'Sơ đồ luồng')
  })

  it('render_ShouldReportTheFailure_WhenLoadFails', () => {
    const onFailed = vi.fn()
    const { container } = render(<MediaImage media={rasterRef()} sizes={SIZES} onFailed={onFailed} />)

    fireEvent.error(container.querySelector('img')!)

    expect(onFailed).toHaveBeenCalledTimes(1)
  })

  it('render_ShouldNotFail_WhenLoadFailsAndNobodyListens', () => {
    const { container } = render(<MediaImage media={rasterRef()} sizes={SIZES} />)

    expect(() => fireEvent.error(container.querySelector('img')!)).not.toThrow()
  })
})
