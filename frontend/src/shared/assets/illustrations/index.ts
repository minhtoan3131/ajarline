/*
 * The settled illustration set of the Reader ("căn phòng có đèn",
 * ajarline-kb ux/illustration.md §8). Every scene is a static SVG shown through
 * <img alt="">: decoration only, so the words always carry the meaning.
 */
import aboutDawn from './about-dawn-b.svg'
import aboutHead from './about-head.svg'
import aboutWindowAjar from './about-window-ajar.svg'
import articleHead from './article-head.svg'
import bookshelf from './bookshelf.svg'
import deskLamp from './desk-lamp.svg'
import homeHead from './home-head.svg'
import moduleHead from './module-head.svg'
import pathNight from './path-night.svg'
import searchHead from './search-head.svg'
import searchIdle from './search-idle.svg'
import seriesHomeHead from './series-home-head.svg'
import spotArticle from './spot-article.svg'
import spotModule from './spot-module.svg'
import spotNews from './spot-news.svg'
import state404 from './state-404.svg'
import stateEmpty from './state-empty.svg'
import stateError from './state-error.svg'
import stateNoResult from './state-no-result.svg'
import topicTemplate from './topic-template.svg'
import windowDawn from './window-dawn.svg'

export const illustrations = {
  aboutDawn,
  aboutHead,
  aboutWindowAjar,
  articleHead,
  bookshelf,
  deskLamp,
  homeHead,
  moduleHead,
  pathNight,
  searchHead,
  searchIdle,
  seriesHomeHead,
  spotArticle,
  spotModule,
  spotNews,
  state404,
  stateEmpty,
  stateError,
  stateNoResult,
  windowDawn,
} as const

/** The picture of a Topic that has none of its own. It is part of the interface, not of the library. */
export const TOPIC_TEMPLATE_PICTURE = topicTemplate
