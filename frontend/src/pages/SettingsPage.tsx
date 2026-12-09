import { LogOut, SquareUserRound } from 'lucide-react'
import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { profileApi } from '@/api/profile'
import type { Profile } from '@/api/types'
import { Button, buttonVariants } from '@/components/ui/button'
import { useAuth } from '@/features/auth/AuthContext'

export default function SettingsPage() {
  const { logout } = useAuth()
  const [profile, setProfile] = useState<Profile | null>(null)

  useEffect(() => {
    profileApi.get().then(setProfile).catch(() => setProfile(null))
  }, [])

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-semibold text-foreground">Settings</h1>
        <p className="text-sm text-muted-foreground">Your account and session.</p>
      </div>

      <section className="max-w-xl space-y-3 rounded-lg border border-border bg-card p-5">
        <h2 className="text-sm font-semibold text-foreground">Account</h2>
        <p className="text-sm text-foreground">{profile?.fullName || 'Name not set'}</p>
        {profile?.email && <p className="text-sm text-muted-foreground">{profile.email}</p>}
        <Link to="/profile" className={buttonVariants({ variant: 'outline', size: 'sm' })}>
          <SquareUserRound className="h-4 w-4" />
          Edit profile
        </Link>
      </section>

      <section className="max-w-xl space-y-3 rounded-lg border border-border bg-card p-5">
        <h2 className="text-sm font-semibold text-foreground">Session</h2>
        <Button variant="outline" size="sm" onClick={logout}>
          <LogOut className="h-4 w-4" />
          Sign out
        </Button>
      </section>
    </div>
  )
}
