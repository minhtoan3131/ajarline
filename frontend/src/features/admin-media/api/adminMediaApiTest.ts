import { describe, expect, it } from 'vitest'

import { HttpClient } from '../../../shared/api/httpClient'
import { jsonResponse, StubApiServer } from '../../../shared/api/testsupport/StubApiServer'
import { MEDIA_ID, MEDIA_PATH, mediaPage, mediaPath, rasterMedia } from '../fixture/mediaAdminFixture'
import { EMPTY_MEDIA_FORM, type MediaFormValues } from '../model/mediaForm'
import { NO_MEDIA_FILTER } from '../model/mediaListState'
import { deleteMedia, getMedia, listMedia, updateMedia, uploadMedia } from './adminMediaApi'

const OWN_FORM: MediaFormValues = { ...EMPTY_MEDIA_FORM, license: 'OWN' }

function signedInClient(): HttpClient {
  const client = new HttpClient()
  client.setCsrfToken({ headerName: 'X-CSRF-TOKEN', token: 'token-1' })
  return client
}

describe('adminMediaApi', () => {
  it('listMedia_ShouldSendFiltersAndFixedPageSize_WhenQueryHasFilters', async () => {
    const path = `${MEDIA_PATH}?licenses=OWN,CC0&q=l%C3%A0m%20vi%E1%BB%87c&page=2&pageSize=24`
    const api = new StubApiServer().on('GET', path, jsonResponse(200, mediaPage(rasterMedia()))).install()

    const page = await listMedia(signedInClient(), { licenses: ['OWN', 'CC0'], q: 'làm việc', page: 2 })

    expect(api.requestsTo('GET', path)).toHaveLength(1)
    expect(page.items).toHaveLength(1)
  })

  it('listMedia_ShouldSendOnlyPaging_WhenNothingIsFiltered', async () => {
    const path = `${MEDIA_PATH}?page=0&pageSize=24`
    const api = new StubApiServer().on('GET', path, jsonResponse(200, mediaPage())).install()

    await listMedia(signedInClient(), NO_MEDIA_FILTER)

    expect(api.requestsTo('GET', path)).toHaveLength(1)
  })

  it('getMedia_ShouldReadOneImage_WhenIdIsGiven', async () => {
    new StubApiServer().on('GET', mediaPath(MEDIA_ID), jsonResponse(200, rasterMedia())).install()

    const media = await getMedia(signedInClient(), MEDIA_ID)

    expect(media.id).toBe(MEDIA_ID)
  })

  it('uploadMedia_ShouldSendMultipartWithoutContentTypeAndReportCreated_WhenServerAnswers201', async () => {
    const api = new StubApiServer().on('POST', MEDIA_PATH, jsonResponse(201, rasterMedia())).install()
    const file = new File(['abc'], 'a.jpg', { type: 'image/jpeg' })

    const result = await uploadMedia(signedInClient(), file, OWN_FORM)

    const [request] = api.requests
    expect(request.headers.get('X-CSRF-TOKEN')).toBe('token-1')
    expect(request.headers.has('Content-Type')).toBe(false)
    expect(request.formData?.get('file')).toBeInstanceOf(File)
    expect((request.formData?.get('metadata') as Blob).type).toBe('application/json')
    expect(result.created).toBe(true)
  })

  it('uploadMedia_ShouldReportNotCreated_WhenServerAnswers200ForSameImage', async () => {
    new StubApiServer().on('POST', MEDIA_PATH, jsonResponse(200, rasterMedia())).install()

    const result = await uploadMedia(signedInClient(), new File(['abc'], 'a.jpg'), OWN_FORM)

    expect(result.created).toBe(false)
    expect(result.media.id).toBe(MEDIA_ID)
  })

  it('updateMedia_ShouldSendAllFiveKeysAsJson_WhenValuesAreSaved', async () => {
    const api = new StubApiServer().on('PUT', mediaPath(MEDIA_ID), jsonResponse(200, rasterMedia())).install()

    await updateMedia(signedInClient(), MEDIA_ID, { ...OWN_FORM, altDefault: 'Bàn làm việc' })

    const [request] = api.requests
    expect(request.headers.get('Content-Type')).toBe('application/json')
    expect(request.body).toEqual({
      license: 'OWN',
      credit: null,
      sourceUrl: null,
      altDefault: 'Bàn làm việc',
      note: null,
    })
  })

  it('deleteMedia_ShouldSendDeleteWithCsrfAndNoBody_WhenImageIsRemoved', async () => {
    const api = new StubApiServer().on('DELETE', mediaPath(MEDIA_ID), { status: 204 }).install()

    await deleteMedia(signedInClient(), MEDIA_ID)

    const [request] = api.requests
    expect(request.headers.get('X-CSRF-TOKEN')).toBe('token-1')
    expect(request.headers.has('Content-Type')).toBe(false)
  })
})
