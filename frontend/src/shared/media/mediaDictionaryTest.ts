import { describe, expect, it } from 'vitest'

import { EMPTY_MEDIA, lookupMedia, type MediaDictionary } from './mediaDictionary'
import { rasterRef } from './mediaRefFixture'

const PHOTO = rasterRef()
const DICTIONARY: MediaDictionary = { [PHOTO.id]: PHOTO }

describe('lookupMedia', () => {
  it('lookupMedia_ShouldFindTheImage_WhenIdIsInTheDictionary', () => {
    expect(lookupMedia(DICTIONARY, PHOTO.id)).toBe(PHOTO)
  })

  it('lookupMedia_ShouldFindTheImage_WhenIdIsWrittenInCapitals', () => {
    expect(lookupMedia(DICTIONARY, PHOTO.id.toUpperCase())).toBe(PHOTO)
  })

  it('lookupMedia_ShouldReturnNothing_WhenIdIsNotInTheDictionary', () => {
    expect(lookupMedia(DICTIONARY, '11111111-1111-4111-8111-111111111111')).toBeUndefined()
  })

  it.each(['constructor', '__proto__', 'toString', 'hasOwnProperty'])(
    'lookupMedia_ShouldReturnNothing_WhenIdIsAMemberNameOfObject [%s]',
    (id) => {
      expect(lookupMedia(EMPTY_MEDIA, id)).toBeUndefined()
    },
  )
})
