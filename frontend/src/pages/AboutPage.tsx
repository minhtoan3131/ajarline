import { AboutView } from '../features/about/components/AboutView'
import { ReaderPage } from '../shared/ui/ReaderPage'
import './AboutPage.css'

export function AboutPage() {
  return (
    <ReaderPage width="full">
      <AboutView />
    </ReaderPage>
  )
}
