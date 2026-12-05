import { ApiError, type ApiFieldError } from '../../../shared/api/httpClient'
import { MAX_UPLOAD_MEBIBYTES, MEDIA_FORM_FIELDS, type MediaFormErrors, type MediaFormField } from './mediaForm'

export type MediaFailure =
  | { kind: 'fields'; fields: MediaFormErrors }
  | { kind: 'svg'; violations: string[] }
  | { kind: 'file'; message: string }
  | { kind: 'general'; message: string }
  | { kind: 'not-found' }
  | { kind: 'in-use' }
  | { kind: 'session-expired' }
  | { kind: 'session-renewed' }

const TECHNICAL = 'Không kết nối được máy chủ hoặc máy chủ đang lỗi. Nội dung vẫn còn trên màn hình; hãy thử lại.'
const BAD_REQUEST = 'Ứng dụng gửi yêu cầu không hợp lệ. Nội dung vẫn còn trên màn hình.'
const CONFLICT = 'Thao tác bị từ chối do xung đột dữ liệu. Hãy tải lại trang để xem dữ liệu mới nhất.'
const FALLBACK_FIELD_MESSAGE = 'Giá trị chưa hợp lệ.'

const FIELD_MESSAGES: Record<MediaFormField, Partial<Record<string, string>>> = {
  license: { REQUIRED: 'Hãy chọn giấy phép.', INVALID: 'Giấy phép không hợp lệ.' },
  credit: { REQUIRED: 'Giấy phép này cần ghi credit.', TOO_LONG: 'Credit tối đa 300 ký tự.' },
  sourceUrl: {
    REQUIRED: 'Giấy phép này cần địa chỉ nguồn.',
    INVALID: 'Địa chỉ nguồn phải là URL https hợp lệ.',
    TOO_LONG: 'Địa chỉ nguồn tối đa 2048 ký tự.',
  },
  altDefault: { TOO_LONG: 'Alt mặc định tối đa 300 ký tự.' },
  note: { TOO_LONG: 'Ghi chú tối đa 2000 ký tự.' },
}

/** Maps a failed media request to what the screen shows. The typed input stays. */
export function toMediaFailure(error: unknown): MediaFailure {
  if (!(error instanceof ApiError)) {
    return general(TECHNICAL)
  }
  switch (error.status) {
    case 401:
      return { kind: 'session-expired' }
    case 403:
      return error.code === 'CSRF_INVALID'
        ? { kind: 'session-renewed' }
        : general('Phiên hiện tại không được phép thực hiện thao tác này.', error)
    case 404:
      return { kind: 'not-found' }
    case 409:
      return error.code === 'MEDIA_IN_USE' ? { kind: 'in-use' } : general(CONFLICT, error)
    case 413:
      return { kind: 'file', message: `Ảnh vượt ${MAX_UPLOAD_MEBIBYTES} MiB nên máy chủ không nhận.` }
    case 422:
      return unprocessable(error)
    default:
      return general(error.status === 0 || error.status >= 500 ? TECHNICAL : BAD_REQUEST, error)
  }
}

function unprocessable(error: ApiError): MediaFailure {
  switch (error.code) {
    case 'UNSUPPORTED_IMAGE_TYPE':
      return { kind: 'file', message: 'Chỉ nhận ảnh JPEG, PNG, WebP hoặc SVG.' }
    case 'IMAGE_UNREADABLE':
      return { kind: 'file', message: 'Không đọc được ảnh: file có thể bị hỏng hoặc bị cắt dở.' }
    case 'IMAGE_TOO_LARGE_DIMENSIONS':
      return { kind: 'file', message: 'Ảnh quá lớn về kích thước: tối đa 40 megapixel và mỗi cạnh tối đa 12 000 px.' }
    case 'SVG_NOT_ALLOWED':
      return { kind: 'svg', violations: error.errors.map((entry) => entry.field) }
    case 'VALIDATION_FAILED':
      return validationFailure(error)
    default:
      return general(BAD_REQUEST, error)
  }
}

function validationFailure(error: ApiError): MediaFailure {
  const fields: MediaFormErrors = {}
  for (const entry of error.errors) {
    if (isFormField(entry.field) && fields[entry.field] === undefined) {
      fields[entry.field] = FIELD_MESSAGES[entry.field][entry.code] ?? FALLBACK_FIELD_MESSAGE
    }
  }
  return Object.keys(fields).length > 0 ? { kind: 'fields', fields } : general(BAD_REQUEST, error)
}

function isFormField(name: ApiFieldError['field']): name is MediaFormField {
  return (MEDIA_FORM_FIELDS as readonly string[]).includes(name)
}

function general(message: string, error?: ApiError): MediaFailure {
  // requestId lets the owner find the server log line for this failure.
  const reference = error?.requestId ? ` Mã tra cứu: ${error.requestId}.` : ''
  return { kind: 'general', message: message + reference }
}
