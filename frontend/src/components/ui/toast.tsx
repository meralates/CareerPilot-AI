import { CheckCircle2, XCircle } from 'lucide-react'
import { createContext, useCallback, useContext, useState, type ReactNode } from 'react'

interface ToastMessage {
  id: number
  variant: 'success' | 'error'
  text: string
}

interface ToastContextValue {
  showSuccess: (text: string) => void
  showError: (text: string) => void
}

const ToastContext = createContext<ToastContextValue | undefined>(undefined)

export function ToastProvider({ children }: { children: ReactNode }) {
  const [messages, setMessages] = useState<ToastMessage[]>([])

  const push = useCallback((variant: ToastMessage['variant'], text: string) => {
    const id = Date.now() + Math.random()
    setMessages((current) => [...current, { id, variant, text }])
    setTimeout(() => {
      setMessages((current) => current.filter((message) => message.id !== id))
    }, 4000)
  }, [])

  const value: ToastContextValue = {
    showSuccess: (text) => push('success', text),
    showError: (text) => push('error', text),
  }

  return (
    <ToastContext.Provider value={value}>
      {children}
      <div className="pointer-events-none fixed bottom-4 right-4 z-[100] flex flex-col gap-2">
        {messages.map((message) => (
          <div
            key={message.id}
            className={`pointer-events-auto flex items-center gap-2 rounded-md border px-4 py-3 text-sm shadow-md ${
              message.variant === 'success'
                ? 'border-success/20 bg-card text-success'
                : 'border-destructive/20 bg-card text-destructive'
            }`}
          >
            {message.variant === 'success' ? (
              <CheckCircle2 className="h-4 w-4 shrink-0" />
            ) : (
              <XCircle className="h-4 w-4 shrink-0" />
            )}
            <span className="text-foreground">{message.text}</span>
          </div>
        ))}
      </div>
    </ToastContext.Provider>
  )
}

export function useToast(): ToastContextValue {
  const context = useContext(ToastContext)
  if (!context) {
    throw new Error('useToast must be used within a ToastProvider')
  }
  return context
}
