import type { PublicContentType } from '../../topic-browsing/model/publicTopic'

/** What the address bar says. `typesParam` is kept as written, so the server can check it. */
export interface SearchQuery {
  q: string
  typesParam: string | null
}

/** The type filters, in the order the Reader shows and sends them. */
export const SEARCH_TYPE_OPTIONS: { token: PublicContentType; label: string }[] = [
  { token: 'article', label: 'Bài viết' },
  { token: 'module', label: 'Module' },
  { token: 'series', label: 'Series' },
  { token: 'news', label: 'Tin công nghệ' },
]

export function typeLabelOf(type: PublicContentType): string {
  return SEARCH_TYPE_OPTIONS.find((option) => option.token === type)?.label ?? type
}

/** Reads the query from the URL. A blank `types` counts as no filter. */
export function parseSearchQuery(params: URLSearchParams): SearchQuery {
  const types = params.get('types')
  return {
    q: (params.get('q') ?? '').trim(),
    typesParam: types === null || types.trim() === '' ? null : types,
  }
}

/** The URL parameters of a query. Empty parts are left out. */
export function searchParamsOf(query: SearchQuery): URLSearchParams {
  const params = new URLSearchParams()
  if (query.q !== '') {
    params.set('q', query.q)
  }
  if (query.typesParam !== null) {
    params.set('types', query.typesParam)
  }
  return params
}

/** The valid tokens of a `types` value. Unknown tokens do not tick any box. */
export function selectedTypesOf(typesParam: string | null): PublicContentType[] {
  const tokens = (typesParam ?? '').split(',').map((token) => token.trim())
  return SEARCH_TYPE_OPTIONS.filter((option) => tokens.includes(option.token)).map((option) => option.token)
}

/** The `types` value of the ticked boxes, or null when none is ticked. */
export function typesParamOf(selected: PublicContentType[]): string | null {
  const tokens = SEARCH_TYPE_OPTIONS.filter((option) => selected.includes(option.token)).map((option) => option.token)
  return tokens.length === 0 ? null : tokens.join(',')
}
