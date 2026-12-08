import { Download, FileText, Sparkles, Trash2, Upload } from 'lucide-react'
import { useRef, useState } from 'react'
import { resumeApi } from '@/api/resume'
import type { Resume, ResumeType } from '@/api/types'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { ConfirmDialog } from '@/components/ui/confirm-dialog'
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog'
import { EmptyState } from '@/components/ui/empty-state'
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import { LoadingState } from '@/components/ui/spinner'
import { Textarea } from '@/components/ui/textarea'
import { useToast } from '@/components/ui/toast'
import { ApiError } from '@/lib/apiClient'
import { useAsyncList } from '@/lib/useAsyncList'
import CvParseDialog from './CvParseDialog'

export default function ResumesTab() {
  const { items, isLoading, error, reload } = useAsyncList(() => resumeApi.list())
  const { showSuccess, showError } = useToast()
  const fileInputRef = useRef<HTMLInputElement>(null)
  const [uploadType, setUploadType] = useState<ResumeType>('MASTER')
  const [isUploading, setIsUploading] = useState(false)
  const [manualDialogOpen, setManualDialogOpen] = useState(false)
  const [manualType, setManualType] = useState<ResumeType>('MASTER')
  const [manualText, setManualText] = useState('')
  const [manualError, setManualError] = useState<string | null>(null)
  const [editingTextFor, setEditingTextFor] = useState<Resume | null>(null)
  const [editingTextValue, setEditingTextValue] = useState('')
  const [deleteTarget, setDeleteTarget] = useState<Resume | null>(null)
  const [parsingResume, setParsingResume] = useState<Resume | null>(null)

  async function handleFileSelected(event: React.ChangeEvent<HTMLInputElement>) {
    const file = event.target.files?.[0]
    event.target.value = ''
    if (!file) return
    setIsUploading(true)
    try {
      const resume = await resumeApi.upload(uploadType, file)
      if (resume.textExtracted) {
        showSuccess('Resume uploaded and text extracted.')
      } else {
        showError('File uploaded, but text could not be read automatically. Please enter it manually below.')
        setEditingTextFor(resume)
        setEditingTextValue('')
      }
      reload()
    } catch (err) {
      showError(err instanceof ApiError ? err.message : 'Could not upload this file.')
    } finally {
      setIsUploading(false)
    }
  }

  async function handleManualSubmit(event: React.FormEvent) {
    event.preventDefault()
    setManualError(null)
    if (!manualText.trim()) {
      setManualError('Please enter the CV text.')
      return
    }
    try {
      await resumeApi.createFromManualText(manualType, manualText.trim())
      showSuccess('Resume entry added.')
      setManualDialogOpen(false)
      setManualText('')
      reload()
    } catch (err) {
      setManualError(err instanceof ApiError ? err.message : 'Could not save this entry.')
    }
  }

  async function handleSaveExtractedText() {
    if (!editingTextFor) return
    try {
      await resumeApi.updateExtractedText(editingTextFor.id, editingTextValue.trim())
      showSuccess('Resume text updated.')
      setEditingTextFor(null)
      reload()
    } catch (err) {
      showError(err instanceof ApiError ? err.message : 'Could not update the text.')
    }
  }

  async function handleDownload(resume: Resume) {
    try {
      const blob = await resumeApi.downloadFile(resume.id)
      const url = URL.createObjectURL(blob)
      window.open(url, '_blank')
      setTimeout(() => URL.revokeObjectURL(url), 30_000)
    } catch (err) {
      showError(err instanceof ApiError ? err.message : 'Could not open this file.')
    }
  }

  async function handleDelete() {
    if (!deleteTarget) return
    try {
      await resumeApi.remove(deleteTarget.id)
      showSuccess('Resume deleted.')
      reload()
    } catch (err) {
      showError(err instanceof ApiError ? err.message : 'Could not delete this resume.')
    }
  }

  if (isLoading) return <LoadingState label="Loading resumes…" />

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h2 className="text-lg font-semibold text-foreground">Resumes (CV)</h2>
        <div className="flex flex-wrap items-center gap-2">
          <Select value={uploadType} onValueChange={(value) => setUploadType(value as ResumeType)}>
            <SelectTrigger className="w-40">
              <SelectValue />
            </SelectTrigger>
            <SelectContent>
              <SelectItem value="MASTER">Master CV</SelectItem>
              <SelectItem value="APPLICATION">Application CV</SelectItem>
            </SelectContent>
          </Select>
          <input ref={fileInputRef} type="file" accept="application/pdf" className="hidden" onChange={handleFileSelected} />
          <Button size="sm" onClick={() => fileInputRef.current?.click()} disabled={isUploading}>
            <Upload className="h-4 w-4" />
            {isUploading ? 'Uploading…' : 'Upload PDF'}
          </Button>
          <Button size="sm" variant="outline" onClick={() => setManualDialogOpen(true)}>
            Enter text manually
          </Button>
        </div>
      </div>

      {error && <p className="text-sm text-destructive">{error}</p>}

      {items.length === 0 && !error ? (
        <EmptyState
          icon={FileText}
          title="No resumes yet"
          description="Upload your Master CV as a PDF, or enter the text manually if it can't be read."
        />
      ) : (
        <div className="space-y-3">
          {items.map((resume) => (
            <div key={resume.id} className="rounded-lg border border-border bg-card p-4">
              <div className="flex items-start justify-between gap-4">
                <div>
                  <div className="flex items-center gap-2">
                    <p className="font-medium text-foreground">
                      {resume.type === 'MASTER' ? 'Master CV' : 'Application CV'} · v{resume.version}
                    </p>
                    {!resume.textExtracted && <Badge variant="warning">Needs text</Badge>}
                  </div>
                  <p className="text-sm text-muted-foreground">{resume.sourceFileName ?? 'Manual entry'}</p>
                </div>
                <div className="flex shrink-0 gap-1">
                  {!resume.textExtracted && (
                    <Button
                      variant="outline"
                      size="sm"
                      onClick={() => {
                        setEditingTextFor(resume)
                        setEditingTextValue(resume.extractedText ?? '')
                      }}
                    >
                      Add text
                    </Button>
                  )}
                  {resume.textExtracted && (
                    <Button variant="outline" size="sm" onClick={() => setParsingResume(resume)}>
                      <Sparkles className="h-4 w-4" />
                      Parse with AI
                    </Button>
                  )}
                  {resume.hasFile && (
                    <Button variant="ghost" size="sm" onClick={() => handleDownload(resume)} aria-label="Download">
                      <Download className="h-4 w-4" />
                    </Button>
                  )}
                  <Button variant="ghost" size="sm" onClick={() => setDeleteTarget(resume)} aria-label="Delete">
                    <Trash2 className="h-4 w-4 text-destructive" />
                  </Button>
                </div>
              </div>
            </div>
          ))}
        </div>
      )}

      <Dialog open={manualDialogOpen} onOpenChange={setManualDialogOpen}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>Enter CV text manually</DialogTitle>
            <DialogDescription>Use this if your PDF can't be uploaded or read automatically.</DialogDescription>
          </DialogHeader>
          <form onSubmit={handleManualSubmit} className="space-y-4">
            <Select value={manualType} onValueChange={(value) => setManualType(value as ResumeType)}>
              <SelectTrigger>
                <SelectValue />
              </SelectTrigger>
              <SelectContent>
                <SelectItem value="MASTER">Master CV</SelectItem>
                <SelectItem value="APPLICATION">Application CV</SelectItem>
              </SelectContent>
            </Select>
            <Textarea
              rows={8}
              placeholder="Paste or type your CV content…"
              value={manualText}
              onChange={(e) => setManualText(e.target.value)}
            />
            {manualError && <p className="text-sm text-destructive">{manualError}</p>}
            <DialogFooter>
              <Button type="button" variant="outline" onClick={() => setManualDialogOpen(false)}>
                Cancel
              </Button>
              <Button type="submit">Save</Button>
            </DialogFooter>
          </form>
        </DialogContent>
      </Dialog>

      <Dialog open={editingTextFor !== null} onOpenChange={(open) => !open && setEditingTextFor(null)}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>Add extracted text</DialogTitle>
            <DialogDescription>
              This file's text could not be read automatically (likely a scanned PDF). Enter it manually.
            </DialogDescription>
          </DialogHeader>
          <Textarea rows={8} value={editingTextValue} onChange={(e) => setEditingTextValue(e.target.value)} />
          <DialogFooter>
            <Button variant="outline" onClick={() => setEditingTextFor(null)}>
              Cancel
            </Button>
            <Button onClick={handleSaveExtractedText}>Save</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <ConfirmDialog
        open={deleteTarget !== null}
        onOpenChange={(open) => !open && setDeleteTarget(null)}
        title="Delete resume?"
        description="This will permanently remove the file and its extracted text. This cannot be undone."
        onConfirm={handleDelete}
      />

      {parsingResume && (
        <CvParseDialog
          resume={parsingResume}
          open={parsingResume !== null}
          onOpenChange={(open) => !open && setParsingResume(null)}
        />
      )}
    </div>
  )
}
