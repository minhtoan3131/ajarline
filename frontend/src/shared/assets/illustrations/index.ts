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
import topicAi from './topic-ai.svg'
import topicJava from './topic-java.svg'
import topicPostgresql from './topic-postgresql.svg'
import topicSpringBoot from './topic-spring-boot.svg'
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

/** Topics with a drawn picture of their own. Any other Topic uses the template. */
const TOPIC_PICTURES: Record<string, string> = {
  ai: topicAi,
  'tri-tue-nhan-tao': topicAi,
  java: topicJava,
  postgresql: topicPostgresql,
  'spring-boot': topicSpringBoot,
}

/** The picture of a Topic, by slug. A Topic with no picture of its own gets the shared template. */
export function topicPicture(slug: string): string {
  return TOPIC_PICTURES[slug] ?? topicTemplate
}
