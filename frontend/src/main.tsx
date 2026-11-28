import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'

import '@fontsource-variable/inter/wght.css'
import '@fontsource-variable/jetbrains-mono/wght.css'

// Before App, so the styles of each page come later and win over these shared ones.
import './shared/styles/reader-learning.css'
import { App } from './app/App'
import './shared/styles/reader-tokens.css'
import './app/app.css'
import './shared/styles/reader-frame.css'

const rootElement = document.getElementById('root')

// Failing early gives a clear error if index.html and the bootstrap drift.
if (rootElement === null) {
  throw new Error('Ajarline root element was not found')
}

createRoot(rootElement).render(
  <StrictMode>
    <App />
  </StrictMode>,
)
