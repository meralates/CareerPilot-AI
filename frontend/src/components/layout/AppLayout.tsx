import { useState } from 'react'
import { Menu, X, LogOut } from 'lucide-react'
import { NavLink, Outlet, useLocation } from 'react-router-dom'
import ErrorBoundary from '@/features/ErrorBoundary'
import { useAuth } from '@/features/auth/AuthContext'
import { NAV_ITEMS } from './navigation'

function NavList({ onNavigate }: { onNavigate?: () => void }) {
  return (
    <nav className="flex flex-col gap-1 px-3">
      {NAV_ITEMS.map(({ label, to, icon: Icon }) => (
        <NavLink
          key={to}
          to={to}
          end={to === '/'}
          onClick={onNavigate}
          className={({ isActive }) =>
            `flex items-center gap-3 rounded-md px-3 py-2 text-sm font-medium transition-colors ${
              isActive
                ? 'bg-sidebar-accent text-sidebar-accent-foreground'
                : 'text-sidebar-foreground-muted hover:bg-sidebar-foreground/5 hover:text-sidebar-foreground'
            }`
          }
        >
          <Icon className="h-4 w-4 shrink-0" />
          {label}
        </NavLink>
      ))}
    </nav>
  )
}

function SignOutButton({ onClick }: { onClick: () => void }) {
  return (
    <button
      onClick={onClick}
      className="m-3 flex items-center gap-2 rounded-md px-3 py-2 text-sm font-medium text-sidebar-foreground-muted transition-colors hover:bg-sidebar-foreground/5 hover:text-sidebar-foreground"
    >
      <LogOut className="h-4 w-4" />
      Sign out
    </button>
  )
}

export default function AppLayout() {
  const [isMobileNavOpen, setIsMobileNavOpen] = useState(false)
  const { logout } = useAuth()
  const { pathname } = useLocation()

  return (
    <div className="flex min-h-screen bg-background">
      {/* Desktop sidebar */}
      <aside className="hidden w-64 shrink-0 flex-col bg-sidebar md:flex">
        <div className="px-5 py-5">
          <p className="text-sm font-semibold tracking-wide text-sidebar-foreground">
            CareerPilot AI
          </p>
        </div>
        <div className="flex-1 overflow-y-auto py-2">
          <NavList />
        </div>
        <div className="border-t border-sidebar-border">
          <SignOutButton onClick={logout} />
        </div>
      </aside>

      <div className="flex min-w-0 flex-1 flex-col">
        {/* Mobile top bar */}
        <header className="flex items-center justify-between bg-sidebar px-4 py-3 md:hidden">
          <p className="text-sm font-semibold tracking-wide text-sidebar-foreground">
            CareerPilot AI
          </p>
          <button
            aria-label="Toggle navigation"
            onClick={() => setIsMobileNavOpen(true)}
            className="rounded-md p-2 text-sidebar-foreground-muted hover:bg-sidebar-foreground/5 hover:text-sidebar-foreground"
          >
            <Menu className="h-5 w-5" />
          </button>
        </header>

        {/* Mobile nav overlay */}
        {isMobileNavOpen && (
          <div className="fixed inset-0 z-50 flex md:hidden">
            <div
              className="fixed inset-0 bg-foreground/30"
              onClick={() => setIsMobileNavOpen(false)}
            />
            <div className="relative flex w-72 max-w-[80vw] flex-col bg-sidebar shadow-xl">
              <div className="flex items-center justify-between px-5 py-4">
                <p className="text-sm font-semibold tracking-wide text-sidebar-foreground">
                  CareerPilot AI
                </p>
                <button
                  aria-label="Close navigation"
                  onClick={() => setIsMobileNavOpen(false)}
                  className="rounded-md p-2 text-sidebar-foreground-muted hover:bg-sidebar-foreground/5 hover:text-sidebar-foreground"
                >
                  <X className="h-5 w-5" />
                </button>
              </div>
              <div className="flex-1 overflow-y-auto py-2">
                <NavList onNavigate={() => setIsMobileNavOpen(false)} />
              </div>
              <div className="border-t border-sidebar-border">
                <SignOutButton onClick={logout} />
              </div>
            </div>
          </div>
        )}

        <main className="flex-1 overflow-y-auto p-4 md:p-8">
          <ErrorBoundary resetKey={pathname}>
            <Outlet />
          </ErrorBoundary>
        </main>
      </div>
    </div>
  )
}
