import { MEDIA_LICENSES, MEDIA_LICENSE_LABELS, type MediaLicense } from '../types'

export interface MediaLicenseFilterProps {
  selected: readonly MediaLicense[]
  onChange: (selected: MediaLicense[]) => void
}

export function MediaLicenseFilter({ selected, onChange }: MediaLicenseFilterProps) {
  return (
    <fieldset className="content-filter-group">
      <legend>Giấy phép</legend>
      <div className="content-filter-options">
        {MEDIA_LICENSES.map((license) => (
          <label key={license} className="content-filter-option">
            <input
              type="checkbox"
              checked={selected.includes(license)}
              onChange={(event) =>
                onChange(
                  MEDIA_LICENSES.filter((other) => (other === license ? event.target.checked : selected.includes(other))),
                )
              }
            />
            {MEDIA_LICENSE_LABELS[license]}
          </label>
        ))}
      </div>
    </fieldset>
  )
}
