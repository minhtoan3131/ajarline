import { AboutView } from '../features/about/components/AboutView'
import { ReaderPage } from '../shared/ui/ReaderPage'

export function AboutPage() {
  return (
    <ReaderPage width="reading">
      <AboutView />
    </ReaderPage>
  )
}
