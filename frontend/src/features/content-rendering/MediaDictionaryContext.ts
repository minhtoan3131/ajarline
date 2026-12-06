import { createContext } from 'react'

import { EMPTY_MEDIA, type MediaDictionary } from '../../shared/media/mediaDictionary'

/** The images of the content that `MarkdownRenderer` is drawing. `ArticleImage` reads it. */
export const MediaDictionaryContext = createContext<MediaDictionary>(EMPTY_MEDIA)
