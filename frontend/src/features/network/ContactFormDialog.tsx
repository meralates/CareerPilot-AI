import { useEffect, useState } from 'react'
import { categoryApi } from '@/api/network'
import type { Category, Contact, ContactInput, ContactStatus, ReferralStatus } from '@/api/types'
import { Button } from '@/components/ui/button'
import { Dialog, DialogContent, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import { Textarea } from '@/components/ui/textarea'
import { ApiError } from '@/lib/apiClient'

const CONTACT_STATUSES: ContactStatus[] = ['NOT_CONTACTED', 'CONTACTED', 'IN_CONVERSATION', 'INACTIVE']
const REFERRAL_STATUSES: ReferralStatus[] = ['NOT_REQUESTED', 'REQUESTED', 'PROVIDED', 'DECLINED']

const EMPTY_FORM: ContactInput = {
  fullName: '',
  company: '',
  title: '',
  university: '',
  graduationYear: undefined,
  linkedinUrl: '',
  email: '',
  phone: '',
  contactStatus: 'NOT_CONTACTED',
  referralStatus: 'NOT_REQUESTED',
  notes: '',
  categoryIds: [],
}

interface ContactFormDialogProps {
  open: boolean
  onOpenChange: (open: boolean) => void
  contact?: Contact | null
  onSubmit: (input: ContactInput) => Promise<void>
}

export function ContactFormDialog({ open, onOpenChange, contact, onSubmit }: ContactFormDialogProps) {
  const [categories, setCategories] = useState<Category[]>([])
  const [form, setForm] = useState<ContactInput>(EMPTY_FORM)
  const [error, setError] = useState<string | null>(null)
  const [isSaving, setIsSaving] = useState(false)

  useEffect(() => {
    if (open) {
      categoryApi.list().then(setCategories).catch(() => setCategories([]))
      setError(null)
      setForm(
        contact
          ? {
              fullName: contact.fullName,
              company: contact.company ?? '',
              title: contact.title ?? '',
              university: contact.university ?? '',
              graduationYear: contact.graduationYear ?? undefined,
              linkedinUrl: contact.linkedinUrl ?? '',
              email: contact.email ?? '',
              phone: contact.phone ?? '',
              contactStatus: contact.contactStatus,
              referralStatus: contact.referralStatus,
              notes: contact.notes ?? '',
              categoryIds: contact.categories.map((c) => c.id),
            }
          : EMPTY_FORM,
      )
    }
  }, [open, contact])

  function toggleCategory(id: number) {
    setForm((current) => ({
      ...current,
      categoryIds: current.categoryIds.includes(id)
        ? current.categoryIds.filter((c) => c !== id)
        : [...current.categoryIds, id],
    }))
  }

  async function handleSubmit(event: React.FormEvent) {
    event.preventDefault()
    setError(null)
    setIsSaving(true)
    try {
      await onSubmit({
        ...form,
        company: form.company || null,
        title: form.title || null,
        university: form.university || null,
        graduationYear: form.graduationYear || null,
        linkedinUrl: form.linkedinUrl || null,
        email: form.email || null,
        phone: form.phone || null,
        notes: form.notes || null,
      })
      onOpenChange(false)
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Could not save this contact.')
    } finally {
      setIsSaving(false)
    }
  }

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="max-w-xl">
        <DialogHeader>
          <DialogTitle>{contact ? 'Edit contact' : 'Add contact'}</DialogTitle>
        </DialogHeader>
        <form onSubmit={handleSubmit} className="space-y-4">
          <div>
            <Label htmlFor="fullName">Full name</Label>
            <Input id="fullName" required value={form.fullName} onChange={(e) => setForm({ ...form, fullName: e.target.value })} />
          </div>
          <div className="grid grid-cols-2 gap-3">
            <div>
              <Label htmlFor="company">Company</Label>
              <Input id="company" value={form.company ?? ''} onChange={(e) => setForm({ ...form, company: e.target.value })} />
            </div>
            <div>
              <Label htmlFor="title">Job title</Label>
              <Input id="title" value={form.title ?? ''} onChange={(e) => setForm({ ...form, title: e.target.value })} />
            </div>
          </div>
          <div className="grid grid-cols-2 gap-3">
            <div>
              <Label htmlFor="university">University</Label>
              <Input id="university" value={form.university ?? ''} onChange={(e) => setForm({ ...form, university: e.target.value })} />
            </div>
            <div>
              <Label htmlFor="graduationYear">Graduation year</Label>
              <Input
                id="graduationYear"
                type="number"
                value={form.graduationYear ?? ''}
                onChange={(e) => setForm({ ...form, graduationYear: e.target.value ? Number(e.target.value) : undefined })}
              />
            </div>
          </div>
          <div className="grid grid-cols-2 gap-3">
            <div>
              <Label htmlFor="email">Email</Label>
              <Input id="email" type="email" value={form.email ?? ''} onChange={(e) => setForm({ ...form, email: e.target.value })} />
            </div>
            <div>
              <Label htmlFor="phone">Phone</Label>
              <Input id="phone" value={form.phone ?? ''} onChange={(e) => setForm({ ...form, phone: e.target.value })} />
            </div>
          </div>
          <div>
            <Label htmlFor="linkedinUrl">LinkedIn URL</Label>
            <Input
              id="linkedinUrl"
              type="url"
              value={form.linkedinUrl ?? ''}
              onChange={(e) => setForm({ ...form, linkedinUrl: e.target.value })}
            />
          </div>
          <div className="grid grid-cols-2 gap-3">
            <div>
              <Label>Contact status</Label>
              <Select value={form.contactStatus} onValueChange={(value) => setForm({ ...form, contactStatus: value as ContactStatus })}>
                <SelectTrigger>
                  <SelectValue />
                </SelectTrigger>
                <SelectContent>
                  {CONTACT_STATUSES.map((status) => (
                    <SelectItem key={status} value={status}>
                      {status.replace('_', ' ')}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div>
              <Label>Referral status</Label>
              <Select
                value={form.referralStatus}
                onValueChange={(value) => setForm({ ...form, referralStatus: value as ReferralStatus })}
              >
                <SelectTrigger>
                  <SelectValue />
                </SelectTrigger>
                <SelectContent>
                  {REFERRAL_STATUSES.map((status) => (
                    <SelectItem key={status} value={status}>
                      {status.replace('_', ' ')}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
          </div>
          {categories.length > 0 && (
            <div>
              <Label>Categories</Label>
              <div className="flex flex-wrap gap-2">
                {categories.map((category) => {
                  const selected = form.categoryIds.includes(category.id)
                  return (
                    <button
                      key={category.id}
                      type="button"
                      onClick={() => toggleCategory(category.id)}
                      className={`rounded-full border px-3 py-1 text-xs font-medium transition-colors ${
                        selected
                          ? 'border-primary bg-primary text-primary-foreground'
                          : 'border-border bg-card text-muted-foreground hover:bg-muted'
                      }`}
                    >
                      {category.name}
                    </button>
                  )
                })}
              </div>
            </div>
          )}
          <div>
            <Label htmlFor="notes">Notes</Label>
            <Textarea id="notes" rows={3} value={form.notes ?? ''} onChange={(e) => setForm({ ...form, notes: e.target.value })} />
          </div>
          {error && <p className="text-sm text-destructive">{error}</p>}
          <DialogFooter>
            <Button type="button" variant="outline" onClick={() => onOpenChange(false)}>
              Cancel
            </Button>
            <Button type="submit" disabled={isSaving}>
              {isSaving ? 'Saving…' : 'Save'}
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  )
}
