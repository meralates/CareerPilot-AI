import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import './index.css'
import App from './App.tsx'
import ErrorBoundary from './features/ErrorBoundary'

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <ErrorBoundary fullScreen>
      <App />
    </ErrorBoundary>
  </StrictMode>,
)

// Yeni sürümden sonra eski sekme artık var olmayan bir JS parçasını isterse (ör. önbellekteki eski
// index.html) sayfayı bir kez yeniden yükle; sonsuz döngüye karşı oturum başına tek deneme.
window.addEventListener('vite:preloadError', () => {
  if (sessionStorage.getItem('careerpilot_reloaded') !== '1') {
    sessionStorage.setItem('careerpilot_reloaded', '1')
    window.location.reload()
  }
})
