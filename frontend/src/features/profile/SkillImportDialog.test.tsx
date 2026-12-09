import { fireEvent, render, screen } from '@testing-library/react'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { skillApi, type SkillImportResult } from '@/api/skill'
import SkillImportDialog from './SkillImportDialog'

vi.mock('@/api/skill', () => ({ skillApi: { importSkills: vi.fn() } }))

const preview: SkillImportResult = {
  accepted: [{
    row: 1,
    skill: { name: 'SQL', currentLevel: 1 },
  }],
  errors: [{ row: 2, field: 'name', message: 'A skill with this name already exists.' }],
  duplicates: [{ row: 3, name: 'Java', existingCategory: 'Language', existingLevel: 3, importedCategory: null, importedLevel: 2 }],
  importedCount: 0,
}
const json = '[{"name":"SQL","currentLevel":1,"targetLevel":3,"learningStatus":"NOT_STARTED"}]'

function openDialog(onImported = vi.fn()) {
  render(<SkillImportDialog onImported={onImported} />)
  fireEvent.click(screen.getByRole('button', { name: 'Import Skills' }))
  return screen.getByLabelText('Skills JSON')
}

describe('skill import', () => {
  beforeEach(() => vi.resetAllMocks())

  it('previews pasted JSON, shows row errors, and imports the reviewed rows', async () => {
    vi.mocked(skillApi.importSkills).mockResolvedValueOnce(preview)
      .mockResolvedValueOnce({ ...preview, errors: [], importedCount: 1 })
    const onImported = vi.fn()
    fireEvent.change(openDialog(onImported), { target: { value: json } })
    const confirm = screen.getByRole('button', { name: 'Import reviewed skills' })
    expect(confirm).toBeDisabled()

    fireEvent.click(screen.getByRole('button', { name: 'Preview' }))
    expect(await screen.findByText('Row 1 · SQL')).toBeInTheDocument()
    expect(screen.getByText(/Java: existing level 3 .*file level 2/)).toBeInTheDocument()
    expect(screen.getByText(/Row 2 .*already exists/)).toBeInTheDocument()
    expect(skillApi.importSkills).toHaveBeenNthCalledWith(1, json, true, undefined)

    fireEvent.click(confirm)
    expect(await screen.findByText('Imported 1 of 1 reviewed skills.')).toBeInTheDocument()
    expect(skillApi.importSkills).toHaveBeenNthCalledWith(2, json, false, [1])
    expect(onImported).toHaveBeenCalledOnce()
    expect(confirm).toBeDisabled()
  })

  it('loads a JSON file and requires a fresh preview after edits', async () => {
    vi.mocked(skillApi.importSkills).mockResolvedValue(preview)
    const textarea = openDialog()
    const file = new File([json], 'skills.json', { type: 'application/json' })
    fireEvent.change(screen.getByLabelText('Upload JSON file'), { target: { files: [file] } })
    expect(await screen.findByDisplayValue(json)).toBe(textarea)

    fireEvent.click(screen.getByRole('button', { name: 'Preview' }))
    await screen.findByText('Row 1 · SQL')
    fireEvent.change(textarea, { target: { value: '[]' } })
    expect(screen.queryByText('Row 1 · SQL')).toBeNull()
    expect(screen.getByRole('button', { name: 'Import reviewed skills' })).toBeDisabled()
  })
})
