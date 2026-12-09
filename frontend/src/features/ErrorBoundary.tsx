import { AlertTriangle } from 'lucide-react'
import { Component, type ErrorInfo, type ReactNode } from 'react'

interface Props {
  children: ReactNode
  /** Değiştiğinde (ör. rota değişince) hata durumu sıfırlanır. */
  resetKey?: string
  /** true: tam sayfa ekran; false: içerik alanı içinde kompakt gösterim. */
  fullScreen?: boolean
}

interface State {
  error: Error | null
}

/**
 * Bir sayfa render sırasında hata fırlatırsa React tüm ağacı söker ve kullanıcı BOŞ BEYAZ ekran görür.
 * Bu sınır hatayı yakalar, kullanıcıya anlaşılır bir ekran ve kurtarma yolları gösterir; hata
 * konsola da yazılır (gizlenmez).
 */
export default class ErrorBoundary extends Component<Props, State> {
  state: State = { error: null }

  static getDerivedStateFromError(error: Error): State {
    return { error }
  }

  componentDidCatch(error: Error, info: ErrorInfo) {
    console.error('Page render failed:', error, info.componentStack)
  }

  componentDidUpdate(prev: Props) {
    if (this.state.error && prev.resetKey !== this.props.resetKey) {
      this.setState({ error: null })
    }
  }

  render() {
    if (!this.state.error) return this.props.children
    return (
      <div
        role="alert"
        className={`flex flex-col items-center justify-center gap-3 p-8 text-center ${this.props.fullScreen ? 'min-h-screen bg-background' : 'rounded-lg border border-border bg-card'}`}
      >
        <AlertTriangle className="h-8 w-8 text-destructive" />
        <h2 className="text-lg font-semibold text-foreground">Something went wrong on this page</h2>
        <p className="max-w-md text-sm text-muted-foreground">
          The page could not be displayed. Your data is safe. Try again, or go back to the dashboard.
        </p>
        <div className="flex gap-2">
          <button
            type="button"
            className="rounded-md bg-primary px-3 py-2 text-sm font-medium text-primary-foreground hover:bg-primary/90"
            onClick={() => this.setState({ error: null })}
          >
            Try again
          </button>
          <a href="/" className="rounded-md border border-border px-3 py-2 text-sm font-medium text-foreground hover:bg-muted">
            Go to dashboard
          </a>
        </div>
      </div>
    )
  }
}
