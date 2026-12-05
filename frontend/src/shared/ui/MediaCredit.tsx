import type { MediaCredit as MediaCreditData } from '../media/mediaRef'

/** Only a web address becomes a link. Any other scheme stays plain text. */
const WEB_URL = /^https?:\/\//i

export interface MediaCreditProps {
  credit: MediaCreditData | null
  /** Laid over the corner of the picture, for a narrow card. */
  overlay?: boolean
}

/** The credit of an image, or nothing when the image has none. */
export function MediaCredit({ credit, overlay = false }: MediaCreditProps) {
  if (credit === null) {
    return null
  }
  return (
    <p className={overlay ? 'media-credit media-credit--over' : 'media-credit'}>
      Ảnh:{' '}
      {credit.url !== null && WEB_URL.test(credit.url) ? (
        <a href={credit.url} rel="noopener noreferrer external" target="_blank">
          {credit.text}
          <span className="visually-hidden"> (mở trong tab mới)</span>
        </a>
      ) : (
        credit.text
      )}
    </p>
  )
}
