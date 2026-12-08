import { Network, Plus, Trash2 } from 'lucide-react'
import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { categoryApi, contactApi } from '@/api/network'
import type { Category, Contact, ContactInput } from '@/api/types'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { ConfirmDialog } from '@/components/ui/confirm-dialog'
import { EmptyState } from '@/components/ui/empty-state'
import { Input } from '@/components/ui/input'
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import { LoadingState } from '@/components/ui/spinner'
import { useToast } from '@/components/ui/toast'
import { ContactFormDialog } from '@/features/network/ContactFormDialog'
import { ApiError } from '@/lib/apiClient'

export default function NetworkHubPage() {
  const navigate = useNavigate()
  const { showSuccess, showError } = useToast()
  const [contacts, setContacts] = useState<Contact[]>([])
  const [categories, setCategories] = useState<Category[]>([])
  const [search, setSearch] = useState('')
  const [categoryId, setCategoryId] = useState<string>('ALL')
  const [isLoading, setIsLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const [dialogOpen, setDialogOpen] = useState(false)
  const [deleteTarget, setDeleteTarget] = useState<Contact | null>(null)

  useEffect(() => {
    categoryApi.list().then(setCategories).catch(() => setCategories([]))
  }, [])

  function reload() {
    setIsLoading(true)
    setError(null)
    contactApi
      .search({ search: search || undefined, categoryId: categoryId === 'ALL' ? undefined : Number(categoryId) })
      .then(setContacts)
      .catch((err) => setError(err instanceof ApiError ? err.message : 'Failed to load contacts.'))
      .finally(() => setIsLoading(false))
  }

  useEffect(() => {
    const timeout = setTimeout(reload, 250)
    return () => clearTimeout(timeout)
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [search, categoryId])

  async function handleCreate(input: ContactInput) {
    await contactApi.create(input)
    showSuccess('Contact added.')
    reload()
  }

  async function handleDelete() {
    if (!deleteTarget) return
    try {
      await contactApi.remove(deleteTarget.id)
      showSuccess('Contact deleted.')
      reload()
    } catch (err) {
      showError(err instanceof ApiError ? err.message : 'Could not delete this contact.')
    }
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold text-foreground">Network Hub</h1>
          <p className="text-sm text-muted-foreground">Your professional contacts, categorized and searchable.</p>
        </div>
        <Button onClick={() => setDialogOpen(true)}>
          <Plus className="h-4 w-4" />
          Add contact
        </Button>
      </div>

      <div className="flex flex-wrap gap-2">
        <Input placeholder="Search by name or company…" value={search} onChange={(e) => setSearch(e.target.value)} className="max-w-sm" />
        <Select value={categoryId} onValueChange={setCategoryId}>
          <SelectTrigger className="w-56">
            <SelectValue placeholder="All categories" />
          </SelectTrigger>
          <SelectContent>
            <SelectItem value="ALL">All categories</SelectItem>
            {categories.map((category) => (
              <SelectItem key={category.id} value={String(category.id)}>
                {category.name}
              </SelectItem>
            ))}
          </SelectContent>
        </Select>
      </div>

      {error && <p className="text-sm text-destructive">{error}</p>}

      {isLoading ? (
        <LoadingState label="Loading contacts…" />
      ) : contacts.length === 0 ? (
        <EmptyState icon={Network} title="No contacts yet" description="Add people from your professional network." />
      ) : (
        <div className="grid grid-cols-1 gap-4 md:grid-cols-2 lg:grid-cols-3">
          {contacts.map((contact) => (
            <div
              key={contact.id}
              className="cursor-pointer rounded-lg border border-border bg-card p-4 transition-colors hover:border-primary"
              onClick={() => navigate(`/network/${contact.id}`)}
            >
              <div className="flex items-start justify-between gap-2">
                <div>
                  <p className="font-medium text-foreground">{contact.fullName}</p>
                  <p className="text-sm text-muted-foreground">
                    {[contact.title, contact.company].filter(Boolean).join(' at ')}
                  </p>
                </div>
                <Button
                  variant="ghost"
                  size="sm"
                  aria-label="Delete"
                  onClick={(e) => {
                    e.stopPropagation()
                    setDeleteTarget(contact)
                  }}
                >
                  <Trash2 className="h-4 w-4 text-destructive" />
                </Button>
              </div>
              <div className="mt-2 flex flex-wrap gap-1">
                {contact.categories.map((category) => (
                  <Badge key={category.id} variant="outline">
                    {category.name}
                  </Badge>
                ))}
              </div>
              <div className="mt-2 flex gap-2 text-xs">
                <Badge variant="outline">{contact.contactStatus.replace('_', ' ')}</Badge>
                {contact.referralStatus !== 'NOT_REQUESTED' && (
                  <Badge variant="success">{contact.referralStatus}</Badge>
                )}
              </div>
            </div>
          ))}
        </div>
      )}

      <ContactFormDialog open={dialogOpen} onOpenChange={setDialogOpen} onSubmit={handleCreate} />

      <ConfirmDialog
        open={deleteTarget !== null}
        onOpenChange={(open) => !open && setDeleteTarget(null)}
        title="Delete contact?"
        description={`This will permanently remove "${deleteTarget?.fullName}" and their interaction/referral history. This cannot be undone.`}
        onConfirm={handleDelete}
      />
    </div>
  )
}
