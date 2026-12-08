import { ArrowLeft, Pencil, Plus, Trash2 } from 'lucide-react'
import { useEffect, useState } from 'react'
import { useNavigate, useParams } from 'react-router-dom'
import { contactApi, interactionApi, referralApi } from '@/api/network'
import type { Contact, ContactInput, Interaction, InteractionInput, Referral, ReferralInput, ReferralStatus } from '@/api/types'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Dialog, DialogContent, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import { LoadingState } from '@/components/ui/spinner'
import { Textarea } from '@/components/ui/textarea'
import { useToast } from '@/components/ui/toast'
import { ContactFormDialog } from '@/features/network/ContactFormDialog'
import { ApiError } from '@/lib/apiClient'

const REFERRAL_STATUSES: ReferralStatus[] = ['NOT_REQUESTED', 'REQUESTED', 'PROVIDED', 'DECLINED']

export default function ContactDetailPage() {
  const { contactId } = useParams<{ contactId: string }>()
  const navigate = useNavigate()
  const { showSuccess, showError } = useToast()
  const [contact, setContact] = useState<Contact | null>(null)
  const [interactions, setInteractions] = useState<Interaction[]>([])
  const [referrals, setReferrals] = useState<Referral[]>([])
  const [isLoading, setIsLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const [editDialogOpen, setEditDialogOpen] = useState(false)
  const [interactionDialogOpen, setInteractionDialogOpen] = useState(false)
  const [referralDialogOpen, setReferralDialogOpen] = useState(false)
  const [interactionForm, setInteractionForm] = useState<InteractionInput>({
    interactionDate: new Date().toISOString().slice(0, 10),
    followUpDate: '',
    notes: '',
  })
  const [referralForm, setReferralForm] = useState<ReferralInput>({
    status: 'REQUESTED',
    referralDate: new Date().toISOString().slice(0, 10),
    notes: '',
  })

  function reload() {
    if (!contactId) return
    const id = Number(contactId)
    setIsLoading(true)
    setError(null)
    Promise.all([contactApi.get(id), interactionApi.list(id), referralApi.list(id)])
      .then(([contactData, interactionsData, referralsData]) => {
        setContact(contactData)
        setInteractions(interactionsData)
        setReferrals(referralsData)
      })
      .catch((err) => setError(err instanceof ApiError ? err.message : 'Failed to load this contact.'))
      .finally(() => setIsLoading(false))
  }

  useEffect(reload, [contactId])

  async function handleUpdateContact(input: ContactInput) {
    if (!contact) return
    const updated = await contactApi.update(contact.id, input)
    setContact(updated)
    showSuccess('Contact updated.')
  }

  async function handleAddInteraction(event: React.FormEvent) {
    event.preventDefault()
    if (!contact) return
    try {
      await interactionApi.create(contact.id, {
        ...interactionForm,
        followUpDate: interactionForm.followUpDate || null,
        notes: interactionForm.notes || null,
      })
      showSuccess('Interaction logged.')
      setInteractionDialogOpen(false)
      reload()
    } catch (err) {
      showError(err instanceof ApiError ? err.message : 'Could not log this interaction.')
    }
  }

  async function handleAddReferral(event: React.FormEvent) {
    event.preventDefault()
    if (!contact) return
    try {
      await referralApi.create(contact.id, { ...referralForm, notes: referralForm.notes || null })
      showSuccess('Referral recorded.')
      setReferralDialogOpen(false)
      reload()
    } catch (err) {
      showError(err instanceof ApiError ? err.message : 'Could not record this referral.')
    }
  }

  async function handleDeleteInteraction(interaction: Interaction) {
    if (!contact) return
    await interactionApi.remove(contact.id, interaction.id)
    reload()
  }

  async function handleDeleteReferral(referral: Referral) {
    if (!contact) return
    await referralApi.remove(contact.id, referral.id)
    reload()
  }

  if (isLoading) return <LoadingState label="Loading contact…" />
  if (error || !contact) return <p className="text-sm text-destructive">{error ?? 'Contact not found.'}</p>

  return (
    <div className="space-y-6">
      <button
        onClick={() => navigate('/network')}
        className="flex items-center gap-1 text-sm text-muted-foreground hover:text-foreground"
      >
        <ArrowLeft className="h-4 w-4" />
        Back to Network Hub
      </button>

      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold text-foreground">{contact.fullName}</h1>
          <p className="text-muted-foreground">{[contact.title, contact.company].filter(Boolean).join(' at ')}</p>
          <div className="mt-2 flex flex-wrap gap-1">
            {contact.categories.map((category) => (
              <Badge key={category.id} variant="outline">
                {category.name}
              </Badge>
            ))}
          </div>
        </div>
        <Button variant="outline" onClick={() => setEditDialogOpen(true)}>
          <Pencil className="h-4 w-4" />
          Edit
        </Button>
      </div>

      <div className="grid grid-cols-1 gap-4 rounded-lg border border-border bg-card p-4 text-sm sm:grid-cols-2">
        <div>
          <p className="text-muted-foreground">Email</p>
          <p className="text-foreground">{contact.email ?? '—'}</p>
        </div>
        <div>
          <p className="text-muted-foreground">Phone</p>
          <p className="text-foreground">{contact.phone ?? '—'}</p>
        </div>
        <div>
          <p className="text-muted-foreground">University</p>
          <p className="text-foreground">
            {contact.university ?? '—'} {contact.graduationYear ? `(${contact.graduationYear})` : ''}
          </p>
        </div>
        <div>
          <p className="text-muted-foreground">LinkedIn</p>
          {contact.linkedinUrl ? (
            <a href={contact.linkedinUrl} target="_blank" rel="noreferrer" className="text-primary hover:underline">
              {contact.linkedinUrl}
            </a>
          ) : (
            <p className="text-foreground">—</p>
          )}
        </div>
        <div>
          <p className="text-muted-foreground">Contact status</p>
          <Badge variant="outline">{contact.contactStatus.replace('_', ' ')}</Badge>
        </div>
        <div>
          <p className="text-muted-foreground">Referral status</p>
          <Badge variant="outline">{contact.referralStatus.replace('_', ' ')}</Badge>
        </div>
        {contact.notes && (
          <div className="sm:col-span-2">
            <p className="text-muted-foreground">Notes</p>
            <p className="text-foreground">{contact.notes}</p>
          </div>
        )}
      </div>

      <div>
        <div className="flex items-center justify-between">
          <h2 className="text-lg font-semibold text-foreground">Interaction history</h2>
          <Button size="sm" onClick={() => setInteractionDialogOpen(true)}>
            <Plus className="h-4 w-4" />
            Log interaction
          </Button>
        </div>
        {interactions.length === 0 ? (
          <p className="mt-2 text-sm text-muted-foreground">No interactions logged yet.</p>
        ) : (
          <ul className="mt-2 space-y-2">
            {interactions.map((interaction) => (
              <li key={interaction.id} className="flex items-start justify-between rounded-lg border border-border bg-card p-3 text-sm">
                <div>
                  <p className="text-foreground">{interaction.interactionDate}</p>
                  {interaction.followUpDate && (
                    <p className="text-xs text-muted-foreground">Follow up: {interaction.followUpDate}</p>
                  )}
                  {interaction.notes && <p className="mt-1 text-foreground">{interaction.notes}</p>}
                </div>
                <Button variant="ghost" size="sm" onClick={() => handleDeleteInteraction(interaction)} aria-label="Delete">
                  <Trash2 className="h-4 w-4 text-destructive" />
                </Button>
              </li>
            ))}
          </ul>
        )}
      </div>

      <div>
        <div className="flex items-center justify-between">
          <h2 className="text-lg font-semibold text-foreground">Referrals</h2>
          <Button size="sm" onClick={() => setReferralDialogOpen(true)}>
            <Plus className="h-4 w-4" />
            Record referral
          </Button>
        </div>
        {referrals.length === 0 ? (
          <p className="mt-2 text-sm text-muted-foreground">No referral history yet.</p>
        ) : (
          <ul className="mt-2 space-y-2">
            {referrals.map((referral) => (
              <li key={referral.id} className="flex items-start justify-between rounded-lg border border-border bg-card p-3 text-sm">
                <div>
                  <Badge variant="success">{referral.status}</Badge>
                  {referral.referralDate && <span className="ml-2 text-muted-foreground">{referral.referralDate}</span>}
                  {referral.notes && <p className="mt-1 text-foreground">{referral.notes}</p>}
                </div>
                <Button variant="ghost" size="sm" onClick={() => handleDeleteReferral(referral)} aria-label="Delete">
                  <Trash2 className="h-4 w-4 text-destructive" />
                </Button>
              </li>
            ))}
          </ul>
        )}
      </div>

      <ContactFormDialog open={editDialogOpen} onOpenChange={setEditDialogOpen} contact={contact} onSubmit={handleUpdateContact} />

      <Dialog open={interactionDialogOpen} onOpenChange={setInteractionDialogOpen}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>Log interaction</DialogTitle>
          </DialogHeader>
          <form onSubmit={handleAddInteraction} className="space-y-4">
            <div className="grid grid-cols-2 gap-3">
              <div>
                <Label htmlFor="interactionDate">Date</Label>
                <Input
                  id="interactionDate"
                  type="date"
                  required
                  value={interactionForm.interactionDate}
                  onChange={(e) => setInteractionForm({ ...interactionForm, interactionDate: e.target.value })}
                />
              </div>
              <div>
                <Label htmlFor="followUpDate">Follow-up date</Label>
                <Input
                  id="followUpDate"
                  type="date"
                  value={interactionForm.followUpDate ?? ''}
                  onChange={(e) => setInteractionForm({ ...interactionForm, followUpDate: e.target.value })}
                />
              </div>
            </div>
            <div>
              <Label htmlFor="interactionNotes">Notes</Label>
              <Textarea
                id="interactionNotes"
                rows={3}
                value={interactionForm.notes ?? ''}
                onChange={(e) => setInteractionForm({ ...interactionForm, notes: e.target.value })}
              />
            </div>
            <DialogFooter>
              <Button type="button" variant="outline" onClick={() => setInteractionDialogOpen(false)}>
                Cancel
              </Button>
              <Button type="submit">Save</Button>
            </DialogFooter>
          </form>
        </DialogContent>
      </Dialog>

      <Dialog open={referralDialogOpen} onOpenChange={setReferralDialogOpen}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>Record referral</DialogTitle>
          </DialogHeader>
          <form onSubmit={handleAddReferral} className="space-y-4">
            <div>
              <Label>Status</Label>
              <Select value={referralForm.status} onValueChange={(value) => setReferralForm({ ...referralForm, status: value as ReferralStatus })}>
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
            <div>
              <Label htmlFor="referralDate">Date</Label>
              <Input
                id="referralDate"
                type="date"
                value={referralForm.referralDate ?? ''}
                onChange={(e) => setReferralForm({ ...referralForm, referralDate: e.target.value })}
              />
            </div>
            <div>
              <Label htmlFor="referralNotes">Notes</Label>
              <Textarea
                id="referralNotes"
                rows={3}
                value={referralForm.notes ?? ''}
                onChange={(e) => setReferralForm({ ...referralForm, notes: e.target.value })}
              />
            </div>
            <DialogFooter>
              <Button type="button" variant="outline" onClick={() => setReferralDialogOpen(false)}>
                Cancel
              </Button>
              <Button type="submit">Save</Button>
            </DialogFooter>
          </form>
        </DialogContent>
      </Dialog>
    </div>
  )
}
